package dev.agility.loader;

import dev.agility.api.transform.AgilityBootstrap;
import dev.agility.api.transform.BootstrapContext;
import dev.agility.api.transform.FieldAccessor;
import dev.agility.api.transform.FieldTarget;
import dev.agility.api.transform.HookPoint;
import dev.agility.api.transform.InjectionSite;
import dev.agility.api.transform.LocalCapture;
import dev.agility.api.transform.InstructionCallback;
import dev.agility.api.transform.InstructionContext;
import dev.agility.api.transform.RedirectCallback;
import dev.agility.api.transform.RedirectContext;
import dev.agility.api.transform.HookOrder;
import dev.agility.api.transform.InjectionCallback;
import dev.agility.api.transform.InjectionContext;
import dev.agility.api.transform.MethodInvoker;
import dev.agility.api.transform.MethodTarget;
import dev.agility.api.transform.ValueModifier;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

final class HookRegistry {
    private enum Kind { OBSERVER, INJECTION, ARGUMENT, RETURN_VALUE, SITE, CAPTURE, REDIRECT }
    private record Hook(String name, MethodTarget target, HookPoint point, Kind kind, int argument, int priority,
                        MethodHooks.Dispatch dispatch, InjectionSite site, List<LocalCapture> locals) {}
    private final List<Hook> hooks = new ArrayList<>();
    private final Set<String> names = new HashSet<>();
    private final Set<String> targets = new HashSet<>();
    private final Thread owner = Thread.currentThread();
    private final int sampleEvery;
    private boolean frozen;

    HookRegistry() { this(0); }

    HookRegistry(int sampleEvery) {
        if (sampleEvery < 0) { throw new IllegalArgumentException("Hook sampling must be >= 0"); }
        this.sampleEvery = sampleEvery;
    }

    void bootstrap(List<ModDescriptor> mods, ModLayer layer, GameAdapter adapter) throws IOException {
        String side = adapter.environment().name().toLowerCase(java.util.Locale.ROOT);
        for (ModDescriptor mod : mods) {
            if (mod.bootstrap().isEmpty()) { continue; }
            if (!mod.mappings().isEmpty() && !mod.mappings().equals(side)) {
                throw new IOException(mod.id() + " was remapped with " + mod.mappings() + " mappings and cannot hook the " + side
                        + "; build a separate " + side + " JAR");
            }
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            try {
                ClassLoader loader = layer.loader(mod.id());
                thread.setContextClassLoader(loader);
                Class<?> type = Class.forName(mod.bootstrap(), true, loader);
                AgilityBootstrap bootstrap = type.asSubclass(AgilityBootstrap.class).getDeclaredConstructor().newInstance();
                MappedTargets mapped = new MappedTargets(mod);
                bootstrap.onBootstrap(new BootstrapContext() {
                    private String name(String name) {
                        if (name == null || name.isBlank()) { throw new IllegalArgumentException("Hook name is required"); }
                        return mod.id() + "/" + name;
                    }
                    @Override public String modId() { return mod.id(); }
                    @Override public String minecraftVersion() { return adapter.version(); }
                    @Override public MethodTarget resolveMethod(String alias) {
                        if (adapter.hasAlias(alias)) { return adapter.method(alias); }
                        return mapped.method(alias);
                    }
                    @Override public FieldTarget resolveField(String alias) { return mapped.field(alias); }
                    @Override public void hook(String name, MethodTarget target, HookPoint point, Runnable callback) {
                        register(name(name), target, point, callback);
                    }
                    @Override public void inject(String name, MethodTarget target, InjectionCallback callback) {
                        registerInjection(name(name), target, callback);
                    }
                    @Override public void modifyArgument(String name, MethodTarget target, int index, ValueModifier callback) {
                        registerArgument(name(name), target, index, callback);
                    }
                    @Override public void modifyReturn(String name, MethodTarget target, ValueModifier callback) {
                        registerReturn(name(name), target, callback);
                    }
                    @Override public void hook(String name, MethodTarget target, HookPoint point, HookOrder order, Runnable callback) {
                        register(name(name), target, point, order, callback);
                    }
                    @Override public void inject(String name, MethodTarget target, HookOrder order, InjectionCallback callback) {
                        registerInjection(name(name), target, order, callback);
                    }
                    @Override public void modifyArgument(String name, MethodTarget target, int index, HookOrder order, ValueModifier callback) {
                        registerArgument(name(name), target, index, order, callback);
                    }
                    @Override public void modifyReturn(String name, MethodTarget target, HookOrder order, ValueModifier callback) {
                        registerReturn(name(name), target, order, callback);
                    }
                    @Override public void hook(String name, MethodTarget target, InjectionSite site, HookOrder order, Runnable callback) {
                        registerSite(name(name), target, site, order, callback);
                    }
                    @Override public void capture(String name, MethodTarget target, InjectionSite site, List<LocalCapture> locals,
                                                  HookOrder order, InstructionCallback callback) {
                        registerCapture(name(name), target, site, locals, order, callback);
                    }
                    @Override public void redirect(String name, MethodTarget target, InjectionSite site, HookOrder order, RedirectCallback callback) {
                        registerRedirect(name(name), target, site, order, callback);
                    }
                    @Override public FieldAccessor accessor(FieldTarget target) { return MemberAccess.accessor(target); }
                    @Override public MethodInvoker invoker(MethodTarget target) { return MemberAccess.invoker(target); }
                });
            } catch (Exception exception) { throw new IOException("Failed to bootstrap " + mod.id(), exception); }
            finally { thread.setContextClassLoader(previous); }
        }
    }

