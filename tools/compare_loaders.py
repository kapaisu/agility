#!/usr/bin/env python3
"""Measure prepared Java launch plans at a common title-render milestone; Linux RSS sampling."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import random
import signal
import statistics
import subprocess
import time

from project import VERSION

ROOT = Path(__file__).resolve().parents[1]
MARKER = "[AGILITY_BENCH_READY] "
FRAME_MARKER = "[AGILITY_BENCH_FRAMES] "
TARGETS = {
    "official": ("gsd", "a", "(Lgir;IIF)V"),
    "intermediary": ("net.minecraft.class_442", "method_25394", "(Lnet/minecraft/class_332;IIF)V"),
    "26.3": ("net.minecraft.client.gui.screens.TitleScreen", "extractRenderState",
             "(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"),
}


def rss(pid):
    """Bytes resident, kernel high-water RSS. Missing /proc is reported as unavailable, not zero."""
    try:
        values = {}
        for line in Path(f"/proc/{pid}/status").read_text().splitlines():
            key, _, value = line.partition(":")
            if key in ("VmRSS", "VmHWM"):
                values[key] = int(value.split()[0]) * 1024
        return values.get("VmRSS"), values.get("VmHWM")
    except (OSError, ValueError):
        return None, None


def measure(plan, log, timeout=180, settle=5, probe=None, namespace="official", frames=0, frame_warmup=120):
    command = [plan["program"], *plan["arguments"]]
    if probe:
        target, method, descriptor = TARGETS[namespace]
        command[1:1] = [f"-javaagent:{probe}", f"-Dagility.benchmark.class={target}",
                        f"-Dagility.benchmark.method={method}", f"-Dagility.benchmark.descriptor={descriptor}",
                        f"-Dagility.benchmark.frames={frames}", f"-Dagility.benchmark.frameWarmup={frame_warmup}"]
    started = time.monotonic()
    ready_at = None
    ready = None
    frame_times = None
    observed = []
    high_water = []
    log = Path(log)
    log.parent.mkdir(parents=True, exist_ok=True)
    process = None
    try:
        with log.open("wb") as output, log.open("r", encoding="utf8", errors="replace") as reader:
            process = subprocess.Popen(command, cwd=plan["workingDirectory"], stdout=output,
                                       stderr=subprocess.STDOUT, start_new_session=os.name == "posix")
            pending = ""
            while True:
                pending += reader.read()
                lines = pending.split("\n")
                pending = lines.pop()
                for line in lines:
                    if "[AGILITY_BENCH_ERROR]" in line:
                        raise RuntimeError(f"Probe failed; see {log}")
                    if ready is None and MARKER in line:
                        ready = json.loads(line.split(MARKER, 1)[1])
                        ready_at = time.monotonic()
                    if frame_times is None and FRAME_MARKER in line:
                        frame_times = json.loads(line.split(FRAME_MARKER, 1)[1])
                        if frames and (frame_times.get("sampleCount") != frames or frame_times.get("warmupFrames") != frame_warmup):
                            raise RuntimeError(f"Unexpected frame sample count/warmup; see {log}")
                resident, peak = rss(process.pid)
                if ready is not None and resident is not None:
                    observed.append(resident)
                if peak is not None:
                    high_water.append(peak)
                elapsed = time.monotonic() - started
                if process.poll() is not None:
                    raise RuntimeError(f"Client exited before measurement completed ({process.returncode}); see {log}")
                if ready_at is not None and time.monotonic() - ready_at >= settle and (frames == 0 or frame_times is not None):
                    break
                if elapsed >= timeout:
                    raise RuntimeError(f"Client never completed the title-render/frame measurement within {timeout}s; see {log}")
                time.sleep(0.025)
        return {"startupMillis": (ready_at - started) * 1000, "probe": ready, "titleFrameTimes": frame_times,
                "medianRssBytesAfterReady": statistics.median(observed) if observed else None,
                "peakRssBytes": max(high_water) if high_water else None,
                "log": str(log), "planSha256": hashlib.sha256(json.dumps(plan, sort_keys=True).encode()).hexdigest()}
    finally:
        if process is not None:
            if process.poll() is None:
                if os.name == "posix":
                    os.killpg(process.pid, signal.SIGTERM)
                else:
                    process.terminate()
                try:
                    process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    if os.name == "posix":
                        os.killpg(process.pid, signal.SIGKILL)
                    else:
                        process.kill()
                    process.wait(timeout=5)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("config", type=Path, help="JSON cases: label, plan path, namespace")
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--warmups", type=int, default=1)
    parser.add_argument("--timeout", type=float, default=180)
    parser.add_argument("--settle", type=float, default=5)
    parser.add_argument("--frames", type=int, default=0, help="Optional title-render return intervals; 0 disables")
    parser.add_argument("--frame-warmup", type=int, default=120)
    parser.add_argument("--output", type=Path, default=ROOT / "build/loader-comparison.json")
    args = parser.parse_args()
    if args.runs < 1 or args.warmups < 0 or args.timeout <= 0 or args.settle < 0 or args.settle >= args.timeout:
        parser.error("Require runs >= 1, warmups >= 0, and 0 <= settle < timeout")
    if not 0 <= args.frames <= 100000 or not 0 <= args.frame_warmup <= 100000:
        parser.error("frames and frame-warmup must be 0..100000")
    probe = ROOT / f"benchmark-agent/build/libs/agility-benchmark-agent-{VERSION}.jar"
    if not probe.is_file():
        parser.error("Build Agility first to create the independent benchmark probe")
    config = json.loads(args.config.read_text())
    cases = config["cases"]
    if len(cases) < 2 or len({case["label"] for case in cases}) != len(cases):
        parser.error("Provide at least two cases with unique labels")
    for case in cases:
        if case["namespace"] not in TARGETS:
            parser.error("namespace must be official or intermediary")
        case["loadedPlan"] = json.loads((args.config.resolve().parent / case["plan"]).read_text())
    measurements = {case["label"]: [] for case in cases}
    rng = random.Random(0)
    for iteration in range(args.warmups + args.runs):
        order = list(enumerate(cases)); rng.shuffle(order)
        for case_index, case in order:
            result = measure(case["loadedPlan"], args.output.parent / f"benchmark-case-{case_index}-run-{iteration}.log",
                             args.timeout, args.settle, probe, case["namespace"], args.frames, args.frame_warmup)
            if iteration >= args.warmups:
                measurements[case["label"]].append(result)
            print(f"{case['label']}: {result['startupMillis']:.1f} ms"
                  + (" (warmup, discarded)" if iteration < args.warmups else ""), flush=True)
    report = {"schema": 2, "frameSamples": args.frames, "frameWarmup": args.frame_warmup, "milestone": "first normal TitleScreen.render return", "runs": measurements,
              "notes": "Warmups discarded; cache state not controlled; RSS sampled on Linux; no forced GC; probe runs on every case."}
    report["summary"] = {}
    for label, results in measurements.items():
        report["summary"][label] = {"medianStartupMillis": statistics.median(row["startupMillis"] for row in results),
                                   "minStartupMillis": min(row["startupMillis"] for row in results),
                                   "maxStartupMillis": max(row["startupMillis"] for row in results)}
        if args.frames:
            report["summary"][label]["medianOfTitleFrameP95Millis"] = statistics.median(row["titleFrameTimes"]["p95Millis"] for row in results)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + "\n")
    print(f"Saved measured results to {args.output}")


if __name__ == "__main__":
    main()
