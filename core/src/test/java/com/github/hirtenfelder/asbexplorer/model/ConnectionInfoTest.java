package com.github.hirtenfelder.asbexplorer.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionInfoTest {

    private static final String CS =
            "Endpoint=sb://contoso.servicebus.windows.net/;SharedAccessKeyName=RootManageSharedAccessKey;SharedAccessKey=abc=";

    @Test
    void parsesNamespaceConnectionString() {
        ConnectionInfo info = ConnectionInfo.parse(CS);
        assertEquals("contoso.servicebus.windows.net", info.host());
        assertEquals("contoso", info.namespace());
        assertEquals("RootManageSharedAccessKey", info.keyName());
        assertFalse(info.emulator());
    }

    @Test
    void keyMayContainEqualsAndKeysAreCaseInsensitive() {
        ConnectionInfo info = ConnectionInfo.parse(
                "endpoint=sb://localhost;sharedaccesskeyname=k;sharedaccesskey=a==;UseDevelopmentEmulator=true;");
        assertEquals("localhost", info.host());
        assertTrue(info.emulator());
    }

    @Test
    void acceptsSasToken() {
        ConnectionInfo info = ConnectionInfo.parse("Endpoint=sb://x.servicebus.windows.net/;SharedAccessSignature=SharedAccessSignature sr=x&sig=y");
        assertEquals("(SAS token)", info.keyName());
    }

    @Test
    void rejectsInvalidConnectionStrings() {
        assertThrows(IllegalArgumentException.class, () -> ConnectionInfo.parse(""));
        assertThrows(IllegalArgumentException.class, () -> ConnectionInfo.parse("foo"));
        assertThrows(IllegalArgumentException.class, () -> ConnectionInfo.parse("SharedAccessKeyName=a;SharedAccessKey=b"));
        assertThrows(IllegalArgumentException.class, () -> ConnectionInfo.parse("Endpoint=sb://x.servicebus.windows.net/"));
        assertThrows(IllegalArgumentException.class, () -> ConnectionInfo.parse(CS + ";EntityPath=t/Subscriptions/s"));
    }

    @Test
    void parsesEntityScopedConnectionString() {
        ConnectionInfo info = ConnectionInfo.parse(
                "Endpoint=sb://contoso.servicebus.windows.net/;SharedAccessKeyName=listen;SharedAccessKey=abc=;EntityPath=orders");
        assertTrue(info.isEntityScoped());
        assertEquals("orders", info.entityPath());
        assertEquals("abc=", info.sharedAccessKey());
        assertEquals("Endpoint=sb://contoso.servicebus.windows.net/;SharedAccessKeyName=listen;SharedAccessKey=abc=",
                info.withoutEntityPath());
        assertFalse(ConnectionInfo.parse(CS).isEntityScoped());
    }

    @Test
    void toStringDoesNotLeakSecrets() {
        String s = ConnectionInfo.parse(CS).toString();
        assertFalse(s.contains("abc="));
    }
}