    void register(String name, MethodTarget target, HookPoint point, Runnable callback) {
        register(name, target, point, HookOrder.DEFAULT, callback);
    }

    void register(String name, MethodTarget target, HookPoint point, HookOrder order, Runnable callback) {
        Objects.requireNonNull(callback, "callback");
        add(name, target, point, Kind.OBSERVER, -1, order,
                new MethodHooks.Dispatch(new Observer(name, new HookMetric(sampleEvery), callback), null, null));
    }

    void registerInjection(String name, MethodTarget target, InjectionCallback callback) {
        registerInjection(name, target, HookOrder.DEFAULT, callback);
    }

    void registerInjection(String name, MethodTarget target, HookOrder order, InjectionCallback callback) {
        Objects.requireNonNull(callback, "callback");
        validate(target);
        add(name, target, HookPoint.HEAD, Kind.INJECTION, -1, order,
                new MethodHooks.Dispatch(null, null, new Injection(name, new HookMetric(sampleEvery), callback, Type.getReturnType(target.descriptor()))));
    }

    void registerArgument(String name, MethodTarget target, int index, ValueModifier callback) {
        registerArgument(name, target, index, HookOrder.DEFAULT, callback);
    }

    void registerArgument(String name, MethodTarget target, int index, HookOrder order, ValueModifier callback) {
        Objects.requireNonNull(callback, "callback");
        validate(target);
        Type[] arguments = Type.getArgumentTypes(target.descriptor());
        if (index < 0 || index >= arguments.length) { throw new IllegalArgumentException("Argument index out of range: " + index); }
        add(name, target, HookPoint.HEAD, Kind.ARGUMENT, index, order,
                new MethodHooks.Dispatch(null, new Modifier(name, new HookMetric(sampleEvery), callback, arguments[index]), null));
    }

    void registerReturn(String name, MethodTarget target, ValueModifier callback) {
        registerReturn(name, target, HookOrder.DEFAULT, callback);
    }

    void registerReturn(String name, MethodTarget target, HookOrder order, ValueModifier callback) {
        Objects.requireNonNull(callback, "callback");
        validate(target);
        Type result = Type.getReturnType(target.descriptor());
        if (result.getSort() == Type.VOID) { throw new IllegalArgumentException("Cannot modify a void return"); }
        add(name, target, HookPoint.RETURN, Kind.RETURN_VALUE, -1, order,
                new MethodHooks.Dispatch(null, new Modifier(name, new HookMetric(sampleEvery), callback, result), null));
    }

