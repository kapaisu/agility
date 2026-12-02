#!/usr/bin/env python3
"""Summarize Agility's sampled callback report after the client exits."""
import argparse
import json
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    report = json.loads(args.report.read_text(encoding="utf-8"))
    if "status" in report:
        print(report["status"])
        return
    print(f"Client ticks: {report['ticks']:,}  Frames: {report['frames']:,}  Sampling: {report['profileEvery']}")
    print("Callback wall time only; this does not measure GPU load, power, FPS, or all mod code.")
    print(f"{'Callback':44} {'Calls':>10} {'Samples':>9} {'Mean us':>10} {'Sample max us':>14} {'Errors':>7}")
    callbacks = sorted(report["callbacks"], key=lambda item: item["meanSampledNanos"] or 0, reverse=True)
    for callback in callbacks:
        name = f"{callback['mod']}/{callback['name']}"
        mean = "n/a" if callback["meanSampledNanos"] is None else f"{callback['meanSampledNanos'] / 1000:.2f}"
        maximum = "n/a" if callback["samples"] == 0 else f"{callback['maxSampledNanos'] / 1000:.2f}"
        print(f"{name:44} {callback['calls']:10,} {callback['samples']:9,} {mean:>10} {maximum:>14} {callback['failures']:7}")


if __name__ == "__main__":
    main()
