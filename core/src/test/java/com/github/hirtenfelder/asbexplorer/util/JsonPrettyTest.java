package com.github.hirtenfelder.asbexplorer.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonPrettyTest {

    @Test
    void indentsObjectsAndArrays() {
        String formatted = JsonPrettyTestHelper.normalize(JsonPretty.format("{\"a\":1,\"b\":[1,2],\"c\":{}}"));
        assertEquals("""
                {
                  "a": 1,
                  "b": [
                    1,
                    2
                  ],
                  "c": {}
                }""", formatted);
    }

    @Test
    void keepsStringContentUntouched() {
        String formatted = JsonPretty.format("{\"text\":\"a, b: {c} \\\"q\\\"\"}");
        assertEquals("{\n  \"text\": \"a, b: {c} \\\"q\\\"\"\n}", formatted);
    }

    @Test
    void detectsJson() {
        assertTrue(JsonPretty.looksLikeJson(" {\"a\":1} "));
        assertTrue(JsonPretty.looksLikeJson("[1]"));
        assertFalse(JsonPretty.looksLikeJson("hello"));
        assertFalse(JsonPretty.looksLikeJson(null));
    }

    private static final class JsonPrettyTestHelper {
        static String normalize(String s) {
            return s.replace("\r\n", "\n");
        }
    }
}
