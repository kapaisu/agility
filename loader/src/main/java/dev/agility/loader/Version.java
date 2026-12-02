package dev.agility.loader;

import java.math.BigInteger;
import java.util.List;
import java.util.regex.Pattern;

/** SemVer precedence, accepting legacy one/two-component releases as shorthand. */
record Version(BigInteger major, BigInteger minor, BigInteger patch, List<String> prerelease)
        implements Comparable<Version> {
    private static final Pattern FORMAT = Pattern.compile(
            "(0|[1-9][0-9]*)(?:\\.(0|[1-9][0-9]*))?(?:\\.(0|[1-9][0-9]*))?"
            + "(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?(?:\\+([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?");

    static Version parse(String value) {
        var match = FORMAT.matcher(value);
        if (!match.matches()) { throw new IllegalArgumentException("Invalid version: " + value); }
        List<String> pre = match.group(4) == null ? List.of() : List.of(match.group(4).split("\\."));
        for (String identifier : pre) {
            if (identifier.matches("[0-9]+") && identifier.length() > 1 && identifier.startsWith("0")) {
                throw new IllegalArgumentException("Leading zero in prerelease version: " + value);
            }
        }
        return new Version(new BigInteger(match.group(1)), number(match.group(2)), number(match.group(3)), pre);
    }

    private static BigInteger number(String value) { return value == null ? BigInteger.ZERO : new BigInteger(value); }

    boolean sameRelease(Version other) {
        return major.equals(other.major) && minor.equals(other.minor) && patch.equals(other.patch);
    }

    @Override public int compareTo(Version other) {
        int result = major.compareTo(other.major);
        if (result == 0) { result = minor.compareTo(other.minor); }
        if (result == 0) { result = patch.compareTo(other.patch); }
        if (result != 0) { return result; }
        if (prerelease.isEmpty() || other.prerelease.isEmpty()) {
            return prerelease.isEmpty() ? (other.prerelease.isEmpty() ? 0 : 1) : -1;
        }
        for (int i = 0; i < Math.min(prerelease.size(), other.prerelease.size()); i++) {
            String left = prerelease.get(i), right = other.prerelease.get(i);
            boolean ln = left.matches("[0-9]+"), rn = right.matches("[0-9]+");
            result = ln && rn ? new BigInteger(left).compareTo(new BigInteger(right))
                    : ln != rn ? (ln ? -1 : 1) : left.compareTo(right);
            if (result != 0) { return result; }
        }
        return Integer.compare(prerelease.size(), other.prerelease.size());
    }
}