    void registerSite(String name, MethodTarget target, InjectionSite site, HookOrder order, Runnable callback) {
        Objects.requireNonNull(callback);
        addSite(name, target, site, Kind.SITE, List.of(), order,
                new MethodHooks.Dispatch(new Observer(name, new HookMetric(sampleEvery), callback), null, null));
    }

    void registerCapture(String name, MethodTarget target, InjectionSite site, List<LocalCapture> locals,
                         HookOrder order, InstructionCallback callback) {
        Objects.requireNonNull(callback); locals = List.copyOf(locals);
        if (locals.stream().map(LocalCapture::slot).distinct().count() != locals.size()) {
            throw new IllegalArgumentException("Duplicate captured slot");
        }
        addSite(name, target, site, Kind.CAPTURE, locals, order,
                new MethodHooks.Dispatch(null, null, null, new Capture(name, new HookMetric(sampleEvery), callback), null));
    }

    void registerRedirect(String name, MethodTarget target, InjectionSite site, HookOrder order, RedirectCallback callback) {
        Objects.requireNonNull(callback); Objects.requireNonNull(site);
        if ((site.kind() != InjectionSite.Kind.INVOKE && site.kind() != InjectionSite.Kind.FIELD)
                || site.shift() != InjectionSite.Shift.BEFORE) {
            throw new IllegalArgumentException("Redirect requires a BEFORE INVOKE or FIELD site");
        }
        Type result = site.kind() == InjectionSite.Kind.INVOKE ? Type.getReturnType(site.method().descriptor())
                : site.operation() == InjectionSite.FieldOperation.WRITE ? Type.VOID_TYPE : Type.getType(site.field().descriptor());
        addSite(name, target, site, Kind.REDIRECT, List.of(), order,
                new MethodHooks.Dispatch(null, null, null, null, new Redirect(name, new HookMetric(sampleEvery), callback, result)));
    }

    private void addSite(String name, MethodTarget target, InjectionSite site, Kind kind, List<LocalCapture> locals,
                         HookOrder order, MethodHooks.Dispatch dispatch) {
        Objects.requireNonNull(site);
        if (site.method() != null) { java.lang.constant.MethodTypeDesc.ofDescriptor(site.method().descriptor()); }
        add(name, target, HookPoint.HEAD, kind, -1, order, dispatch);
        int last = hooks.size() - 1;
        Hook old = hooks.get(last);
        hooks.set(last, new Hook(old.name, old.target, old.point, old.kind, old.argument, old.priority, old.dispatch, site, locals));
    }

    private void add(String name, MethodTarget target, HookPoint point, Kind kind, int argument, HookOrder order, MethodHooks.Dispatch dispatch) {
        if (frozen || Thread.currentThread() != owner) { throw new IllegalStateException("Hook registration is startup-thread only"); }
        validate(target);
        Objects.requireNonNull(order, "order");
        Objects.requireNonNull(point, "point");
        if (name == null || name.isBlank() || name.endsWith("/")) { throw new IllegalArgumentException("Hook name is required"); }
        if (!names.add(name)) { throw new IllegalArgumentException("Duplicate hook: " + name); }
        hooks.add(new Hook(name, target, point, kind, argument, order.priority(), dispatch, null, List.of()));
        targets.add(target.className().replace('.', '/'));
    }

    static void validate(MethodTarget target) {
        Objects.requireNonNull(target, "target");
        MemberAccess.checkOwner(target.className());
        String field = "(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;|\\[+(?:[ZBCSIJFD]|L[A-Za-z0-9_$/]+;))";
        if (!target.descriptor().matches("\\(" + field + "*\\)(?:V|" + field + ")")) {
            throw new IllegalArgumentException("Invalid method descriptor: " + target.descriptor());
        }
    }

    void freeze() {
        frozen = true;
        MethodHooks.install(hooks.stream().map(Hook::dispatch).toArray(MethodHooks.Dispatch[]::new));
    }

