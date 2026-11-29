package com.github.hirtenfelder.asbexplorer.model;

public enum EntityType {
    QUEUE("Queue"),
    TOPIC("Topic"),
    SUBSCRIPTION("Subscription");

    private final String displayName;

    EntityType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
