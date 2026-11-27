package com.github.hirtenfelder.jsbe.model;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Geparster Service-Bus-Connection-String.
 *
 * @param entityPath Name der Queue bzw. des Topics, falls der Connection String auf eine Entity beschränkt ist
 *                   ({@code EntityPath=...}), sonst {@code null}
 */
public record ConnectionInfo(
        String connectionString,
        String endpoint,
        String host,
        String keyName,
        String sharedAccessKey,
        String sharedAccessSignature,
        String entityPath,
        boolean emulator) {

    public static ConnectionInfo parse(String connectionString) {
        if (connectionString == null || connectionString.isBlank()) {
            throw new IllegalArgumentException("Connection String ist leer.");
        }
        String cs = connectionString.strip();
        Map<String, String> parts = parseParts(cs);

        String endpoint = parts.get("endpoint");
        if (endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("Connection String enthält keinen 'Endpoint'.");
        }
        boolean hasKey = parts.containsKey("sharedaccesskey") && parts.containsKey("sharedaccesskeyname");
        boolean hasSas = parts.containsKey("sharedaccesssignature");
        if (!hasKey && !hasSas) {
            throw new IllegalArgumentException(
                    "Connection String benötigt 'SharedAccessKeyName' + 'SharedAccessKey' oder 'SharedAccessSignature'.");
        }

        String entityPath = parts.get("entitypath");
        if (entityPath != null) {
            entityPath = entityPath.strip();
            if (entityPath.isEmpty()) {
                entityPath = null;
            } else if (entityPath.contains("/")) {
                throw new IllegalArgumentException("EntityPath '" + entityPath + "' wird nicht unterstützt. "
                        + "Erwartet wird der Name einer Queue oder eines Topics.");
            }
        }

        String host;
        try {
            host = URI.create(endpoint).getHost();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Ungültiger Endpoint: " + endpoint, e);
        }
        if (host == null) {
            throw new IllegalArgumentException("Ungültiger Endpoint: " + endpoint);
        }
        boolean emulator = "true".equalsIgnoreCase(parts.get("usedevelopmentemulator"));
        String keyName = hasKey ? parts.get("sharedaccesskeyname") : "(SAS-Token)";
        return new ConnectionInfo(cs, endpoint, host, keyName,
                hasKey ? parts.get("sharedaccesskey") : null,
                hasSas ? parts.get("sharedaccesssignature") : null,
                entityPath, emulator);
    }

    /** Segmente {@code key=value}; Schlüssel in Kleinbuchstaben, Werte dürfen '=' enthalten. */
    private static Map<String, String> parseParts(String cs) {
        Map<String, String> parts = new LinkedHashMap<>();
        for (String segment : cs.split(";")) {
            if (segment.isBlank()) {
                continue;
            }
            int eq = segment.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Ungültiges Segment im Connection String: '" + segment + "'");
            }
            parts.put(segment.substring(0, eq).strip().toLowerCase(Locale.ROOT), segment.substring(eq + 1).strip());
        }
        return parts;
    }

    /** Ist der Connection String auf eine einzelne Queue bzw. ein Topic beschränkt? */
    public boolean isEntityScoped() {
        return entityPath != null;
    }

    /** Connection String ohne {@code EntityPath} (für Clients, die nur Namespace-Connection-Strings akzeptieren). */
    public String withoutEntityPath() {
        return java.util.Arrays.stream(connectionString.split(";"))
                .filter(s -> !s.isBlank())
                .filter(s -> !s.strip().toLowerCase(Locale.ROOT).startsWith("entitypath="))
                .collect(Collectors.joining(";"));
    }

    /** Namespace-Name, z.B. {@code contoso} für {@code contoso.servicebus.windows.net}. */
    public String namespace() {
        int dot = host.indexOf('.');
        return dot > 0 ? host.substring(0, dot) : host;
    }

    /** Ohne Geheimnisse, damit Schlüssel nicht versehentlich in Logs landen. */
    @Override
    public String toString() {
        return "ConnectionInfo[host=" + host + ", keyName=" + keyName + ", entityPath=" + entityPath + "]";
    }
}
