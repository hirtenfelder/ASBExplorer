package com.github.hirtenfelder.asbexplorer.service;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenRequestContext;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntitySasCredentialTest {

    @Test
    void createsTokenScopedToEntity() throws Exception {
        String token = EntitySasCredential.createToken("https://contoso.servicebus.windows.net/orders", "listen",
                "secret", 1_800_000_000L);
        assertTrue(token.startsWith("SharedAccessSignature "));
        Map<String, String> parts = new LinkedHashMap<>();
        for (String kv : token.substring("SharedAccessSignature ".length()).split("&")) {
            int eq = kv.indexOf('=');
            parts.put(kv.substring(0, eq), kv.substring(eq + 1));
        }
        assertEquals("https%3A%2F%2Fcontoso.servicebus.windows.net%2Forders", parts.get("sr"));
        assertEquals("1800000000", parts.get("se"));
        assertEquals("listen", parts.get("skn"));

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec("secret".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String expected = Base64.getEncoder().encodeToString(
                mac.doFinal((parts.get("sr") + "\n1800000000").getBytes(StandardCharsets.UTF_8)));
        assertEquals(expected, URLDecoder.decode(parts.get("sig"), StandardCharsets.UTF_8));
    }

    @Test
    void credentialIssuesFreshTokensForEntity() {
        EntitySasCredential credential = EntitySasCredential.fromKey("contoso.servicebus.windows.net", "orders", "k", "s");
        AccessToken token = credential.getTokenSync(new TokenRequestContext().addScopes("https://ignored"));
        assertTrue(token.getToken().contains("sr=https%3A%2F%2Fcontoso.servicebus.windows.net%2Forders"));
        assertTrue(token.getExpiresAt().isAfter(OffsetDateTime.now().plusMinutes(50)));
    }

    @Test
    void passesThroughExistingSignature() {
        EntitySasCredential credential = EntitySasCredential.fromSignature("SharedAccessSignature sr=x&sig=y&se=1&skn=k");
        assertEquals("SharedAccessSignature sr=x&sig=y&se=1&skn=k",
                credential.getToken(new TokenRequestContext()).block().getToken());
    }
}
