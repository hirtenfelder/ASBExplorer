package com.github.hirtenfelder.asbexplorer.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityRefTest {

    @Test
    void buildsPaths() {
        assertEquals("orders", EntityRef.queue("orders").path());
        assertEquals("events/Subscriptions/billing", EntityRef.subscription("events", "billing").path());
    }

    @Test
    void capabilities() {
        assertTrue(EntityRef.queue("q").isSendable());
        assertTrue(EntityRef.queue("q").isReceivable());
        assertTrue(EntityRef.topic("t").isSendable());
        assertFalse(EntityRef.topic("t").isReceivable());
        assertFalse(EntityRef.subscription("t", "s").isSendable());
        assertTrue(EntityRef.subscription("t", "s").isReceivable());
    }

    @Test
    void subscriptionRequiresTopic() {
        assertThrows(IllegalArgumentException.class, () -> new EntityRef(EntityType.SUBSCRIPTION, "s", null));
    }

    @Test
    void encodesAndDecodes() {
        for (EntityRef ref : java.util.List.of(EntityRef.queue("orders"), EntityRef.topic("events"),
                EntityRef.subscription("events", "billing"))) {
            assertEquals(ref, EntityRef.decode(ref.encode()));
        }
        assertEquals("SUBSCRIPTION:events/billing", EntityRef.subscription("events", "billing").encode());
        assertThrows(IllegalArgumentException.class, () -> EntityRef.decode("QUEUE:"));
        assertThrows(IllegalArgumentException.class, () -> EntityRef.decode("SUBSCRIPTION:events"));
        assertThrows(IllegalArgumentException.class, () -> EntityRef.decode("FOO:x"));
    }
}
