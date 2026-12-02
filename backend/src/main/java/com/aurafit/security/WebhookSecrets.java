package com.aurafit.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Shared-secret checks for third-party webhooks (SePay, GHN).
 * Fail-closed: a missing or blank expected secret never matches, so forgetting to configure
 * a secret disables the webhook instead of opening it to everyone.
 */
public final class WebhookSecrets {

    private WebhookSecrets() {
    }

    /**
     * Constant-time comparison of the secret sent by the caller with the configured one.
     *
     * @return {@code true} only when a secret is configured and the provided value matches it exactly
     */
    public static boolean matches(String provided, String expected) {
        if (!isConfigured(expected) || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                provided.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isConfigured(String expected) {
        return expected != null && !expected.isBlank();
    }
}
