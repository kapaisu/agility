# Developer method hooks

Agility has its own small transformation API. It does not depend on Mixin or another loader. Register hooks in an optional **bootstrap entrypoint**, before Minecraft loads. Normal `AgilityMod.onInitialize` remains the place for client access and the UI API.

Compile against `api/build/libs/agility-api-0.3.0.jar`; no ASM dependency is required for mods. Add this to `agility.mod.properties`:

```properties
bootstrap=example.MyBootstrap
```

```java
package example;

import dev.agility.api.transform.AgilityBootstrap;
import dev.agility.api.transform.BootstrapContext;
import dev.agility.api.transform.HookPoint;

public final class MyBootstrap implements AgilityBootstrap {
    @Override public void onBootstrap(BootstrapContext context) {
        context.hook("frame-finished", context.resolveMethod("client.frame"),
                HookPoint.RETURN, () -> {
                    // Runs after each normal frame-method return, on that method's thread.
                    // Keep work small. Prefer ModContext callbacks for profiled routine work.
                });
    }
}
```

The bundled example mod implements both bootstrap and normal entrypoints, and demonstrates this hook alongside interval-based scheduling. Bootstrap and initialization use separate instances, even when their class name is the same. Do not rely on instance fields being shared between them.

## Targeting and ordering

- `client.tick` and `client.frame` resolve through the selected client adapter. On a dedicated server, `server.tick` resolves to `MinecraftServer.tickServer`. See [dedicated servers](server.md).
- Other methods can use `new MethodTarget("runtime.binary.Class", "method", "(I)V")`. For readable Minecraft names, use the build-time remapper or Gradle plugin described below. The runtime consumes already-remapped bytecode/target aliases.
- `HEAD` calls a `Runnable` before the method body. `RETURN` calls it before each normal return and preserves the existing return value. A return hook does not run when the method throws.
- Developer hooks at each site execute by descending priority (default 1000). Equal priorities preserve resolved mod dependency order, then registration order. Priorities do not reorder mod initialization. Built-in hooks keep their adapter-defined placement and do not participate in the developer priority space.
- Hook names must be unique within a mod. Registration is permitted only on the startup thread, and closes after bootstrap. Late registration fails.
- Every target must exist on the game's system classpath and must not already be loaded. Each exact method must match once, be concrete/non-native and contain an applicable insertion site. Constructors, class initializers and JDK/Agility internals cannot be targeted.
- Observer hooks are additive. Cancellable HEAD injections, argument modifiers and return modifiers are also available. Explicit local capture with type-checked write-back and selected instruction redirects are available below; arbitrary field injection is not provided.

## Failure and performance behavior

Startup validates all target bytes before Minecraft's main method runs. It rejects missing classes/methods, malformed descriptors and targets loaded during bootstrap. A `client.tick` HEAD callback can run before normal mod initialization; it must not assume `onInitialize` has completed. A mod bootstrap must not load or access Minecraft classes; the loader guards its core targets during this phase. Bootstrap has no `client()` or `server()` API.

An ordinary callback exception disables that hook and logs the failure. Later hooks still run. JVM errors are fatal. Hook callbacks run on the target method's thread and must handle any concurrency that method permits. The mod's thread context class loader is restored after each call.

Observer dispatch uses a fixed callback array indexed directly by injected bytecode and creates no per-call event object. Cancellable injections allocate a context and boxed argument array; primitive argument/return modifications can allocate boxed values. Use them only where needed. Method hooks appear in `profile.json` under `hooks`, with the owning mod, target method, injection point, calls, sampled mean and maximum, p95 and p99, estimated total time and failures. Every call is counted; one call in `agility.hookProfileEvery` (default: `agility.profileEvery`, 64) is timed. Percentiles come from a log-scale histogram with buckets at most 25% wide. Sampling uses a thread-local random draw, so hooks on network or worker threads do not contend on shared state. On a desktop JVM an empty observer hook adds about 4 ns per call without timing and about 8 ns at the default sampling rate; `-Dagility.hookProfileEvery=0` keeps counting but disables timing. Prefer the normal tick/frame/HUD/input/world API when it is sufficient. Method hooks can still create expensive work; the loader cannot automatically optimize arbitrary mod code.

## Priorities and typed helpers

```java
var order = new dev.agility.api.transform.HookOrder(1500);
context.modifyArgument("limit-size", target, 0, order, Integer.class,
        value -> Math.min(value, 64));
context.modifyReturn("result", target, Integer.class, value -> value + 1);
```

