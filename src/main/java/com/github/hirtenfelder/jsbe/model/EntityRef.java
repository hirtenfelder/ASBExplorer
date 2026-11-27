package com.github.hirtenfelder.jsbe.model;

import java.util.Objects;

/**
 * Identifiziert eine Service-Bus-Entity. Bei Subscriptions ist {@code topic} der Name des Topics,
 * bei Queues und Topics ist {@code topic} {@code null}.
 */
public record EntityRef(EntityType type, String name, String topic) {

    public EntityRef {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(name, "name");
        if (type == EntityType.SUBSCRIPTION && topic == null) {
            throw new IllegalArgumentException("Subscription benötigt einen Topic-Namen");
        }
    }

    public static EntityRef queue(String name) {
        return new EntityRef(EntityType.QUEUE, name, null);
    }

    public static EntityRef topic(String name) {
        return new EntityRef(EntityType.TOPIC, name, null);
    }

    public static EntityRef subscription(String topic, String name) {
        return new EntityRef(EntityType.SUBSCRIPTION, name, topic);
    }

    /** Pfad wie im Service Bus, z.B. {@code orders/Subscriptions/billing}. */
    public String path() {
        return type == EntityType.SUBSCRIPTION ? topic + "/Subscriptions/" + name : name;
    }

    /** Können Nachrichten von dieser Entity empfangen werden? */
    public boolean isReceivable() {
        return type != EntityType.TOPIC;
    }

    /** Können Nachrichten an diese Entity gesendet werden? */
    public boolean isSendable() {
        return type != EntityType.SUBSCRIPTION;
    }

    /** Textform zum Speichern, z.B. {@code QUEUE:orders} oder {@code SUBSCRIPTION:events/billing}. */
    public String encode() {
        return type.name() + ":" + (type == EntityType.SUBSCRIPTION ? topic + "/" + name : name);
    }

    /** Gegenstück zu {@link #encode()}. */
    public static EntityRef decode(String text) {
        int colon = text.indexOf(':');
        if (colon <= 0 || colon == text.length() - 1) {
            throw new IllegalArgumentException("Ungültige Entity: " + text);
        }
        EntityType type = EntityType.valueOf(text.substring(0, colon));
        String rest = text.substring(colon + 1);
        if (type == EntityType.SUBSCRIPTION) {
            int slash = rest.indexOf('/');
            if (slash <= 0 || slash == rest.length() - 1) {
                throw new IllegalArgumentException("Ungültige Subscription: " + text);
            }
            return subscription(rest.substring(0, slash), rest.substring(slash + 1));
        }
        return new EntityRef(type, rest, null);
    }

    @Override
    public String toString() {
        return type.displayName() + " " + path();
    }
}
