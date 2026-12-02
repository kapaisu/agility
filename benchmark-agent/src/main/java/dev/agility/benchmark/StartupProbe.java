package dev.agility.benchmark;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.security.ProtectionDomain;
import java.util.concurrent.atomic.AtomicBoolean;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Independent observer agent usable with either loader. Never installs Agility or loads mods. */
public final class StartupProbe {
    private static final AtomicBoolean READY = new AtomicBoolean();
    private static final int SAMPLES = bounded("agility.benchmark.frames", 0);
    private static final int WARMUP = bounded("agility.benchmark.frameWarmup", 120);
    private static final long[] INTERVALS = new long[SAMPLES];
    private static int observed;
    private static int collected;
    private static long previousFrame;
    private static boolean finished;
    private StartupProbe() {}
    private static int bounded(String property, int fallback) {
        int value = Integer.parseInt(System.getProperty(property, Integer.toString(fallback)));
        if (value < 0 || value > 100_000) { throw new IllegalArgumentException(property + " must be 0..100000"); }
        return value;
    }
    public static void premain(String arguments, Instrumentation instrumentation) {
        String target = System.getProperty("agility.benchmark.class");
        String method = System.getProperty("agility.benchmark.method");
        String descriptor = System.getProperty("agility.benchmark.descriptor");
        if (target == null || method == null || descriptor == null) {
            throw new IllegalArgumentException("Benchmark probe requires exact class, method and descriptor properties");
        }
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override public byte[] transform(ClassLoader loader, String name, Class<?> redefined, ProtectionDomain domain, byte[] bytes) {
                if (!target.replace('.', '/').equals(name)) { return null; }
                ClassReader reader = new ClassReader(bytes); ClassWriter writer = new ClassWriter(reader, 0);
                int[] found = {0};
                reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                    @Override public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                        MethodVisitor delegate = super.visitMethod(access, name, desc, signature, exceptions);
                        if (!method.equals(name) || !descriptor.equals(desc)) { return delegate; }
                        return new MethodVisitor(Opcodes.ASM9, delegate) {
                            @Override public void visitInsn(int opcode) {
                                if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
                                    found[0]++;
                                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "dev/agility/benchmark/StartupProbe", "ready", "()V", false);
                                }
                                super.visitInsn(opcode);
                            }
                        };
                    }
                }, 0);
                if (found[0] == 0) {
                    System.err.println("[AGILITY_BENCH_ERROR] Probe method did not match " + target + "." + method + descriptor);
                    return new byte[0];
                }
                return writer.toByteArray();
            }
        });
    }
    public static void ready() {
        if (!READY.compareAndSet(false, true)) {
            if (SAMPLES > 0) { frame(); }
            return;
        }
        var memory = ManagementFactory.getMemoryMXBean();
        System.out.println("[AGILITY_BENCH_READY] {\"uptimeMillis\":" + ManagementFactory.getRuntimeMXBean().getUptime()
                + ",\"heapUsed\":" + memory.getHeapMemoryUsage().getUsed()
                + ",\"heapCommitted\":" + memory.getHeapMemoryUsage().getCommitted()
                + ",\"nonHeapUsed\":" + memory.getNonHeapMemoryUsage().getUsed()
                + ",\"loadedClasses\":" + ManagementFactory.getClassLoadingMXBean().getLoadedClassCount() + "}");
        System.out.flush();
        previousFrame = System.nanoTime();
    }
    private static synchronized void frame() {
        if (finished || previousFrame == 0) { return; }
        long now = System.nanoTime(); long interval = now - previousFrame; previousFrame = now;
        if (observed++ < WARMUP) { return; }
        INTERVALS[collected++] = interval;
        if (collected != SAMPLES) { return; }
        finished = true;
        long[] ordered = INTERVALS.clone(); java.util.Arrays.sort(ordered);
        double total = 0;
        for (long value : ordered) { total += value; }
        System.out.println("[AGILITY_BENCH_FRAMES] {\"sampleCount\":" + collected + ",\"warmupFrames\":" + WARMUP
                + ",\"meanMillis\":" + total / collected / 1_000_000.0
                + ",\"medianMillis\":" + ((ordered[(collected-1)/2] / 2.0 + ordered[collected/2] / 2.0) / 1_000_000.0)
                + ",\"p95Millis\":" + ordered[(int) Math.ceil(collected * 0.95)-1] / 1_000_000.0
                + ",\"p99Millis\":" + ordered[(int) Math.ceil(collected * 0.99)-1] / 1_000_000.0
                + ",\"maxMillis\":" + ordered[collected-1] / 1_000_000.0 + "}");
        System.out.flush();
    }
}