This requires an int first argument/int return target. The typed overloads check the declared descriptor at registration without resolving unrelated game types. Use boxed classes for primitives (`Integer.class`, not `int.class`) and the exact declared reference class. Argument indices count parameters rather than JVM local slots. `TypedFieldAccessor<T>` checks get/set values; `TypedMethodInvoker<T>` checks return values while invocation arguments remain descriptor-based. `InjectionContext.argument(index, Type.class)` and `receiver(Type.class)` provide checked casts.

Native Minecraft classes must not be loaded during bootstrap merely to supply a class token. Use raw symbolic descriptors/opaque values for those targets until a suitable typed version bridge exists. These helpers improve scalar/reference type checking; they do not make every native event field a version-independent typed API.

All observer/injection/modifier APIs accept `HookOrder`. Higher values run first, with no special reserved integer range; ties are stable. A higher-priority cancellation prevents lower-priority hooks from running. Chained return modifiers still run sequentially: the last modifier sees earlier changes. The compatibility report includes priorities and argument indices. Registration/dispatch IDs stay fixed; sorting happens during transformation, not on the frame path.

## Cancellation and value modification

```java
var target = context.resolveMethod("my-target");
context.inject("skip-selected-call", target, call -> {
    // receiver() is null for a static method; arguments are boxed and read-only.
    if (call.argumentCount() > 0 && call.argument(0).equals(42)) {
        call.cancel(7); // exact boxed return type; cancel() for void
    }
});
context.modifyArgument("adjust-first-argument", target, 0, original -> (int) original + 1);
context.modifyReturn("adjust-result", target, original -> (int) original * 2);
```

This example requires a target with an int first argument and int return type. Argument indices exclude the receiver; wide long/double arguments still occupy one API index. Modifiers chain by descending priority; ties preserve registration/dependency order. A cancellable injection observes arguments as modified by earlier entry hooks. Cancellation returns immediately, skipping the body and all later entry/return hooks, including built-in return hooks. A cancellation result is not subsequently processed by return modifiers. RETURN modifiers run only at original normal returns, not when the method throws. Void return modification is rejected at registration.

Primitive replacements must use their exact boxed type; reference/array replacements must be assignable. Invalid replacements, invalid cancellations and thrown callback exceptions disable that callback and keep the original value/normal execution for that invocation. JVM errors remain fatal. Hooks that mutate an argument object can still cause side effects before failing; rollback concerns the replacement/cancellation decision, not arbitrary object mutations.

## Field accessors and invokers

```java
var field = context.accessor(context.resolveField("some-field"));
var method = context.invoker(context.resolveMethod("some-method"));
// Later, after bootstrap, with a compatible native receiver:
// Object value = field.get(receiver);
// field.set(receiver, replacement);
// Object result = method.invoke(receiver, argument);
```

These are lazy private `VarHandle`/`MethodHandle` wrappers. Obtaining them during bootstrap does not load game classes; using them resolves the owner/name/descriptor through the class hierarchy, including inherited members. Static members use a null receiver. Volatile fields retain volatile access semantics; writes to final fields are rejected. Invokers propagate target exceptions (`throws Throwable`). Access to JDK/Agility internals is rejected, and module access rules still apply. They do not generate accessor interfaces or add methods to game classes.

## Named mappings and mod remapping

Add `agility.targets.properties` to your mod resources:

```properties
fps.owner=net.minecraft.client.Minecraft
fps.name=getFps
fps.descriptor=()I
fps.kind=method
# Fields use kind=field and a JVM field descriptor.
```

`context.resolveMethod("fps")` resolves the per-mod alias. `resolveField` resolves field aliases. The stable `client.tick` and `client.frame` aliases always come from the adapter. Compile with readable game classes, then remap the JAR:

```sh
python3 tools/remap_mod.py path/to/my-mod-dev.jar path/to/my-mod.jar --java-home /usr/lib/jvm/java-21-openjdk
```

The tool prepares a pinned official-mapping workspace, remaps class/member/descriptor references and inherited members, remaps the explicit aliases, and preserves ordinary resources. Input and output must differ. It marks the output `namespace=official`. Mark a development descriptor `namespace=named` so the launcher rejects accidental installation of the development artifact. API-only mods can continue using existing descriptors without a namespace field.

Arbitrary string literals, reflection names and other loaders' mixin configuration are not automatically remapped. Put symbolic targets in the alias resource instead of constructing them from named string literals. No game classes or full mapping files belong in the mod JAR. The [Gradle development plugin](../gradle-plugin/README.md) automates workspace preparation, descriptor generation and remapping.

## Compatibility diagnostics

Startup still rejects missing/malformed targets and already-loaded classes before Minecraft main begins. It logs overlapping mutating hooks, with both hook names and their target. `<game directory>/agility/compatibility.json` records the resolved mods, developer hooks and overlap warnings after successful startup preflight. The warning identifies ordering/cancellation interactions; it cannot prove arbitrary mod behavior compatible.

