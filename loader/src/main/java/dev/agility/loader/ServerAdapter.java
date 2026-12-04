package dev.agility.loader;

import dev.agility.api.Environment;
import dev.agility.api.transform.MethodTarget;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

final class ServerAdapter implements GameAdapter {
    static final String HOOKS = "dev/agility/loader/ServerHooks";
    private final String version;
    private final String namespace;
    private final Properties mappings;
    private final String serverClass;
    private final String playerList;
    private final String commands;
    private final EventAdapter events;
    private final List<String> targets;

    ServerAdapter(String version, String namespace, Properties mappings) {
        this.version = version;
        this.namespace = namespace;
        this.mappings = mappings;
        serverClass = symbol("server");
        playerList = symbol("playerList");
        commands = symbol("commands");
        events = new EventAdapter(mappings, namespace, true);
        List<String> classes = new ArrayList<>(List.of(serverClass, playerList, commands));
        classes.addAll(events.targets());
        targets = List.copyOf(classes);
    }

    private String symbol(String key) {
        String value = mappings.getProperty(namespace + "." + key);
        if (value == null || value.isBlank()) { throw new IllegalArgumentException("Missing adapter symbol " + namespace + "." + key); }
        return value;
    }

    @Override public String version() { return version; }
    @Override public Environment environment() { return Environment.SERVER; }
    @Override public List<String> targets() { return targets; }
    @Override public String entryClass() { return serverClass; }
    @Override public boolean hasAlias(String alias) { return alias.equals("server.tick"); }

    @Override public MethodTarget method(String alias) {
        if (!hasAlias(alias)) { throw new IllegalArgumentException("Unknown method alias: " + alias); }
        return new MethodTarget(serverClass.replace('/', '.'), symbol("serverTick"), symbol("serverTickDescriptor"));
    }

    @Override public byte[] transform(byte[] original) {
        ClassReader reader = new ClassReader(original);
        String owner = reader.getClassName();
        if (events.targets().contains(owner)) { return events.transform(original); }
        List<Site> sites;
        if (owner.equals(serverClass)) {
            sites = List.of(new Site("serverTick", "beforeTick", 0, "afterTick", false), new Site("serverStop", "stopping", NONE, null, false));
        } else if (owner.equals(playerList)) {
            sites = List.of(new Site("placeNewPlayer", "joining", 2, "joined", false), new Site("removePlayer", "leaving", 1, null, false));
        } else if (owner.equals(commands)) {
            sites = List.of(new Site("commandsInit", null, NONE, "commandsCreated", true));
        } else { throw new IllegalArgumentException("Unsupported Minecraft server hook class: " + owner); }
        int[] found = new int[sites.size()];
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, descriptor, signature, exceptions);
                for (int index = 0; index < sites.size(); index++) {
                    Site site = sites.get(index);
                    if (!site.matches(name, descriptor, ServerAdapter.this)) { continue; }
                    if ((access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC)) != 0) {
                        throw new IllegalArgumentException("Unsupported Minecraft server hook method " + owner + "." + name);
                    }
                    found[index]++;
                    return site.visitor(delegate);
                }
                return delegate;
            }
        }, 0);
        for (int index = 0; index < found.length; index++) {
            if (found[index] != 1) {
                throw new IllegalArgumentException("Minecraft " + version + " server hook mismatch in " + owner + ": "
                        + sites.get(index).method() + ". Use a clean supported server.");
            }
        }
        return writer.toByteArray();
    }

    private static final int NONE = -1;

    private record Site(String method, String head, int headSlot, String exit, boolean exitReceiver) {
        boolean matches(String name, String descriptor, ServerAdapter adapter) {
            String expected = method.equals("commandsInit") ? "<init>" : adapter.symbol(method);
            return name.equals(expected) && descriptor.equals(adapter.symbol(method + "Descriptor"));
        }

        MethodVisitor visitor(MethodVisitor delegate) {
            return new MethodVisitor(Opcodes.ASM9, delegate) {
                @Override public void visitCode() {
                    super.visitCode();
                    if (head != null) { call(head, headSlot); }
                }

                @Override public void visitInsn(int opcode) {
                    if (exit != null && opcode == Opcodes.RETURN) { call(exit, exitReceiver ? 0 : NONE); }
                    super.visitInsn(opcode);
                }

                private void call(String hook, int slot) {
                    if (slot == NONE) {
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, hook, "()V", false);
                    } else {
                        super.visitVarInsn(Opcodes.ALOAD, slot);
                        super.visitMethodInsn(Opcodes.INVOKESTATIC, HOOKS, hook, "(Ljava/lang/Object;)V", false);
                    }
                }

                @Override public void visitMaxs(int stack, int locals) { super.visitMaxs(Math.max(1, stack), locals); }
            };
        }
    }
}
