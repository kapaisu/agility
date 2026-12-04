package dev.agility.loader;

import java.util.List;
import java.util.Properties;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

final class EventAdapter {
    private final Properties symbols;
    private final String namespace;
    private final boolean server;
    EventAdapter(Properties symbols, String namespace, boolean server) { this.symbols = symbols; this.namespace = namespace; this.server = server; }
    private String symbol(String key) {
        String result = symbols.getProperty(namespace + "." + key);
        if (result == null) { throw new IllegalArgumentException("Missing event symbol " + key); }
        return result;
    }
    List<String> targets() {
        return server ? List.of(symbol("connection")) : List.of(symbol("connection"), symbol("levelRenderer"), symbol("entityDispatcher"));
    }
    byte[] transform(byte[] original) {
        ClassReader reader = new ClassReader(original);
        String owner = reader.getClassName();
        boolean connection = owner.equals(symbol("connection"));
        boolean world = !connection && owner.equals(symbol("levelRenderer"));
        String[] hooks = connection ? new String[]{"packetSend", "packetReceive"}
                : world ? new String[]{"worldRender"} : new String[]{"entitySubmit"};
        int[] found = new int[hooks.length];
        int cameraSlot = Integer.parseInt(symbols.getProperty(namespace + ".worldRenderCameraSlot", "4"));
        int[] entitySlots = connection || world ? null
                : java.util.Arrays.stream(symbol("entitySubmitSlots").split(",")).mapToInt(Integer::parseInt).toArray();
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
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, server ? ServerAdapter.HOOKS : "dev/agility/bridge/GameHooks", "packet", "(Ljava/lang/Object;Ljava/lang/Object;Z)Z", false);
                            Label proceed = new Label(); super.visitJumpInsn(Opcodes.IFEQ, proceed);
                            super.visitInsn(Opcodes.RETURN); super.visitLabel(proceed);
                            super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                        } else if (world) {
                            super.visitVarInsn(Opcodes.ALOAD, 0); super.visitVarInsn(Opcodes.ALOAD, cameraSlot);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, MinecraftAdapter.HOOKS, "worldRender", "(Ljava/lang/Object;Ljava/lang/Object;)V", false);
                        } else {
                            for (int argument = 0; argument < entitySlots.length; argument++) {
                                boolean number = argument >= 2 && argument <= 4;
                                if (entitySlots[argument] == 0) { super.visitInsn(Opcodes.ACONST_NULL); }
                                else { super.visitVarInsn(number ? Opcodes.DLOAD : Opcodes.ALOAD, entitySlots[argument]); }
                            }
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
}