## Adapter coverage

Bridges are shipped for Minecraft **1.21 to 1.21.11** and **26.1 to 26.3**, client and dedicated server. On 1.21.x, targets use obfuscated runtime names produced by the remapper, and those names differ between every 1.21.x release, so remap a mod once per version; on 26.3 the game ships readable names, so `agility.targets.properties` can name classes and methods directly. `client.tick`, `client.frame` and `server.tick` resolve on every supported version. Listing an adapter or resolving an alias does not imply another game version has been ported.

## Instruction sites, ordinals and local capture

`InjectionSite` selects original bytecode instructions in an exact enclosing `MethodTarget`:

| Selector | Meaning |
| --- | --- |
| `head()` | Method entry, before original labels/body |
| `returns()` | Each original normal return |
| `tail()` | Last normal return instruction in bytecode order; early returns bypass it |
| `invoke(method)` | Exact owner/name/descriptor call; ordinary INVOKE instructions, not invokedynamic |
| `field(field, READ/WRITE)` | Exact field owner/name/descriptor and read/write direction |
| `constant(value)` | Literal null, Integer, Long, Float, Double or String; not implicit comparisons or class constants |

`.ordinal(0)` selects the first matching original instruction; the default `-1` selects all. Ordinals count instructions, not runtime calls or branch executions. `.after()` observes after an INVOKE/FIELD/CONSTANT operation; an operation that throws never reaches its AFTER callback. Missing selectors/ordinals fail startup. HEAD/RETURN/TAIL accept BEFORE only. Observers preserve the operand stack, including wide values.

```java
var call = InjectionSite.invoke(context.resolveMethod("some-call")).ordinal(1);
context.hook("before-second-call", enclosing, call, new HookOrder(1500), () -> recordCall());
context.capture("locals", enclosing, call,
        java.util.List.of(new LocalCapture(2, "I"), new LocalCapture(3, "J")),
        captured -> consume(captured.local(2, Integer.class), captured.local(3, Long.class)));
```

These examples require your own `some-call` mapping alias and a matching enclosing target/local layout. Capture is explicit by JVM slot/descriptor and works without debug-variable tables. Slot 0 is `this` on instance methods; long/double consume two slots. Capture of an unusable slot, the second half of a wide local, an uninitialized allocation, a mismatched descriptor or unreachable code fails preflight. Data-flow analysis honors existing stack-map declarations, including locals deliberately cleared to TOP. Constructor initialization is tracked without loading game classes. Reference merges are conservative: use the declared stack-map type or `Object` when analysis cannot prove a more precise type. Captures expose no operand-stack values and cannot cancel the method. Callbacks may update captured values with `captured.setLocal(slot, value)`; values are type-checked and stored back before the original method resumes. Failed callbacks discard their local changes. Values already on the operand stack at the injection site are unchanged, so place a capture before the relevant local loads when the subsequent operation should consume the updated value.

Priority orders instruction observers/captures at the same site/shift. Whole-method HEAD injection/argument processing happens before instruction callbacks in the body; whole-method RETURN modifiers happen at the return after instruction-site callbacks. These phases remain separate even if an instruction selector is named HEAD or RETURN. Default priority ties preserve resolved dependency/registration order.

## Instruction redirects

```java
context.redirect("replace-call", enclosing, call, operands -> {
    int input = operands.argument(0, Integer.class);
    return input + 1; // Must match this call's return type exactly.
});
```

Redirects support INVOKESTATIC, INVOKEVIRTUAL, INVOKEINTERFACE and static/instance field reads/writes. They replace the selected operation completely. The receiver is the operation's receiver, not necessarily the enclosing method's `this`; static operations have null receivers. Call operands contain call arguments, field reads have no arguments, and field writes have one value. Void calls/writes require a null result. Primitive results require the exact boxed type.

Generated private static helpers retain the original instruction for fallback. A callback exception or invalid replacement disables that redirect and executes the original operation, preserving its original exceptions. Successful replacement skips the original operation and its side effects, including native receiver checks, class initialization or completion callbacks. The callback cannot invoke an automatic `proceed` chain. Two redirects selecting the same original instruction fail preflight with both names, regardless of priority. Observers may surround a redirect; an AFTER observer sees the completed replacement/fallback operation.

INVOKESPECIAL (including constructor/super calls), invokedynamic, arbitrary bytecode slices and operand-stack capture are not supported. Redirects and local captures allocate boxed operands/context objects; use them selectively. API-only mods can continue using lightweight Runnable hooks. Named targets must come from remapped aliases; arbitrary named string literals inside selector construction are not remapped.
