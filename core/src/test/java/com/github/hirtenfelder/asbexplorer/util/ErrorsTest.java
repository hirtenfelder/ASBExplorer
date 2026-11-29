package com.github.hirtenfelder.asbexplorer.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorsTest {

    @Test
    void describesRootCause() {
        RuntimeException e = new RuntimeException("outer", new IllegalStateException("inner"));
        assertEquals("inner", Errors.describe(e));
        assertEquals("IllegalStateException", Errors.describe(new IllegalStateException()));
    }

    @Test
    void detectsMissingPermissions() {
        RuntimeException e = new RuntimeException("Status code 401, Manage,EntityRead claims required");
        assertTrue(Errors.isUnauthorized(e));
        assertTrue(Errors.describe(e).contains("Manage"));
        assertFalse(Errors.isUnauthorized(new RuntimeException("timeout")));
    }
}
