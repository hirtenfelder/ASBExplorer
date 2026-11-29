package com.github.hirtenfelder.asbexplorer.model;

import java.time.Duration;
import java.util.Map;

/**
 * Parameter zum Senden einer oder mehrerer Nachrichten.
 *
 * @param scheduleDelay Verzögerung bis zur Zustellung oder {@code null} für sofortige Zustellung
 * @param timeToLive    TTL oder {@code null} für den Default der Entity
 * @param count         Anzahl Kopien, die gesendet werden
 */
public record SendRequest(
        String body,
        String contentType,
        String messageId,
        String subject,
        String correlationId,
        String sessionId,
        String to,
        String replyTo,
        Duration timeToLive,
        Duration scheduleDelay,
        Map<String, Object> applicationProperties,
        int count) {

    public SendRequest {
        applicationProperties = applicationProperties == null ? Map.of() : Map.copyOf(applicationProperties);
        if (count < 1) {
            throw new IllegalArgumentException("Count must be at least 1");
        }
    }
}
