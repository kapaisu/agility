# Transformation and callback costs

Agility exposes general bytecode hooks for compatibility work. Every hook adds code to the selected method, and some APIs allocate values for each execution. Use the ordinary event/scheduler APIs for routine mod work when they are sufficient.

| Hook kind | Per-site work | Per-execution allocation estimate |
| --- | --- | --- |
| Method or instruction observer | Static dispatch call | No Agility-created event object |
| Argument/return modifier | Box, dispatch callback, validate, unbox for primitives | Primitive box; references are passed directly |
| Cancellable injection | Build receiver/argument snapshot and context | Context, argument array and primitive boxes |
| Local capture | Read selected locals, invoke callback and write captured values back | Slot, value and type arrays; context and primitive boxes |
| Instruction redirect | Call generated helper and dispatch callback | Operand array, redirect context, result wrapper and primitive boxes |

At startup, selector processing parses original target classes into an instruction tree. Local capture adds method data-flow analysis. This work completes during startup preflight, before Minecraft's main method; it is not performed every frame. Compatibility output reports the estimated cost for each developer hook. It cannot infer how often a target executes. Developer method hooks are counted and sampled in `profile.json`; see [developer hooks](developer-hooks.md) for the fields and per-call cost.

The optional single-class transformation diagnostic currently interleaves 100 warmups and 200 transforms of original 1.21.11 client class `gfj`. One run measured a method-return observer at 636 microseconds median and 1,298 microseconds p95; an instruction-tail observer took 2,606 microseconds median and 4,616 microseconds p95. The observer paths emitted equal-size 88,562-byte class files. This includes transformation work only, not JVM class loading or verification. The timing is a single run in one JVM and is not a stable guarantee or a Fabric comparison. See [the raw JSON](../build/transformation-benchmark.json) and [benchmark method/limits](benchmarking.md).

Runtime frame interval measurement is available through the shared probe, but a real Agility/Fabric result has not been collected. Frame intervals include VSync, frame caps and OS scheduling. No claim about improved FPS, CPU use, GPU use or power follows from transformation startup timings.
