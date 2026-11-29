package com.github.hirtenfelder.asbexplorer.util;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Formatierungs- und Parse-Hilfen. */
public final class Formats {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /** {@code [d.]hh:mm:ss[.fff]} wie bei .NET TimeSpan. */
    private static final Pattern TIMESPAN = Pattern.compile("^(?:(\\d+)\\.)?(\\d{1,2}):(\\d{1,2}):(\\d{1,2})(?:\\.(\\d{1,7}))?$");

    /** Alles ab ~10 Jahren wird als "unbegrenzt" angezeigt (Service Bus nutzt TimeSpan.MaxValue). */
    private static final Duration UNLIMITED_THRESHOLD = Duration.ofDays(3650);

    private Formats() {
    }

    public static String dateTime(OffsetDateTime time) {
        return time == null ? "" : DATE_TIME.format(time);
    }

    public static String duration(Duration d) {
        if (d == null) {
            return "";
        }
        if (d.compareTo(UNLIMITED_THRESHOLD) >= 0) {
            return "unlimited";
        }
        long days = d.toDays();
        String time = String.format(Locale.ROOT, "%02d:%02d:%02d", d.toHoursPart(), d.toMinutesPart(), d.toSecondsPart());
        return days > 0 ? days + "." + time : time;
    }

    public static String bytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double value = bytes;
        String[] units = {"KB", "MB", "GB", "TB"};
        int unit = -1;
        while (value >= 1024 && unit < units.length - 1) {
            value /= 1024;
            unit++;
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit]);
    }

    /**
     * Parst eine Dauer. Akzeptiert ISO-8601 ({@code PT5M}), TimeSpan-Format ({@code 1.02:03:04},
     * {@code 00:05:00}) oder eine reine Sekundenzahl. Leere Eingabe ergibt {@code null}.
     */
    public static Duration parseDuration(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String s = text.strip();
        if (s.matches("\\d+")) {
            return Duration.ofSeconds(Long.parseLong(s));
        }
        Matcher m = TIMESPAN.matcher(s);
        if (m.matches()) {
            long days = m.group(1) == null ? 0 : Long.parseLong(m.group(1));
            int hours = Integer.parseInt(m.group(2));
            int minutes = Integer.parseInt(m.group(3));
            int seconds = Integer.parseInt(m.group(4));
            if (minutes > 59 || seconds > 59 || (m.group(1) != null && hours > 23)) {
                throw new IllegalArgumentException("Invalid duration: " + text);
            }
            Duration d = Duration.ofDays(days).plusHours(hours).plusMinutes(minutes).plusSeconds(seconds);
            if (m.group(5) != null) {
                String fraction = (m.group(5) + "000000000").substring(0, 9);
                d = d.plusNanos(Long.parseLong(fraction));
            }
            return d;
        }
        try {
            return Duration.parse(s.toUpperCase(Locale.ROOT));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Invalid duration: '" + text + "'. Allowed: seconds, hh:mm:ss, d.hh:mm:ss or ISO-8601 (PT5M).", e);
        }
    }

    /**
     * Parst Application Properties im Format {@code key=value} (eine pro Zeile). Leere Zeilen und Zeilen,
     * die mit {@code #} beginnen, werden ignoriert. Werte bleiben Strings.
     */
    public static Map<String, Object> parseProperties(String text) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (text == null) {
            return result;
        }
        String[] lines = text.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Line " + (i + 1) + ": expected 'key=value', found '" + line + "'");
            }
            result.put(line.substring(0, eq).strip(), line.substring(eq + 1).strip());
        }
        return result;
    }

    public static String formatProperties(Map<String, Object> props) {
        StringBuilder sb = new StringBuilder();
        props.forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
        return sb.toString();
    }

    public static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
