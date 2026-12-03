package dev.agility.loader;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Label;
import java.util.List;
import java.util.Properties;
import java.io.IOException;
import dev.agility.api.transform.MethodTarget;

/** Explicit, version-pinned adapter. Never guess names on an unsupported game version. */
final class MinecraftAdapter {
    static final String VERSION = AdapterRegistry.DEFAULT_VERSION;
    static final String HOOKS = "dev/agility/loader/ClientHooks";
    final String clientClass;
    private final String version;
    private final String namespace;
    private final Properties mappings;
    private final String tickMethod;
    private final String frameMethod;
    private final List<String> targets;
    private final EventAdapter events;

    MinecraftAdapter(String namespace) {
        this(VERSION, namespace, defaults());
    }

    MinecraftAdapter(String version, String namespace, Properties mappings) {
        this.version = version;
        this.namespace = namespace;
        this.mappings = mappings;
        clientClass = symbol("client");
        tickMethod = symbol("tick");
        frameMethod = symbol("frame");
        events = new EventAdapter(mappings, namespace);
        var classes = new java.util.ArrayList<>(List.of(clientClass, symbol("keyboard"), symbol("hud"), symbol("title")));
        classes.addAll(events.targets());
        targets = List.copyOf(classes);
    }

    private static Properties defaults() {
        try { return AdapterRegistry.properties("/dev/agility/adapters/" + VERSION + ".properties"); }
        catch (IOException exception) { throw new IllegalStateException(exception); }
    }

    String version() { return version; }

    private String symbol(String key) {
        String value = mappings.getProperty(namespace + "." + key);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing adapter symbol " + namespace + "." + key); }
        return value;
    }

    MethodTarget method(String alias) {
        return switch (alias) {
            case "client.tick" -> new MethodTarget(clientClass.replace('/', '.'), tickMethod, "()V");
            case "client.frame" -> new MethodTarget(clientClass.replace('/', '.'), frameMethod, "(Z)V");
            default -> throw new IllegalArgumentException("Unknown method alias: " + alias);
        };
    }

    byte[] transform(byte[] original) {
        ClassReader reader = new ClassReader(original);
        if (events.targets().contains(reader.getClassName())) { return events.transform(original); }
        if (!reader.getClassName().equals(clientClass)) { return transformUi(reader); }
        ClassWriter writer = new ClassWriter(reader, 0);
        int[] found = new int[2];
        int[] returns = new int[2];
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                       String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                int index;
                String hook;
                if (name.equals(tickMethod) && descriptor.equals("()V")) {
                    index = 0;
                    hook = "afterTick";
                } else if (name.equals(frameMethod) && descriptor.equals("(Z)V")) {
                    index = 1;
                    hook = "afterFrame";
                } else { return delegate; }
                if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC)) != 0) {
                    throw new IllegalArgumentException("Unsupported Minecraft hook method " + name);
                }
                found[index]++;
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override public void visitInsn(int opcode) {
                        if (opcode == Opcodes.RETURN) {
                            returns[index]++;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, hook, "()V", false);
                        }
                        super.visitInsn(opcode);
                    }
                };
            }
        }, 0);
        if (found[0] != 1 || found[1] != 1 || returns[0] == 0 || returns[1] == 0) {
            throw new IllegalArgumentException("Minecraft " + version
                    + " hook mismatch; expected tick() and runTick(boolean). Use a clean supported client.");
        }
        return writer.toByteArray();
    }

    List<String> targets() {
        return targets;
    }


    private byte[] transformUi(ClassReader reader) {
        String owner = reader.getClassName();
        if (!targets().contains(owner)) { throw new IllegalArgumentException("Unsupported Minecraft hook class: " + owner); }
        String graphics = symbol("graphics");
        String font = symbol("font");
        String keyEvent = mappings.getProperty(namespace + ".keyEvent", "");
        String delta = symbol("delta");
        String bridge = "dev/agility/bridge/GameHooks";
        ClassWriter writer = new ClassWriter(reader, 0);
        int[] found = new int[1];
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, desc, signature, exceptions);
                if (owner.equals(symbol("keyboard"))
                        && name.equals(symbol("keyPress")) && desc.equals(symbol("keyPressDescriptor"))) {
                    found[0]++;
                    return new MethodVisitor(Opcodes.ASM9, delegate) {
                        @Override public void visitCode() {
                            super.visitCode();
                            if (symbol("keyPressFormat").equals("raw")) {
                                super.visitVarInsn(Opcodes.LLOAD, 1);
                                for (int slot = 3; slot <= 6; slot++) { super.visitVarInsn(Opcodes.ILOAD, slot); }
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "key", "(JIIII)Z", false);
                            } else {
                                super.visitVarInsn(Opcodes.ALOAD, 4);
                                super.visitVarInsn(Opcodes.ILOAD, 3);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "key", "(L" + keyEvent + ";I)Z", false);
                            }
                            Label proceed = new Label();
                            super.visitJumpInsn(Opcodes.IFEQ, proceed);
                            super.visitInsn(Opcodes.RETURN);
                            super.visitLabel(proceed);
                            super.visitFrame(Opcodes.F_SAME, 0, null, 0, null);
                        }
                        @Override public void visitMaxs(int stack, int locals) { super.visitMaxs(Math.max(2, stack), locals); }
                    };
                }
                if (owner.equals(symbol("hud"))
                        && name.equals(symbol("hudRender")) && desc.equals(symbol("hudRenderDescriptor"))) {
                    found[0]++;
                    return new MethodVisitor(Opcodes.ASM9, delegate) {
                        @Override public void visitCode() {
                            super.visitCode();
                            super.visitVarInsn(Opcodes.ALOAD, 1);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "beginHud", "(L" + graphics + ";)V", false);
                        }
                        @Override public void visitInsn(int opcode) {
                            if (opcode == Opcodes.RETURN) {
                                // Mojang can mark argument locals dead at return; use the entry-captured context.
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "hud", "()V", false);
                            }
                            super.visitInsn(opcode);
                        }
                        @Override public void visitMaxs(int stack, int locals) { super.visitMaxs(Math.max(1, stack), locals); }
                    };
                }
                if (owner.equals(symbol("title"))
                        && name.equals(symbol("titleRender")) && desc.equals(symbol("titleRenderDescriptor"))) {
                    return new MethodVisitor(Opcodes.ASM9, delegate) {
                        @Override public void visitMethodInsn(int opcode, String calledOwner, String method, String descriptor, boolean isInterface) {
                            String drawDesc = symbol("drawStringDescriptor");
                            if (opcode == Opcodes.INVOKEVIRTUAL && calledOwner.equals(graphics)
                                    && method.equals(symbol("drawString")) && descriptor.equals(drawDesc)) {
                                found[0]++;
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, bridge, "version", "(L" + graphics + ";" + drawDesc.substring(1), false);
                            } else { super.visitMethodInsn(opcode, calledOwner, method, descriptor, isInterface); }
                        }
                    };
                }
                return delegate;
            }
        }, 0);
        if (found[0] != 1) { throw new IllegalArgumentException("Minecraft " + version + " UI hook mismatch in " + owner + ": " + found[0]); }
        return writer.toByteArray();
    }
}