    Set<String> targets() { return Set.copyOf(targets); }
    boolean targets(String internalName) { return targets.contains(internalName); }
    int size() { return hooks.size(); }

    record HookProfile(String mod, String name, String kind, String target, String point, boolean active, HookMetric.Snapshot metric) {}

    List<HookProfile> profiles() {
        List<HookProfile> result = new ArrayList<>(hooks.size());
        for (Hook hook : hooks) {
            Scoped scoped = scoped(hook.dispatch);
            int slash = hook.name.indexOf('/');
            String target = hook.target.className() + "." + hook.target.methodName() + hook.target.descriptor();
            String point = hook.site == null ? hook.point.name() : hook.site.toString();
            result.add(new HookProfile(slash < 0 ? "" : hook.name.substring(0, slash), slash < 0 ? hook.name : hook.name.substring(slash + 1),
                    hook.kind.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'), target, point,
                    scoped.active.get(), scoped.metric.snapshot()));
        }
        return result;
    }

    private static Scoped scoped(MethodHooks.Dispatch dispatch) {
        Object callback = dispatch.observer() != null ? dispatch.observer() : dispatch.modifier() != null ? dispatch.modifier()
                : dispatch.injection() != null ? dispatch.injection() : dispatch.capture() != null ? dispatch.capture() : dispatch.redirect();
        return (Scoped) callback;
    }

    String diagnostics() {
        StringBuilder result = new StringBuilder("[");
        for (int i = 0; i < hooks.size(); i++) {
            if (i > 0) { result.append(','); }
            Hook hook = hooks.get(i);
            result.append("{\"name\":").append(ProfileReport.quote(hook.name))
                    .append(",\"target\":").append(ProfileReport.quote(hook.target.toString()))
                    .append(",\"kind\":").append(ProfileReport.quote(hook.kind.name()))
                    .append(",\"point\":").append(ProfileReport.quote(hook.point.name()))
                    .append(",\"priority\":").append(hook.priority)
                    .append(",\"site\":").append(hook.site == null ? "null" : ProfileReport.quote(hook.site.toString()))
                    .append(",\"argumentIndex\":").append(hook.argument < 0 ? "null" : Integer.toString(hook.argument))
                    .append(",\"captureSlots\":[");
            for (int slot = 0; slot < hook.locals.size(); slot++) {
                if (slot > 0) { result.append(','); }
                LocalCapture capture = hook.locals.get(slot);
                result.append("{\"slot\":").append(capture.slot()).append(",\"descriptor\":")
                        .append(ProfileReport.quote(capture.descriptor())).append('}');
            }
            result.append("],\"estimatedCost\":").append(ProfileReport.quote(estimatedCost(hook))).append('}');
        }
        return result.append(']').toString();
    }

    private static boolean mutates(Hook hook) {
        return hook.kind == Kind.INJECTION || hook.kind == Kind.ARGUMENT || hook.kind == Kind.RETURN_VALUE || hook.kind == Kind.REDIRECT;
    }

    private static String estimatedCost(Hook hook) {
        return switch (hook.kind) {
            case OBSERVER, SITE -> "callback dispatch; no per-site event allocation";
            case INJECTION -> "allocates context and argument snapshot; boxes primitive arguments";
            case ARGUMENT, RETURN_VALUE -> "callback dispatch; primitive values are boxed";
            case CAPTURE -> "allocates slot/value/type arrays and context; boxes primitive locals";
            case REDIRECT -> "allocates operand array and result; boxes primitive operands/results";
        };
    }

    private static boolean overlappingInstructionSites(Hook left, Hook right) {
        if (left.site == null || right.site == null || !left.site.equals(right.site)) { return false; }
        return left.site.ordinal() < 0 || right.site.ordinal() < 0 || left.site.ordinal() == right.site.ordinal();
    }

