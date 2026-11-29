package com.github.hirtenfelder.asbexplorer.model;

import java.util.List;

/**
 * Verbindungsparameter.
 *
 * @param entityType    nur bei Connection Strings mit {@code EntityPath}: Typ der Entity (Queue oder Topic) oder
 *                      {@code null} für automatische Erkennung (benötigt das Recht "Manage")
 * @param subscriptions nur bei Topics mit {@code EntityPath}: manuell bekannte Subscriptions, falls die Liste
 *                      mangels Berechtigung nicht abgefragt werden kann
 */
public record ConnectionOptions(String connectionString, EntityType entityType, List<String> subscriptions) {

    public ConnectionOptions {
        if (entityType == EntityType.SUBSCRIPTION) {
            throw new IllegalArgumentException("Entity type must be queue or topic");
        }
        subscriptions = subscriptions == null ? List.of() : List.copyOf(subscriptions);
    }

    public static ConnectionOptions of(String connectionString) {
        return new ConnectionOptions(connectionString, null, List.of());
    }
}
