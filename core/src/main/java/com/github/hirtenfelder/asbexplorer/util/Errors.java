package com.github.hirtenfelder.asbexplorer.util;

import java.util.Locale;

/** Aufbereitung von Fehlern für Benutzer. */
public final class Errors {

    private Errors() {
    }

    /** Ursprüngliche Ursache einer (ggf. verschachtelten) Exception. */
    public static Throwable rootCause(Throwable t) {
        Throwable current = t;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        return current;
    }

    /** Ist der Fehler eine fehlende Berechtigung (HTTP 401 / fehlende Claims)? */
    public static boolean isUnauthorized(Throwable t) {
        String text = (t.getMessage() + " " + rootCause(t).getMessage()).toLowerCase(Locale.ROOT);
        return text.contains("401") || text.contains("unauthorized") || text.contains("claim");
    }

    /** Kurze, verständliche Fehlermeldung (inkl. Hinweis bei fehlender Berechtigung). */
    public static String describe(Throwable t) {
        if (isUnauthorized(t)) {
            return "Not authorized – the 'Manage' right is required for management data.";
        }
        Throwable root = rootCause(t);
        String message = root.getMessage() != null ? root.getMessage() : t.getMessage();
        return message == null ? root.getClass().getSimpleName() : message;
    }
}
