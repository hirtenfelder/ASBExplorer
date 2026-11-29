package com.github.hirtenfelder.asbexplorer.ui;

import com.github.hirtenfelder.asbexplorer.model.EntityRef;

/** Wert eines Knotens im Entity-Baum. */
public record NodeData(Kind kind, EntityRef ref, String label) {

    public enum Kind {
        NAMESPACE, QUEUES, TOPICS, QUEUE, TOPIC, SUBSCRIPTION
    }

    public NodeData withLabel(String newLabel) {
        return new NodeData(kind, ref, newLabel);
    }
}
