# Startup and memory comparison

`tools/compare_loaders.py` compares prepared Java launch plans using the same independent probe agent on each loader. The probe does not install Agility, load its API/mods or depend on Fabric. Its milestone is the first normal return from the title screen's render method. It records JVM uptime, used/committed heap, non-heap usage and loaded class count. The harness records process-start-to-marker time and samples Linux resident memory/high-water RSS. Optional frame sampling measures title-render return intervals; it does not measure power, retained heap after GC or in-world performance.

Build the probe:

```sh
python3 tools/build.py --java-home /usr/lib/jvm/java-25-openjdk
```

Output: `benchmark-agent/build/libs/agility-benchmark-agent-0.3.1.jar`. Prepare separate Agility and Fabric 1.21.11 instances with matching Java, JVM memory arguments, options, window size and equivalent mods. Use empty mod directories for a loader baseline. Do not compare Agility's example mod against an empty Fabric installation and attribute the result solely to loaders. Downloads must already be complete. Close onboarding screens once before measuring.

Export Agility's prepared command:

```sh
python3 tools/dev_client.py --state-dir /path/to/benchmark-agility \
  --mod /path/to/mod.jar --print-command > benchmarks/agility-command.json
```

Provide the Fabric launcher's equivalent command as `benchmarks/fabric-command.json`, using the same schema:

```json
{"program":"/absolute/path/to/java", "arguments":["-Xmx4096M", "...individual JVM/game arguments..."], "workingDirectory":"/absolute/path/to/fabric-instance"}
```

The files contain real argument arrays, not shell command strings. Keep any account tokens private. The harness records only a hash of the launch plan in its report and does not print commands. No account data is read or imported automatically.

```sh
python3 tools/compare_loaders.py benchmarks/example.json --warmups 1 --runs 5 --settle 5
```

Each case runs sequentially in shuffled order per round. Warmups are discarded. Startup failures, probe mismatches and timeouts fail the run rather than producing successful timing results. The harness terminates only processes it started. Results/logs go under `build/`; RSS is unavailable on platforms without `/proc`. The report contains all measured runs and startup medians/min/max, not invented sample numbers.

Official targets use `gsd.a(Lgir;IIF)V`. The intermediary probe targets `net.minecraft.class_442.method_25394(Lnet/minecraft/class_332;IIF)V`, matching [Fabric's 1.21.11 Yarn mappings](https://maven.fabricmc.net/docs/yarn-1.21.11%2Bbuild.6/net/minecraft/client/gui/screen/TitleScreen.html). These are probe defaults for the two 1.21.11 runtime namespaces, not a Fabric dependency in Agility. A development named Fabric runtime needs a different probe configuration before it can be measured.

Timing includes common probe overhead and up to one 25 ms polling interval before reading the marker. Memory includes the probe and is sampled without forcing GC. Filesystem-cache state, OS scheduling, JIT behavior and background activity remain sources of variation. Save exact loader/mod versions and machine details alongside reports. These measurements establish behavior only for the configured workload.

The packaged probe and harness pass fixture tests. A real Agility-versus-Fabric title-screen comparison has **not** been recorded. No speed or memory advantage is claimed.

## Optional title-screen frame intervals

```sh
python3 tools/compare_loaders.py benchmarks/example.json --warmups 1 --runs 5 \
  --frames 600 --frame-warmup 120 --timeout 180
```

After readiness the common probe discards the requested number of title-render intervals, then records a bounded sample and emits mean, median, p95, p99 and maximum milliseconds. The harness waits for the complete sample even when the RSS settling period has ended; missing samples fail the run. Up to 100,000 samples/warmup frames are allowed; zero samples disables frame collection. Per-frame sample storage is preallocated, with sorting/report allocation after the final sample. All cases pay the same instrumentation cost.

Settle time begins at the startup marker and can elapse during frame warmup/sample collection; startup benchmark cases still use the common title-render startup milestone. These are wall-clock intervals between normal title-render returns. They include frame caps, vsync, backgrounding and scheduling effects. Keep the same menu open and match focus/graphics settings. They are not CPU-only render duration or in-world frame times. Reports use schema 2 and include per-run distributions plus the median across runs of p95 intervals. Fixture tests establish collection behavior, not Minecraft/Fabric performance.

## Transformation microbenchmark

The direct build compiles `dev.agility.loader.TransformationBenchmark` in its loader test classes. For example on Linux, run:

```sh
java -cp loader/build/libs/agility-loader-0.3.1.jar:loader/build/classes/java/test \
  dev.agility.loader.TransformationBenchmark /path/to/client.jar build/transformation-benchmark.json
```

 It interleaves 100 warmups and 200 samples for a normal return observer and an instruction-tail observer on original Minecraft 1.21.11 client bytes, reporting median/p95 transform microseconds and output size. It does not register game classes or launch Minecraft. It is a single-JVM diagnostic, without a Fabric baseline or claims about gameplay, class loading or power. Run JMH/separate forks and an equivalent Fabric transformation workload before drawing comparative conclusions.

A local three-fork snapshot is saved at [`benchmarks/results/agility-transform-1.21.11.json`](../benchmarks/results/agility-transform-1.21.11.json). On OpenJDK 21.0.13.1, the median across fork medians was 599.606 μs for a method-return observer and 3,227.520 μs for an instruction-tail observer; per-fork medians ranged 566.534 to 600.242 μs and 2,374.802 to 3,254.284 μs respectively. These are transformations of one class, not per-frame runtime costs. No live Minecraft/Fabric startup, memory or frame-time comparison accompanies these results.
