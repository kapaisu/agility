package dev.agility.loader;

import java.util.List;
import java.util.Properties;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/** Entry-only events avoid touching argument locals that the game's return frames mark dead. */
final class EventAdapter {
    private final Properties symbols;
    private final String namespace;
    EventAdapter(Properties symbols, String namespace) { this.symbols = symbols; this.namespace = namespace; }
    private String symbol(String key) {
        String result = symbols.getProperty(namespace + "." + key);
        if (result == null) { throw new IllegalArgumentException("Missing event symbol " + key); }
        return result;
    }
    List<String> targets() { return List.of(symbol("connection"), symbol("levelRenderer"), symbol("entityDispatcher")); }
    byte[] transform(byte[] original) {
        ClassReader reader = new ClassReader(original);
        String owner = reader.getClassName();
        boolean connection = owner.equals(symbol("connection"));
        boolean world = owner.equals(symbol("levelRenderer"));
        String[] hooks = connection ? new String[]{"packetSend", "packetReceive"}
                : world ? new String[]{"worldRender"} : new String[]{"entitySubmit"};
        int[] found = new int[hooks.length];
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                int index = -1;
                for (int i = 0; i < hooks.length; i++) {
                    if (name.equals(symbol(hooks[i])) && descriptor.equals(symbol(hooks[i] + "Descriptor"))) { index = i; break; }
                }
                if (index < 0) { return delegate; }
                if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC)) != 0) {
                    throw new IllegalArgumentException("Unsupported event method " + owner + "." + name);
                }
                int selected = index; found[index]++;
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override public void visitCode() {
                        super.visitCode();
                        if (connection) {
                            super.visitVarInsn(Opcodes.ALOAD, 0);
                            super.visitVarInsn(Opcodes.ALOAD, selected == 0 ? 1 : 2);
                            super.visitInsn(selected == 0 ? Opcodes.ICONST_1 : Opcodes.ICONST_0);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agility/bridge/GameHooks", "packet", "(Ljava/lang/Object;Ljava/lang/Object;Z)Z", false);
                            Label proceed = new Label(); super.visitJumpInsn(Opcodes.IFEQ, proceed);
                            super.visitInsn(Opcodes.RETURN); super.visitLabel(proceed);
                            super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                        } else if (world) {
                            super.visitVarInsn(Opcodes.ALOAD, 0); super.visitVarInsn(Opcodes.ALOAD, Integer.parseInt(symbols.getProperty(namespace + ".worldCameraSlot", "4")));
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, MinecraftAdapter.HOOKS, "worldRender", "(Ljava/lang/Object;Ljava/lang/Object;)V", false);
                        } else if ("legacy".equals(symbols.getProperty(namespace + ".entityRenderFormat", "state"))) {
                            int[] legacy = legacyEntitySlots(descriptor);
                            super.visitVarInsn(Opcodes.ALOAD, 1); super.visitInsn(Opcodes.ACONST_NULL);
                            super.visitVarInsn(Opcodes.DLOAD, legacy[0]); super.visitVarInsn(Opcodes.DLOAD, legacy[1]); super.visitVarInsn(Opcodes.DLOAD, legacy[2]);
                            super.visitVarInsn(Opcodes.ALOAD, legacy[3]); super.visitVarInsn(Opcodes.ALOAD, legacy[4]);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, MinecraftAdapter.HOOKS, "entityRender", "(Ljava/lang/Object;Ljava/lang/Object;DDDLjava/lang/Object;Ljava/lang/Object;)V", false);
                        } else {
                            super.visitVarInsn(Opcodes.ALOAD, 1); super.visitVarInsn(Opcodes.ALOAD, 2);
                            super.visitVarInsn(Opcodes.DLOAD, 3); super.visitVarInsn(Opcodes.DLOAD, 5); super.visitVarInsn(Opcodes.DLOAD, 7);
                            super.visitVarInsn(Opcodes.ALOAD, 9); super.visitVarInsn(Opcodes.ALOAD, 10);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, MinecraftAdapter.HOOKS, "entityRender", "(Ljava/lang/Object;Ljava/lang/Object;DDDLjava/lang/Object;Ljava/lang/Object;)V", false);
                        }
                    }
                    @Override public void visitMaxs(int stack, int locals) { super.visitMaxs(Math.max(connection ? 3 : world ? 2 : 10, stack), locals); }
                };
            }
        }, 0);
        for (int i = 0; i < found.length; i++) {
            if (found[i] != 1) { throw new IllegalArgumentException("Event hook mismatch in " + owner + ": " + hooks[i]); }
        }
        return writer.toByteArray();
    }

    private static int[] legacyEntitySlots(String descriptor) {
        int[] doubles = new int[3];
        int doubleCount = 0;
        int pose = -1;
        int buffer = -1;
        int slot = 1;
        for (Type argument : Type.getArgumentTypes(descriptor)) {
            if (argument.getSort() == Type.DOUBLE && doubleCount < 3) {
                doubles[doubleCount++] = slot;
            } else if (doubleCount == 3 && argument.getSort() == Type.OBJECT) {
                if (pose < 0) { pose = slot; }
                else if (buffer < 0) { buffer = slot; break; }
            }
            slot += argument.getSize();
        }
        if (doubleCount != 3 || pose < 0 || buffer < 0) {
            throw new IllegalArgumentException("Unsupported legacy entity render descriptor " + descriptor);
        }
        return new int[]{doubles[0], doubles[1], doubles[2], pose, buffer};
    }
}
