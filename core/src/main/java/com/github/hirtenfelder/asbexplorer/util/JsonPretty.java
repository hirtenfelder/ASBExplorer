package com.github.hirtenfelder.asbexplorer.util;

/** Minimaler JSON-Formatierer ohne externe Abhängigkeit. Validiert nicht, sondern rückt nur ein. */
public final class JsonPretty {

    private JsonPretty() {
    }

    /** Liefert {@code true}, wenn der Text wie ein JSON-Objekt oder -Array aussieht. */
    public static boolean looksLikeJson(String s) {
        if (s == null) {
            return false;
        }
        String t = s.strip();
        return (t.startsWith("{") && t.endsWith("}")) || (t.startsWith("[") && t.endsWith("]"));
    }

    public static String format(String json) {
        StringBuilder out = new StringBuilder(json.length() + json.length() / 4);
        int indent = 0;
        boolean inString = false;
        boolean escaped = false;
        String s = json.strip();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inString) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            switch (c) {
                case '"' -> {
                    inString = true;
                    out.append(c);
                }
                case '{', '[' -> {
                    char close = c == '{' ? '}' : ']';
                    int next = nextNonWhitespace(s, i + 1);
                    if (next < s.length() && s.charAt(next) == close) {
                        out.append(c).append(close);
                        i = next;
                    } else {
                        out.append(c);
                        indent++;
                        newline(out, indent);
                    }
                }
                case '}', ']' -> {
                    indent = Math.max(0, indent - 1);
                    newline(out, indent);
                    out.append(c);
                }
                case ',' -> {
                    out.append(c);
                    newline(out, indent);
                }
                case ':' -> out.append(": ");
                default -> {
                    if (!Character.isWhitespace(c)) {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    private static int nextNonWhitespace(String s, int from) {
        int i = from;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static void newline(StringBuilder out, int indent) {
        out.append('\n');
        out.append("  ".repeat(indent));
    }
}
