package dev.agility.loader;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VersionRangeTest {
    @Test void semanticPrecedenceAndBuildMetadata() {
        String[] ordered = {"1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-alpha.beta", "1.0.0-beta",
                "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0"};
        for (int i = 1; i < ordered.length; i++) {
            assertTrue(Version.parse(ordered[i - 1]).compareTo(Version.parse(ordered[i])) < 0);
        }
        assertEquals(0, Version.parse("1.2.3+build.14").compareTo(Version.parse("1.2.3+other")));
        assertEquals(0, Version.parse("1.2").compareTo(Version.parse("1.2.0")));
        assertTrue(Version.parse("999999999999999999999.0.0").compareTo(Version.parse("9.0.0")) > 0);
    }

    @Test void comparisonsAlternativesAndCompatibilityRanges() {
        VersionRange range = VersionRange.parse(">=1.2.0 <2.0.0 || =3.1.0");
        assertTrue(range.matches("1.10.0"));
        assertTrue(range.matches("3.1.0+metadata"));
        assertFalse(range.matches("2.0.0"));
        assertFalse(range.matches("3.0.0"));
        assertTrue(VersionRange.parse("^0.2.3").matches("0.2.9"));
        assertFalse(VersionRange.parse("^0.2.3").matches("0.3.0"));
        assertFalse(VersionRange.parse("^0.0.3").matches("0.0.4"));
        assertTrue(VersionRange.parse("~1.2.3").matches("1.2.9"));
        assertFalse(VersionRange.parse("~1.2.3").matches("1.3.0"));
    }

    @Test void prereleasesRequireAnExplicitReleaseTuple() {
        assertFalse(VersionRange.parse("*").matches("1.0.0-rc.1"));
        assertFalse(VersionRange.parse(">=1.0.0 <3.0.0").matches("2.0.0-beta"));
        assertTrue(VersionRange.parse(">=2.0.0-beta <3.0.0").matches("2.0.0-rc.1"));
        assertFalse(VersionRange.parse(">=2.0.0-beta <3.0.0").matches("2.1.0-beta"));
    }

    @Test void malformedVersionsAndRangesAreRejected() {
        for (String value : new String[]{"01.2.3", "1.2.3-01", "1.2.3.4", "release", "1..0", "1.0+"}) {
            assertThrows(IllegalArgumentException.class, () -> Version.parse(value), value);
        }
        for (String value : new String[]{"", ">=", "1.0 ||", "1.0.*", "1.0,2.0", "=>1.0", "^1.2", "~1"}) {
            assertThrows(IllegalArgumentException.class, () -> VersionRange.parse(value), value);
        }
    }
}
