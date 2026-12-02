package dev.agility.loader;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Comparators separated by spaces are AND; || separates alternatives. */
final class VersionRange {
    private record Bound(String operator, Version version) {
        boolean matches(Version candidate) {
            int order = candidate.compareTo(version);
            return switch (operator) {
                case "=" -> order == 0;
                case ">" -> order > 0;
                case ">=" -> order >= 0;
                case "<" -> order < 0;
                case "<=" -> order <= 0;
                default -> throw new AssertionError(operator);
            };
        }
    }

    private final List<List<Bound>> alternatives;

    private VersionRange(List<List<Bound>> alternatives) { this.alternatives = alternatives; }

    static VersionRange parse(String expression) {
        List<List<Bound>> alternatives = new ArrayList<>();
        for (String clause : expression.split("\\|\\|", -1)) {
            if (clause.isBlank()) { throw new IllegalArgumentException("Empty version range: " + expression); }
            List<Bound> bounds = new ArrayList<>();
            for (String token : clause.trim().split("\\s+")) {
                if (token.equals("*")) { continue; }
                String operator = "=";
                for (String prefix : List.of(">=", "<=", ">", "<", "=", "^", "~")) {
                    if (token.startsWith(prefix)) { operator = prefix; token = token.substring(prefix.length()); break; }
                }
                Version version = Version.parse(token);
                if (operator.equals("^") || operator.equals("~")) {
                    if (!token.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:[-+].*)?")) {
                        throw new IllegalArgumentException("Caret/tilde ranges require major.minor.patch: " + token);
                    }
                    bounds.add(new Bound(">=", version));
                    Version upper;
                    if (operator.equals("~")) {
                        upper = new Version(version.major(), version.minor().add(BigInteger.ONE), BigInteger.ZERO, List.of());
                    } else if (version.major().signum() > 0) {
                        upper = new Version(version.major().add(BigInteger.ONE), BigInteger.ZERO, BigInteger.ZERO, List.of());
                    } else if (version.minor().signum() > 0) {
                        upper = new Version(BigInteger.ZERO, version.minor().add(BigInteger.ONE), BigInteger.ZERO, List.of());
                    } else {
                        upper = new Version(BigInteger.ZERO, BigInteger.ZERO, version.patch().add(BigInteger.ONE), List.of());
                    }
                    bounds.add(new Bound("<", upper));
                } else { bounds.add(new Bound(operator, version)); }
            }
            alternatives.add(List.copyOf(bounds));
        }
        return new VersionRange(List.copyOf(alternatives));
    }

    boolean matches(String version) { return matches(Version.parse(version)); }

    boolean matches(Version version) {
        for (List<Bound> clause : alternatives) {
            // A prerelease is opt-in for its release tuple, including in an otherwise broad range.
            if (!version.prerelease().isEmpty() && clause.stream().noneMatch(bound ->
                    !bound.version.prerelease().isEmpty() && bound.version.sameRelease(version))) { continue; }
            if (clause.stream().allMatch(bound -> bound.matches(version))) { return true; }
        }
        return false;
    }
}