    List<String> conflicts() {
        List<String> result = new ArrayList<>();
        for (int i = 0; i < hooks.size(); i++) {
            Hook left = hooks.get(i);
            for (int j = i + 1; j < hooks.size(); j++) {
                Hook right = hooks.get(j);
                if (left.target.equals(right.target) && mutates(left) && mutates(right)
                        && (left.kind == Kind.INJECTION || right.kind == Kind.INJECTION
                        || (left.kind == right.kind && left.kind == Kind.ARGUMENT && left.argument == right.argument)
                        || (left.kind == Kind.RETURN_VALUE && right.kind == Kind.RETURN_VALUE)
                        || (left.kind == Kind.REDIRECT && right.kind == Kind.REDIRECT
                            && overlappingInstructionSites(left, right)))) {
                    result.add(left.name + " and " + right.name + " both modify " + left.target
                            + "; priorities " + left.priority + " and " + right.priority
                            + "; higher priority runs first, ties use dependency/registration order; cancellation skips later hooks");
                }
            }
        }
        return List.copyOf(result);
    }

    byte[] transform(byte[] original) {
        return transformMethods(transformInstructions(original));
    }

    byte[] transformInstructions(byte[] original) {
        List<InstructionTransformer.Spec> instructions = new ArrayList<>();
        ClassReader reader = new ClassReader(original);
        String selectedClass = reader.getClassName().replace('/', '.');
        for (int id = 0; id < hooks.size(); id++) {
            Hook hook = hooks.get(id);
            if (hook.site != null && hook.target.className().equals(selectedClass)) {
                instructions.add(new InstructionTransformer.Spec(id, hook.name, hook.target, hook.site, hook.locals,
                        hook.kind == Kind.REDIRECT, hook.kind == Kind.CAPTURE, hook.priority));
            }
        }
        return instructions.isEmpty() ? original : InstructionTransformer.transform(original, instructions);
    }

