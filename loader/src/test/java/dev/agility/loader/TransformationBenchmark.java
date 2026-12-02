package dev.agility.loader;

import dev.agility.api.transform.HookOrder;
import dev.agility.api.transform.HookPoint;
import dev.agility.api.transform.InjectionSite;
import dev.agility.api.transform.MethodTarget;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.jar.JarFile;

/** Repeated transformation cost for one real class, not gameplay or a cross-loader comparison. */
public final class TransformationBenchmark {
    private TransformationBenchmark() {}
    public static void main(String[] arguments) throws Exception {
        if (arguments.length < 1 || arguments.length > 2) { throw new IllegalArgumentException("client.jar [output.json]"); }
        byte[] original;
        try (JarFile jar = new JarFile(arguments[0]); var input = jar.getInputStream(jar.getJarEntry("gfj.class"))) {
            original = input.readAllBytes();
        }
        HookRegistry observer = new HookRegistry(), instruction = new HookRegistry();
        MethodTarget target = new MethodTarget("gfj", "d", "(Z)V");
        observer.register("frame-return", target, HookPoint.RETURN, () -> {});
        instruction.registerSite("frame-tail", target, InjectionSite.tail(), HookOrder.DEFAULT, () -> {});
        StringBuilder report = new StringBuilder("{\"schema\":1,\"workload\":\"transform original Minecraft 1.21.11 gfj once per sample\",\"originalBytes\":")
                .append(original.length).append(",\"warmup\":100,\"samples\":200,\"cases\":{");
        HookRegistry[] cases = {observer, instruction}; String[] names = {"method-return-observer", "instruction-tail-observer"};
        // Interleave cases to reduce simple run-order/JIT bias, without treating this as a JMH result.
        for (int index = 0; index < 100; index++) { for (HookRegistry hooks : cases) { hooks.transform(original); } }
        long[][] elapsed = new long[cases.length][200]; int[] sizes = new int[cases.length];
        for (int sample = 0; sample < 200; sample++) {
            for (int offset = 0; offset < cases.length; offset++) {
                int index = (offset + sample) % cases.length;
                long start = System.nanoTime(); byte[] transformed = cases[index].transform(original);
                elapsed[index][sample] = System.nanoTime() - start; sizes[index] = transformed.length;
            }
        }
        for (int index = 0; index < cases.length; index++) {
            Arrays.sort(elapsed[index]);
            if (index != 0) { report.append(','); }
            report.append(ProfileReport.quote(names[index])).append(":{\"medianMicros\":")
                    .append((elapsed[index][99]/2.0 + elapsed[index][100]/2.0)/1000.0)
                    .append(",\"p95Micros\":").append(elapsed[index][189]/1000.0)
                    .append(",\"outputBytes\":").append(sizes[index]).append('}');
        }
        report.append("},\"limitations\":\"single JVM/class; no Fabric baseline, class loading, live frame time or power measurement\"}\n");
        if (arguments.length == 2) { Files.writeString(Path.of(arguments[1]), report); }
        System.out.print(report);
    }
}
