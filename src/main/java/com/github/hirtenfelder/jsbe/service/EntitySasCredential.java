package com.github.hirtenfelder.jsbe.service;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenCredential;
import com.azure.core.credential.TokenRequestContext;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;

/**
 * Liefert SAS-Tokens, die auf eine einzelne Entity ausgestellt sind.
 * <p>
 * Der {@code ServiceBusAdministrationClient} signiert Tokens bei Connection Strings immer für den Namespace
 * ({@code https://<host>}). Ein Schlüssel, der nur für eine Queue/ein Topic gilt, wird dafür abgelehnt. Diese
 * Klasse stellt das Token stattdessen für {@code https://<host>/<entity>} aus.
 */
final class EntitySasCredential implements TokenCredential {

    private static final Duration VALIDITY = Duration.ofHours(1);

    private final String resourceUri;
    private final String keyName;
    private final String key;
    private final String staticSignature;

    private EntitySasCredential(String resourceUri, String keyName, String key, String staticSignature) {
        this.resourceUri = resourceUri;
        this.keyName = keyName;
        this.key = key;
        this.staticSignature = staticSignature;
    }

    /** Signiert Tokens mit einem Shared Access Key. */
    static EntitySasCredential fromKey(String host, String entityPath, String keyName, String key) {
        return new EntitySasCredential("https://" + host + "/" + entityPath, keyName, key, null);
    }

    /** Verwendet ein bereits vorhandenes SAS-Token unverändert. */
    static EntitySasCredential fromSignature(String sharedAccessSignature) {
        return new EntitySasCredential(null, null, null, sharedAccessSignature);
    }

    @Override
    public Mono<AccessToken> getToken(TokenRequestContext request) {
        return Mono.fromCallable(() -> getTokenSync(request));
    }

    @Override
    public AccessToken getTokenSync(TokenRequestContext request) {
        if (staticSignature != null) {
            // Ablaufzeit unbekannt - der Dienst meldet ggf. selbst ein abgelaufenes Token
            return new AccessToken(staticSignature, OffsetDateTime.now().plusYears(1));
        }
        OffsetDateTime expiresAt = OffsetDateTime.now().plus(VALIDITY);
        return new AccessToken(createToken(resourceUri, keyName, key, expiresAt.toEpochSecond()), expiresAt);
    }

    /** Erzeugt ein SAS-Token nach dem Verfahren von Azure Service Bus (HMAC-SHA256). */
    static String createToken(String resourceUri, String keyName, String key, long expiryEpochSeconds) {
        String encodedUri = URLEncoder.encode(resourceUri, StandardCharsets.UTF_8);
        String stringToSign = encodedUri + "\n" + expiryEpochSeconds;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signature = Base64.getEncoder().encodeToString(mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8)));
            return "SharedAccessSignature sr=" + encodedUri
                    + "&sig=" + URLEncoder.encode(signature, StandardCharsets.UTF_8)
                    + "&se=" + expiryEpochSeconds
                    + "&skn=" + URLEncoder.encode(keyName, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SAS-Token konnte nicht erzeugt werden", e);
        }
    }
}
