package dev.agility.loader;

import java.util.List;

final class ProfileReport {
    private ProfileReport() {}

    static String render(long ticks, long frames, int sampleEvery, List<CallbackMetric> metrics) {
        return render(ticks, frames, sampleEvery, metrics, null, List.of());
    }

    static String render(long ticks, long frames, int sampleEvery, List<CallbackMetric> metrics,
                         ClientTasks.Stats tasks, List<HookRegistry.HookProfile> hooks) {
        StringBuilder output = new StringBuilder(512);
        output.append("{\n  \"schema\": 1,\n  \"minecraft\": ").append(quote(GameEnvironment.version())).append(",\n")
                .append("  \"ticks\": ").append(ticks).append(",\n  \"frames\": ").append(frames)
                .append(",\n  \"profileEvery\": ").append(sampleEvery)
                .append(",\n  \"timing\": \"sampled callback wall time; excludes vanilla, GPU and unregistered mod work\",")
                .append("\n  \"callbacks\": [");
        for (int i = 0; i < metrics.size(); i++) {
            CallbackMetric metric = metrics.get(i);
            if (i != 0) { output.append(','); }
            output.append("\n    {\"mod\": ").append(quote(metric.mod))
                    .append(", \"name\": ").append(quote(metric.name))
                    .append(", \"kind\": ").append(quote(metric.kind))
                    .append(", \"intervalTicks\": ").append(metric.kind.equals("tick") ? metric.interval : "null")
                    .append(", \"calls\": ").append(metric.calls)
                    .append(", \"samples\": ").append(metric.samples)
                    .append(", \"sampledNanos\": ").append(metric.sampledNanos)
                    .append(", \"meanSampledNanos\": ")
                    .append(metric.samples == 0 ? "null" : Long.toString(metric.sampledNanos / metric.samples))
                    .append(", \"maxSampledNanos\": ").append(metric.maxSampledNanos)
                    .append(", \"failures\": ").append(metric.failures)
                    .append(", \"active\": ").append(metric.active).append('}');
        }
        output.append("\n  ]");
        if (tasks != null) {
            output.append(",\n  \"taskQueue\": {\"budgetNanos\": ").append(tasks.budgetNanos())
                    .append(", \"depth\": ").append(tasks.depth())
                    .append(", \"maxDepth\": ").append(tasks.maxDepth())
                    .append(", \"submitted\": ").append(tasks.submitted())
                    .append(", \"executed\": ").append(tasks.executed())
                    .append(", \"deferred\": ").append(tasks.deferred())
                    .append(", \"rejected\": ").append(tasks.rejected())
                    .append(", \"drains\": ").append(tasks.drains())
                    .append(", \"budgetOverruns\": ").append(tasks.overruns())
                    .append(", \"executionNanos\": ").append(tasks.executionNanos())
                    .append(", \"maxDrainNanos\": ").append(tasks.maxDrainNanos()).append('}');
        }
        output.append(",\n  \"hooks\": [");
        for (int i = 0; i < hooks.size(); i++) {
            HookRegistry.HookProfile hook = hooks.get(i);
            HookMetric.Snapshot metric = hook.metric();
            if (i != 0) { output.append(','); }
            output.append("\n    {\"mod\": ").append(quote(hook.mod()))
                    .append(", \"name\": ").append(quote(hook.name()))
                    .append(", \"kind\": ").append(quote(hook.kind()))
                    .append(", \"target\": ").append(quote(hook.target()))
                    .append(", \"point\": ").append(quote(hook.point()))
                    .append(", \"calls\": ").append(metric.calls())
                    .append(", \"samples\": ").append(metric.samples())
                    .append(", \"meanSampledNanos\": ").append(nullable(metric.meanNanos()))
                    .append(", \"maxSampledNanos\": ").append(metric.maxNanos())
                    .append(", \"p95SampledNanos\": ").append(nullable(metric.p95Nanos()))
                    .append(", \"p99SampledNanos\": ").append(nullable(metric.p99Nanos()))
                    .append(", \"estimatedTotalNanos\": ").append(nullable(metric.estimatedTotalNanos()))
                    .append(", \"failures\": ").append(metric.failures())
                    .append(", \"active\": ").append(hook.active()).append('}');
        }
        return output.append("\n  ]\n}\n").toString();
    }

    private static String nullable(long value) { return value < 0 ? "null" : Long.toString(value); }

    static String quote(String value) {
        StringBuilder output = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> output.append("\\\"");
                case '\\' -> output.append("\\\\");
                case '\n' -> output.append("\\n");
                case '\r' -> output.append("\\r");
                case '\t' -> output.append("\\t");
                default -> {
                    if (c < 32) { output.append(String.format("\\u%04x", (int) c)); }
                    else { output.append(c); }
                }
            }
        }
        return output.append('"').toString();
    }
}
