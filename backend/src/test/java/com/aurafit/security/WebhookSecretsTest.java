package com.aurafit.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookSecretsTest {

    @Test
    void matchesOnlyTheExactConfiguredSecret() {
        assertThat(WebhookSecrets.matches("s3cret-value", "s3cret-value")).isTrue();
        assertThat(WebhookSecrets.matches("s3cret-valuE", "s3cret-value")).isFalse();
        assertThat(WebhookSecrets.matches("s3cret", "s3cret-value")).isFalse();
        assertThat(WebhookSecrets.matches("s3cret-value-and-more", "s3cret-value")).isFalse();
    }

    @Test
    void neverMatchesAMissingToken() {
        assertThat(WebhookSecrets.matches(null, "s3cret-value")).isFalse();
        assertThat(WebhookSecrets.matches("", "s3cret-value")).isFalse();
    }

    @Test
    void failsClosedWhenNoSecretIsConfigured() {
        assertThat(WebhookSecrets.matches("", "")).isFalse();
        assertThat(WebhookSecrets.matches(null, null)).isFalse();
        assertThat(WebhookSecrets.matches("anything", null)).isFalse();
        assertThat(WebhookSecrets.matches("   ", "   ")).isFalse();
        assertThat(WebhookSecrets.isConfigured("   ")).isFalse();
    }

    @Test
    void comparesNonAsciiSecretsByteForByte() {
        assertThat(WebhookSecrets.matches("mật-khẩu", "mật-khẩu")).isTrue();
        assertThat(WebhookSecrets.matches("mat-khau", "mật-khẩu")).isFalse();
    }
}
