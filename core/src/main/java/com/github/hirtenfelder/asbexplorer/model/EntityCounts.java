package com.github.hirtenfelder.asbexplorer.model;

/** Nachrichtenzähler einer Queue oder Subscription. */
public record EntityCounts(long active, long deadLetter, long scheduled, long total) {

    public static final EntityCounts UNKNOWN = new EntityCounts(-1, -1, -1, -1);

    public boolean isKnown() {
        return active >= 0;
    }
}
