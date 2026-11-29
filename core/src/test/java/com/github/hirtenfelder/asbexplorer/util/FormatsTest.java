package com.github.hirtenfelder.asbexplorer.util;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FormatsTest {

    @Test
    void parsesDurationsInAllSupportedFormats() {
        assertNull(Formats.parseDuration(""));
        assertNull(Formats.parseDuration(null));
        assertEquals(Duration.ofSeconds(90), Formats.parseDuration("90"));
        assertEquals(Duration.ofMinutes(5), Formats.parseDuration("00:05:00"));
        assertEquals(Duration.ofDays(14), Formats.parseDuration("14.00:00:00"));
        assertEquals(Duration.ofDays(1).plusHours(2).plusMinutes(3).plusSeconds(4), Formats.parseDuration("1.02:03:04"));
        assertEquals(Duration.ofMillis(1500), Formats.parseDuration("00:00:01.5"));
        assertEquals(Duration.ofMinutes(5), Formats.parseDuration("PT5M"));
        assertEquals(Duration.ofMinutes(5), Formats.parseDuration("pt5m"));
    }

    @Test
    void rejectsInvalidDurations() {
        assertThrows(IllegalArgumentException.class, () -> Formats.parseDuration("abc"));
        assertThrows(IllegalArgumentException.class, () -> Formats.parseDuration("00:61:00"));
        assertThrows(IllegalArgumentException.class, () -> Formats.parseDuration("1.25:00:00"));
    }

    @Test
    void formatsDurations() {
        assertEquals("00:01:00", Formats.duration(Duration.ofMinutes(1)));
        assertEquals("14.00:00:00", Formats.duration(Duration.ofDays(14)));
        assertEquals("unlimited", Formats.duration(Duration.ofDays(10675199)));
        assertEquals("", Formats.duration(null));
    }

    @Test
    void formatsBytes() {
        assertEquals("512 B", Formats.bytes(512));
        assertEquals("1.0 KB", Formats.bytes(1024));
        assertEquals("1.5 MB", Formats.bytes(1024 * 1536));
    }

    @Test
    void parsesProperties() {
        Map<String, Object> props = Formats.parseProperties("""
                # Kommentar
                tenant = acme
                url=https://x?a=b

                """);
        assertEquals(Map.of("tenant", "acme", "url", "https://x?a=b"), props);
        assertThrows(IllegalArgumentException.class, () -> Formats.parseProperties("nur-text"));
    }

    @Test
    void propertiesRoundTrip() {
        Map<String, Object> props = Map.of("a", "1");
        assertEquals(props, Formats.parseProperties(Formats.formatProperties(props)));
    }
}
