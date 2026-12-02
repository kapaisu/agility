package dev.agility.loader;

import java.util.List;

final class ProfileReport {
    private ProfileReport() {}

    static String render(long ticks, long frames, int sampleEvery, List<CallbackMetric> metrics) {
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
        return output.append("\n  ]\n}\n").toString();
    }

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
