package dev.agility.loader;

import dev.agility.api.transform.InjectionSite;
import dev.agility.api.transform.LocalCapture;
import dev.agility.api.transform.MethodTarget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicInterpreter;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.Frame;

final class InstructionTransformer {
    record Spec(int id, String name, MethodTarget target, InjectionSite site, List<LocalCapture> locals,
                boolean redirect, boolean capture, int priority) {}
    private static final Object NOT_CONSTANT = new Object();
    private static final String DISPATCH = "dev/agility/loader/MethodHooks";
    private static final String RESULT = DISPATCH + "$RedirectResult";
    private InstructionTransformer() {}

    static byte[] transform(byte[] original, List<Spec> specs) {
        ClassNode type = new ClassNode(Opcodes.ASM9);
        new ClassReader(original).accept(type, ClassReader.EXPAND_FRAMES);
        for (Spec spec : specs) {
            long matches = type.methods.stream().filter(method -> matches(method, spec)).count();
            if (matches != 1) { throw fail(spec, "expected exactly one enclosing method, got " + matches); }
        }
        for (MethodNode method : List.copyOf(type.methods)) {
            List<Spec> matching = specs.stream().filter(spec -> matches(method, spec))
                    .sorted(Comparator.comparingInt(Spec::priority).reversed()).toList();
            if (matching.isEmpty()) { continue; }
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                throw fail(matching.getFirst(), "abstract/native method has no executable sites");
            }
            AbstractInsnNode[] nodes = method.instructions.toArray();
            Map<AbstractInsnNode, List<Spec>> selected = new IdentityHashMap<>();
            for (Spec spec : matching) {
                List<AbstractInsnNode> sites = select(nodes, spec.site);
                if (spec.site.ordinal() >= 0) {
                    sites = spec.site.ordinal() < sites.size() ? List.of(sites.get(spec.site.ordinal())) : List.of();
                }
                if (sites.isEmpty()) { throw fail(spec, "selector/ordinal matched no original instructions"); }
                for (AbstractInsnNode instruction : sites) {
                    List<Spec> at = selected.computeIfAbsent(instruction, ignored -> new ArrayList<>());
                    if (spec.redirect) {
                        for (Spec previous : at) {
                            if (previous.redirect) { throw fail(spec, "redirect conflicts with " + previous.name + " at the same instruction"); }
                        }
                        if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESPECIAL) {
                            throw fail(spec, "INVOKESPECIAL/constructor redirects are unsupported");
                        }
                    }
                    at.add(spec);
                }
            }
            Frame<BasicValue>[] frames = null;
            CaptureInterpreter interpreter = new CaptureInterpreter();
            if (matching.stream().anyMatch(Spec::capture)) {
                try { frames = new CaptureAnalyzer(interpreter).analyze(type.name, method); }
                catch (AnalyzerException failure) { throw new IllegalArgumentException("Cannot analyze local captures in " + type.name + "." + method.name, failure); }
            }
            InsnList entry = new InsnList();
            for (int index = 0; index < nodes.length; index++) {
                AbstractInsnNode originalNode = nodes[index];
                List<Spec> at = selected.get(originalNode);
                if (at == null) { continue; }
                AbstractInsnNode anchor = originalNode;
                InsnList before = new InsnList(), after = new InsnList();
                for (Spec spec : at) {
                    if (spec.redirect) {
                        anchor = redirect(type, originalNode, spec);
                        method.instructions.set(originalNode, anchor);
                        continue;
                    }
                    MethodNode emitted = new MethodNode(Opcodes.ASM9);
                    if (spec.capture) {
                        Frame<BasicValue> frame = frames[index];
                        if (frame == null) { throw fail(spec, "cannot capture locals at unreachable code"); }
                        if (spec.site.shift() == InjectionSite.Shift.AFTER) {
                            frame = new CaptureFrame(frame);
                            try { frame.execute(originalNode, interpreter); }
                            catch (AnalyzerException failure) { throw fail(spec, "cannot analyze AFTER site: " + failure.getMessage()); }
                        }
                        List<Type> localTypes = validateLocals(spec, frame);
                        emitCapture(emitted, method, spec, localTypes);
                    } else {
                        emitted.visitLdcInsn(spec.id);
                        emitted.visitMethodInsn(Opcodes.INVOKESTATIC, DISPATCH, "invoke", "(I)V", false);
                    }
                    if (spec.site.kind() == InjectionSite.Kind.HEAD) { entry.add(emitted.instructions); }
                    else { (spec.site.shift() == InjectionSite.Shift.BEFORE ? before : after).add(emitted.instructions); }
                }
                method.instructions.insertBefore(anchor, before);
                method.instructions.insert(anchor, after);
            }
            method.instructions.insert(entry);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        return writer.toByteArray();
    }

    private static boolean matches(MethodNode method, Spec spec) {
        return method.name.equals(spec.target.methodName()) && method.desc.equals(spec.target.descriptor());
    }
    private static IllegalArgumentException fail(Spec spec, String reason) {
        return new IllegalArgumentException("Hook " + spec.name + " on " + spec.target + ": " + reason);
    }

    private static List<AbstractInsnNode> select(AbstractInsnNode[] nodes, InjectionSite site) {
        List<AbstractInsnNode> result = new ArrayList<>();
        for (AbstractInsnNode node : nodes) {
            if (node.getOpcode() < 0) { continue; }
            boolean match = switch (site.kind()) {
                case HEAD -> result.isEmpty();
                case RETURN, TAIL -> node.getOpcode() >= Opcodes.IRETURN && node.getOpcode() <= Opcodes.RETURN;
                case INVOKE -> node instanceof MethodInsnNode call
                        && call.owner.equals(site.method().className().replace('.', '/'))
                        && call.name.equals(site.method().methodName()) && call.desc.equals(site.method().descriptor());
                case FIELD -> node instanceof FieldInsnNode field
                        && field.owner.equals(site.field().className().replace('.', '/'))
                        && field.name.equals(site.field().fieldName()) && field.desc.equals(site.field().descriptor())
                        && ((field.getOpcode() == Opcodes.GETFIELD || field.getOpcode() == Opcodes.GETSTATIC)
                            == (site.operation() == InjectionSite.FieldOperation.READ));
                case CONSTANT -> constant(node) != NOT_CONSTANT && Objects.equals(constant(node), site.constant());
            };
            if (match) { result.add(node); }
            if (match && site.kind() == InjectionSite.Kind.HEAD) { break; }
        }
        if (site.kind() == InjectionSite.Kind.TAIL && !result.isEmpty()) { return List.of(result.getLast()); }
        return result;
    }

    private static Object constant(AbstractInsnNode node) {
        int opcode = node.getOpcode();
        if (opcode == Opcodes.ACONST_NULL) { return null; }
        if (opcode >= Opcodes.ICONST_M1 && opcode <= Opcodes.ICONST_5) { return opcode - Opcodes.ICONST_0; }
        if (opcode >= Opcodes.LCONST_0 && opcode <= Opcodes.LCONST_1) { return (long) (opcode - Opcodes.LCONST_0); }
        if (opcode >= Opcodes.FCONST_0 && opcode <= Opcodes.FCONST_2) { return (float) (opcode - Opcodes.FCONST_0); }
        if (opcode >= Opcodes.DCONST_0 && opcode <= Opcodes.DCONST_1) { return (double) (opcode - Opcodes.DCONST_0); }
        if (node instanceof IntInsnNode number && (opcode == Opcodes.BIPUSH || opcode == Opcodes.SIPUSH)) { return number.operand; }
        if (node instanceof LdcInsnNode ldc && (ldc.cst instanceof Number || ldc.cst instanceof String)) { return ldc.cst; }
        return NOT_CONSTANT;
    }

    private static List<Type> validateLocals(Spec spec, Frame<BasicValue> frame) {
        List<Type> actualTypes = new ArrayList<>(spec.locals.size());
        for (LocalCapture local : spec.locals) {
            if (local.slot() >= frame.getLocals()) { throw fail(spec, "local slot " + local.slot() + " is out of range"); }
            BasicValue value = frame.getLocal(local.slot());
            Type actual = value == null ? null : value.getType();
            Type expected = Type.getType(local.descriptor());
            boolean valid = !(value instanceof Uninitialized) && actual != null && (actual.equals(expected)
                    || (isInt(actual) && isInt(expected))
                    || (reference(actual) && reference(expected)
                        && (actual.equals(BasicInterpreter.NULL_TYPE) || expected.equals(Type.getType(Object.class)))));
            if (!valid) { throw fail(spec, "local slot " + local.slot() + " expected " + expected + " but analysis found " + actual
                    + " (uninitialized, merged or mismatched locals cannot be captured)"); }
            actualTypes.add(actual.equals(BasicInterpreter.NULL_TYPE) ? expected : actual);
        }
        return List.copyOf(actualTypes);
    }
    private static boolean reference(Type type) { return type.getSort() == Type.OBJECT || type.getSort() == Type.ARRAY; }
    private static boolean isInt(Type type) { return type.getSort() >= Type.BOOLEAN && type.getSort() <= Type.INT; }

    private static void emitCapture(MethodVisitor output, MethodNode method, Spec spec, List<Type> actualTypes) {
        output.visitLdcInsn(spec.id);
        if ((method.access & Opcodes.ACC_STATIC) == 0) { output.visitVarInsn(Opcodes.ALOAD, 0); }
        else { output.visitInsn(Opcodes.ACONST_NULL); }
        output.visitLdcInsn(spec.locals.size()); output.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_INT);
        for (int index = 0; index < spec.locals.size(); index++) {
            output.visitInsn(Opcodes.DUP); output.visitLdcInsn(index); output.visitLdcInsn(spec.locals.get(index).slot()); output.visitInsn(Opcodes.IASTORE);
        }
        output.visitLdcInsn(spec.locals.size()); output.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
        for (int index = 0; index < spec.locals.size(); index++) {
            LocalCapture local = spec.locals.get(index); Type type = Type.getType(local.descriptor());
            output.visitInsn(Opcodes.DUP); output.visitLdcInsn(index);
            output.visitVarInsn(type.getOpcode(Opcodes.ILOAD), local.slot()); HookRegistry.box(output, type);
            output.visitInsn(Opcodes.AASTORE);
        }
        output.visitLdcInsn(spec.locals.size()); output.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Class");
        for (int index = 0; index < spec.locals.size(); index++) {
            Type type = actualTypes.get(index);
            output.visitInsn(Opcodes.DUP); output.visitLdcInsn(index);
            if (type.getSort() >= Type.BOOLEAN && type.getSort() <= Type.DOUBLE) {
                String wrapper = switch (type.getSort()) {
                    case Type.BOOLEAN -> "java/lang/Boolean"; case Type.BYTE -> "java/lang/Byte";
                    case Type.CHAR -> "java/lang/Character"; case Type.SHORT -> "java/lang/Short";
                    case Type.INT -> "java/lang/Integer"; case Type.FLOAT -> "java/lang/Float";
                    case Type.LONG -> "java/lang/Long"; default -> "java/lang/Double";
                };
                output.visitFieldInsn(Opcodes.GETSTATIC, wrapper, "TYPE", "Ljava/lang/Class;");
            } else { output.visitLdcInsn(type); }
            output.visitInsn(Opcodes.AASTORE);
        }
        output.visitMethodInsn(Opcodes.INVOKESTATIC, DISPATCH, "capture", "(ILjava/lang/Object;[I[Ljava/lang/Object;[Ljava/lang/Class;)Ldev/agility/api/transform/InstructionContext;", false);
        for (int index = 0; index < spec.locals.size(); index++) {
            LocalCapture local = spec.locals.get(index);
            Type actual = actualTypes.get(index);
            output.visitInsn(Opcodes.DUP); output.visitLdcInsn(local.slot());
            output.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "dev/agility/api/transform/InstructionContext", "local", "(I)Ljava/lang/Object;", false);
            HookRegistry.unbox(output, actual);
            output.visitVarInsn(actual.getOpcode(Opcodes.ISTORE), local.slot());
        }
        output.visitInsn(Opcodes.POP);
    }

    private static AbstractInsnNode redirect(ClassNode enclosing, AbstractInsnNode instruction, Spec spec) {
        boolean instance;
        String owner;
        Type[] arguments;
        Type result;
        if (instruction instanceof MethodInsnNode call) {
            instance = call.getOpcode() != Opcodes.INVOKESTATIC; owner = call.owner;
            arguments = Type.getArgumentTypes(call.desc); result = Type.getReturnType(call.desc);
        } else {
            FieldInsnNode field = (FieldInsnNode) instruction; owner = field.owner;
            instance = field.getOpcode() == Opcodes.GETFIELD || field.getOpcode() == Opcodes.PUTFIELD;
            boolean write = field.getOpcode() == Opcodes.PUTFIELD || field.getOpcode() == Opcodes.PUTSTATIC;
            arguments = write ? new Type[]{Type.getType(field.desc)} : new Type[0];
            result = write ? Type.VOID_TYPE : Type.getType(field.desc);
        }
        List<Type> operands = new ArrayList<>();
        if (instance) { operands.add(Type.getObjectType(owner)); }
        operands.addAll(List.of(arguments));
        String descriptor = Type.getMethodDescriptor(result, operands.toArray(Type[]::new));
        String helperName = "$agility$redirect$" + spec.id;
        while (true) {
            String candidate = helperName;
            if (enclosing.methods.stream().noneMatch(method -> method.name.equals(candidate))) { break; }
            helperName += "$";
        }
        if ((enclosing.access & Opcodes.ACC_INTERFACE) != 0 && enclosing.version < Opcodes.V9) {
            throw fail(spec, "redirect helpers require Java 9+ interfaces");
        }
        MethodNode helper = new MethodNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC,
                helperName, descriptor, null, null);
        helper.visitCode(); helper.visitLdcInsn(spec.id);
        if (instance) { helper.visitVarInsn(Opcodes.ALOAD, 0); } else { helper.visitInsn(Opcodes.ACONST_NULL); }
        helper.visitLdcInsn(arguments.length); helper.visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object");
        int slot = instance ? 1 : 0;
        for (int index = 0; index < arguments.length; index++) {
            Type type = arguments[index];
            helper.visitInsn(Opcodes.DUP); helper.visitLdcInsn(index);
            helper.visitVarInsn(type.getOpcode(Opcodes.ILOAD), slot); HookRegistry.box(helper, type);
            helper.visitInsn(Opcodes.AASTORE); slot += type.getSize();
        }
        helper.visitMethodInsn(Opcodes.INVOKESTATIC, DISPATCH, "redirect", "(ILjava/lang/Object;[Ljava/lang/Object;)L" + RESULT + ";", false);
        helper.visitInsn(Opcodes.DUP); helper.visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT, "replaced", "()Z", false);
        org.objectweb.asm.Label original = new org.objectweb.asm.Label();
        helper.visitJumpInsn(Opcodes.IFEQ, original);
        if (result.getSort() == Type.VOID) { helper.visitInsn(Opcodes.POP); }
        else {
            helper.visitMethodInsn(Opcodes.INVOKEVIRTUAL, RESULT, "value", "()Ljava/lang/Object;", false);
            HookRegistry.unbox(helper, result);
        }
        helper.visitInsn(result.getOpcode(Opcodes.IRETURN));
        helper.visitLabel(original); helper.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{RESULT}); helper.visitInsn(Opcodes.POP);
        slot = 0;
        boolean narrowReceiver = instance && protectedReceiver(enclosing.name, owner, instruction, new java.util.HashSet<>());
        for (Type operand : operands) {
            helper.visitVarInsn(operand.getOpcode(Opcodes.ILOAD), slot);
            if (slot == 0 && narrowReceiver) { helper.visitTypeInsn(Opcodes.CHECKCAST, enclosing.name); }
            slot += operand.getSize();
        }
        instruction.clone(Map.of()).accept(helper);
        helper.visitInsn(result.getOpcode(Opcodes.IRETURN)); helper.visitMaxs(0, slot); helper.visitEnd();
        enclosing.methods.add(helper);
        return new MethodInsnNode(Opcodes.INVOKESTATIC, enclosing.name, helperName, descriptor,
                (enclosing.access & Opcodes.ACC_INTERFACE) != 0);
    }

    private static boolean protectedReceiver(String enclosing, String owner, AbstractInsnNode instruction, java.util.Set<String> visited) {
        if (enclosing.equals(owner) || !visited.add(owner)) { return false; }
        Class<?> platform = platformClass(owner);
        if (platform != null) { return protectedPlatformMember(enclosing, platform, instruction, new java.util.HashSet<>()); }
        try {
            byte[] resource = GameResources.read(InstructionTransformer.class.getClassLoader(), owner + ".class");
            if (resource == null) { return false; }
            ClassNode type = new ClassNode(Opcodes.ASM9);
            new ClassReader(resource).accept(type, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            Integer access = null;
            if (instruction instanceof MethodInsnNode call) {
                for (MethodNode method : type.methods) { if (method.name.equals(call.name) && method.desc.equals(call.desc)) { access = method.access; break; } }
            } else {
                FieldInsnNode field = (FieldInsnNode) instruction;
                for (var member : type.fields) { if (member.name.equals(field.name) && member.desc.equals(field.desc)) { access = member.access; break; } }
            }
            if (access != null) {
                return (access & Opcodes.ACC_PROTECTED) != 0
                        && !enclosing.substring(0, Math.max(0,enclosing.lastIndexOf('/'))).equals(owner.substring(0, Math.max(0,owner.lastIndexOf('/'))));
            }
            if (type.superName != null && protectedReceiver(enclosing,type.superName,instruction,visited)) { return true; }
            for (String parent : type.interfaces) { if (protectedReceiver(enclosing,parent,instruction,visited)) { return true; } }
            return false;
        } catch (java.io.IOException failure) { throw new IllegalArgumentException("Cannot inspect redirect member " + owner, failure); }
    }

    private static Class<?> platformClass(String owner) {
        try { return Class.forName(owner.replace('/', '.'), false, ClassLoader.getPlatformClassLoader()); }
        catch (ClassNotFoundException | LinkageError missing) { return null; }
    }

    private static boolean protectedPlatformMember(String enclosing, Class<?> type, AbstractInsnNode instruction,
                                                   java.util.Set<Class<?>> visited) {
        if (type == null || !visited.add(type)) { return false; }
        Integer access = null;
        if (instruction instanceof MethodInsnNode call) {
            for (var method : type.getDeclaredMethods()) {
                if (method.getName().equals(call.name) && Type.getMethodDescriptor(method).equals(call.desc)) { access = method.getModifiers(); break; }
            }
        } else {
            FieldInsnNode field = (FieldInsnNode) instruction;
            for (var member : type.getDeclaredFields()) {
                if (member.getName().equals(field.name) && Type.getDescriptor(member.getType()).equals(field.desc)) { access = member.getModifiers(); break; }
            }
        }
        if (access != null) {
            String owner = type.getName().replace('.', '/');
            return java.lang.reflect.Modifier.isProtected(access)
                    && !enclosing.substring(0, Math.max(0, enclosing.lastIndexOf('/'))).equals(owner.substring(0, Math.max(0, owner.lastIndexOf('/'))));
        }
        if (protectedPlatformMember(enclosing, type.getSuperclass(), instruction, visited)) { return true; }
        for (Class<?> parent : type.getInterfaces()) { if (protectedPlatformMember(enclosing, parent, instruction, visited)) { return true; } }
        return false;
    }

    private static final class Uninitialized extends BasicValue {
        final AbstractInsnNode allocation;
        Uninitialized(Type type, AbstractInsnNode allocation) { super(type); this.allocation = allocation; }
        @Override public boolean equals(Object other) { return other instanceof Uninitialized value && allocation == value.allocation; }
        @Override public int hashCode() { return System.identityHashCode(allocation); }
    }
    private static final class CaptureFrame extends Frame<BasicValue> {
        CaptureFrame(int locals, int stack) { super(locals, stack); }
        CaptureFrame(Frame<? extends BasicValue> source) { super(source); }
        @Override public void execute(AbstractInsnNode instruction, org.objectweb.asm.tree.analysis.Interpreter<BasicValue> interpreter)
                throws AnalyzerException {
            Uninitialized initialized = null;
            if (instruction instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESPECIAL && call.name.equals("<init>")) {
                int receiver = getStackSize() - Type.getArgumentTypes(call.desc).length - 1;
                if (receiver >= 0 && getStack(receiver) instanceof Uninitialized value) { initialized = value; }
            }
            super.execute(instruction, interpreter);
            if (initialized != null) {
                BasicValue value = new BasicValue(initialized.getType());
                for (int slot = 0; slot < getLocals(); slot++) { if (initialized.equals(getLocal(slot))) { setLocal(slot, value); } }
                for (int slot = 0; slot < getStackSize(); slot++) { if (initialized.equals(getStack(slot))) { setStack(slot, value); } }
            }
        }
    }
    private static final class CaptureAnalyzer extends Analyzer<BasicValue> {
        private AbstractInsnNode[] instructions;
        CaptureAnalyzer(CaptureInterpreter interpreter) { super(interpreter); }
        @Override protected void init(String owner, MethodNode method) {
            instructions = method.instructions.toArray();
        }
        @Override protected void newControlFlowEdge(int source, int destination) {
            if (!(instructions[destination] instanceof org.objectweb.asm.tree.FrameNode declared)) { return; }
            Frame<BasicValue> frame = getFrames()[destination];
            int slot = 0;
            for (Object type : declared.local) {
                BasicValue value = declared(type, frame.getLocal(slot));
                frame.setLocal(slot++, value);
                if (value.getSize() == 2 && slot < frame.getLocals()) { frame.setLocal(slot++, BasicValue.UNINITIALIZED_VALUE); }
            }
            while (slot < frame.getLocals()) { frame.setLocal(slot++, BasicValue.UNINITIALIZED_VALUE); }
            for (int index = 0; index < declared.stack.size(); index++) {
                frame.setStack(index, declared(declared.stack.get(index), frame.getStack(index)));
            }
        }
        private static BasicValue declared(Object type, BasicValue analyzed) {
            if (type instanceof String name) { return new BasicValue(Type.getObjectType(name)); }
            if (type instanceof org.objectweb.asm.tree.LabelNode) {
                return analyzed instanceof Uninitialized ? analyzed : BasicValue.UNINITIALIZED_VALUE;
            }
            if (type.equals(Opcodes.INTEGER)) { return BasicValue.INT_VALUE; }
            if (type.equals(Opcodes.FLOAT)) { return BasicValue.FLOAT_VALUE; }
            if (type.equals(Opcodes.LONG)) { return BasicValue.LONG_VALUE; }
            if (type.equals(Opcodes.DOUBLE)) { return BasicValue.DOUBLE_VALUE; }
            if (type.equals(Opcodes.NULL)) { return new BasicValue(BasicInterpreter.NULL_TYPE); }
            return BasicValue.UNINITIALIZED_VALUE;
        }
        @Override protected Frame<BasicValue> newFrame(int locals, int stack) { return new CaptureFrame(locals, stack); }
        @Override protected Frame<BasicValue> newFrame(Frame<? extends BasicValue> source) { return new CaptureFrame(source); }
    }
    private static final class CaptureInterpreter extends BasicInterpreter {
        CaptureInterpreter() { super(Opcodes.ASM9); }
        @Override public BasicValue newValue(Type type) {
            if (type != null && reference(type)) { return new BasicValue(type); }
            return super.newValue(type);
        }
        @Override public BasicValue newOperation(AbstractInsnNode instruction) throws AnalyzerException {
            if (instruction instanceof org.objectweb.asm.tree.TypeInsnNode allocation && instruction.getOpcode() == Opcodes.NEW) {
                return new Uninitialized(Type.getObjectType(allocation.desc), instruction);
            }
            return super.newOperation(instruction);
        }
        @Override public BasicValue merge(BasicValue left, BasicValue right) {
            if (left instanceof Uninitialized || right instanceof Uninitialized) {
                return left instanceof Uninitialized && left.equals(right) ? left : BasicValue.UNINITIALIZED_VALUE;
            }
            if (left.equals(right)) { return left; }
            if (left.isReference() && right.isReference()) {
                if (left.getType().equals(NULL_TYPE)) { return right; }
                if (right.getType().equals(NULL_TYPE)) { return left; }
                return new BasicValue(Type.getType(Object.class));
            }
            return BasicValue.UNINITIALIZED_VALUE;
        }
    }
}