    byte[] transformMethods(byte[] original) {
        ClassReader reader = new ClassReader(original);
        String binary = reader.getClassName().replace('/', '.');
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < hooks.size(); i++) {
            if (hooks.get(i).site == null && hooks.get(i).target.className().equals(binary)) { selected.add(i); }
        }
        if (selected.isEmpty()) { return original; }
        int[] found = new int[hooks.size()], sites = new int[hooks.size()];
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                       String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                List<Integer> matching = selected.stream().filter(id -> hooks.get(id).target.methodName().equals(name)
                        && hooks.get(id).target.descriptor().equals(descriptor))
                        .sorted(java.util.Comparator.comparingInt((Integer id) -> hooks.get(id).priority).reversed()).toList();
                if (matching.isEmpty()) { return delegate; }
                if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                    throw new IllegalArgumentException("Cannot hook abstract/native method " + binary + "." + name);
                }
                matching.forEach(id -> found[id]++);
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    private final Type[] arguments = Type.getArgumentTypes(descriptor);
                    private final Type result = Type.getReturnType(descriptor);
                    private int slot(int argument) {
                        int slot = (access & Opcodes.ACC_STATIC) == 0 ? 1 : 0;
                        for (int i = 0; i < argument; i++) { slot += arguments[i].getSize(); }
                        return slot;
                    }
                    private void modify(int id, Type type) {
                        box(this.mv, type);
                        super.visitLdcInsn(id);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agility/loader/MethodHooks", "modify", "(Ljava/lang/Object;I)Ljava/lang/Object;", false);
                        unbox(this.mv, type);
                    }
                    private void inject(int id) {
                        super.visitLdcInsn(id);
                        if ((access & Opcodes.ACC_STATIC) == 0) { super.visitVarInsn(Opcodes.ALOAD, 0); }
                        else { super.visitInsn(Opcodes.ACONST_NULL); }
                        super.visitLdcInsn(arguments.length);
                        super.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
                        for (int i = 0; i < arguments.length; i++) {
                            super.visitInsn(Opcodes.DUP); super.visitLdcInsn(i);
                            super.visitVarInsn(arguments[i].getOpcode(Opcodes.ILOAD), slot(i));
                            box(this.mv, arguments[i]); super.visitInsn(Opcodes.AASTORE);
                        }
                        String context = "dev/agility/api/transform/InjectionContext";
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agility/loader/MethodHooks", "enter",
                                "(ILjava/lang/Object;[Ljava/lang/Object;)L" + context + ";", false);
                        super.visitInsn(Opcodes.DUP);
                        super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, context, "cancelled", "()Z", false);
                        Label proceed = new Label(); super.visitJumpInsn(Opcodes.IFEQ, proceed);
                        if (result.getSort() == Type.VOID) { super.visitInsn(Opcodes.POP); }
                        else {
                            super.visitMethodInsn(Opcodes.INVOKEVIRTUAL, context, "returnValue", "()Ljava/lang/Object;", false);
                            unbox(this.mv, result);
                        }
                        super.visitInsn(result.getOpcode(Opcodes.IRETURN));
                        super.visitLabel(proceed);
                        super.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{context});
                        super.visitInsn(Opcodes.POP);
                    }
                    private void emit(HookPoint point) {
                        for (int id : matching) {
                            Hook hook = hooks.get(id);
                            if (hook.point != point) { continue; }
                            sites[id]++;
                            switch (hook.kind) {
                                case OBSERVER -> {
                                    super.visitLdcInsn(id);
                                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agility/loader/MethodHooks", "invoke", "(I)V", false);
                                }
                                case ARGUMENT -> {
                                    Type argument = arguments[hook.argument];
                                    super.visitVarInsn(argument.getOpcode(Opcodes.ILOAD), slot(hook.argument));
                                    modify(id, argument);
                                    super.visitVarInsn(argument.getOpcode(Opcodes.ISTORE), slot(hook.argument));
                                }
                                case RETURN_VALUE -> modify(id, result);
                                case INJECTION -> inject(id);
                                default -> throw new IllegalStateException("Unexpected instruction hook");
                            }
                        }
                    }
                    @Override public void visitCode() { super.visitCode(); emit(HookPoint.HEAD); }
                    @Override public void visitInsn(int opcode) {
                        if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) { emit(HookPoint.RETURN); }
                        super.visitInsn(opcode);
                    }
                };
            }
        }, 0);
        for (int id : selected) {
            if (found[id] != 1 || sites[id] == 0) {
                throw new IllegalArgumentException("Hook " + hooks.get(id).name + " did not match exactly one executable method: " + hooks.get(id).target);
            }
        }
        return writer.toByteArray();
    }

    private static String wrapper(Type type) {
        return switch (type.getSort()) {
            case Type.BOOLEAN -> "java/lang/Boolean"; case Type.BYTE -> "java/lang/Byte";
            case Type.CHAR -> "java/lang/Character"; case Type.SHORT -> "java/lang/Short";
            case Type.INT -> "java/lang/Integer"; case Type.FLOAT -> "java/lang/Float";
            case Type.LONG -> "java/lang/Long"; case Type.DOUBLE -> "java/lang/Double";
            default -> null;
        };
    }

    static void box(MethodVisitor visitor, Type type) {
        String wrapper = wrapper(type);
        if (wrapper != null) { visitor.visitMethodInsn(Opcodes.INVOKESTATIC, wrapper, "valueOf", "(" + type.getDescriptor() + ")L" + wrapper + ";", false); }
    }

    static void unbox(MethodVisitor visitor, Type type) {
        String wrapper = wrapper(type);
        visitor.visitTypeInsn(Opcodes.CHECKCAST, wrapper == null ? type.getInternalName() : wrapper);
        if (wrapper != null) { visitor.visitMethodInsn(Opcodes.INVOKEVIRTUAL, wrapper, type.getClassName() + "Value", "()" + type.getDescriptor(), false); }
    }

    private abstract static class Scoped {
        final String name;
        final HookMetric metric;
        final ClassLoader scope = Thread.currentThread().getContextClassLoader();
        final AtomicBoolean active = new AtomicBoolean(true);
        Scoped(String name, HookMetric metric) { this.name = name; this.metric = metric; }
        final ClassLoader enter() {
            Thread thread = Thread.currentThread();
            ClassLoader previous = thread.getContextClassLoader();
            if (previous != scope) { thread.setContextClassLoader(scope); }
            return previous;
        }
        final void exit(ClassLoader previous) {
            if (Thread.currentThread().getContextClassLoader() != previous) { Thread.currentThread().setContextClassLoader(previous); }
        }
        final void fail(Throwable exception) {
            metric.failed();
            if (active.compareAndSet(true, false)) {
                System.err.println("[Agility] Disabled failing method hook " + name);
                exception.printStackTrace(System.err);
            }
        }
    }
    private static final class Observer extends Scoped implements Runnable {
        private final Runnable callback;
        Observer(String name, HookMetric metric, Runnable callback) { super(name, metric); this.callback = callback; }
        @Override public void run() {
            if (!active.get()) { return; }
            long started = metric.begin();
            ClassLoader previous = enter();
            try { callback.run(); } catch (Exception | LinkageError exception) { fail(exception); } finally { exit(previous); metric.end(started); }
        }
    }
    private static final class Modifier extends Scoped implements UnaryOperator<Object> {
        private final ValueModifier callback;
        private final Type type;
        Modifier(String name, HookMetric metric, ValueModifier callback, Type type) { super(name, metric); this.callback = callback; this.type = type; }
        @Override public Object apply(Object value) {
            if (!active.get()) { return value; }
            long started = metric.begin();
            ClassLoader previous = enter();
            try { Object result = callback.modify(value); RuntimeTypes.check(type, result); return result; }
            catch (Exception | LinkageError exception) { fail(exception); return value; }
            finally { exit(previous); metric.end(started); }
        }
    }
    private static final class Capture extends Scoped implements java.util.function.Consumer<InstructionContext> {
        private final InstructionCallback callback;
        Capture(String name, HookMetric metric, InstructionCallback callback) { super(name, metric); this.callback = callback; }
        @Override public void accept(InstructionContext context) {
            if (!active.get()) { return; }
            long started = metric.begin();
            ClassLoader previous = enter();
            try { callback.at(context); } catch (Exception | LinkageError exception) { context.discardChanges(); fail(exception); } finally { exit(previous); metric.end(started); }
        }
    }
    private static final class Redirect extends Scoped implements BiFunction<Object, Object[], MethodHooks.RedirectResult> {
        private static final MethodHooks.RedirectResult ORIGINAL = new MethodHooks.RedirectResult(false, null);
        private final RedirectCallback callback;
        private final Type result;
        Redirect(String name, HookMetric metric, RedirectCallback callback, Type result) { super(name, metric); this.callback = callback; this.result = result; }
        @Override public MethodHooks.RedirectResult apply(Object receiver, Object[] arguments) {
            if (!active.get()) { return ORIGINAL; }
            long started = metric.begin();
            ClassLoader previous = enter();
            try {
                Object value = callback.redirect(new RedirectContext(receiver, arguments));
                RuntimeTypes.check(result, value);
                return new MethodHooks.RedirectResult(true, value);
            } catch (Exception | LinkageError exception) { fail(exception); return ORIGINAL; }
            finally { exit(previous); metric.end(started); }
        }
    }
    private static final class Injection extends Scoped implements BiFunction<Object, Object[], InjectionContext> {
        private final InjectionCallback callback;
        private final Type result;
        Injection(String name, HookMetric metric, InjectionCallback callback, Type result) { super(name, metric); this.callback = callback; this.result = result; }
        @Override public InjectionContext apply(Object receiver, Object[] arguments) {
            InjectionContext context = new InjectionContext(receiver, arguments);
            if (!active.get()) { return context; }
            long started = metric.begin();
            ClassLoader previous = enter();
            try {
                callback.inject(context);
                if (context.cancelled()) { RuntimeTypes.check(result, context.returnValue()); }
                return context;
            } catch (Exception | LinkageError exception) { fail(exception); return new InjectionContext(receiver, arguments); }
            finally { exit(previous); metric.end(started); }
        }
    }
}
