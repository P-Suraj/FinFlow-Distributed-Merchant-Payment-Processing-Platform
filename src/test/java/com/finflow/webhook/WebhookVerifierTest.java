package com.finflow.webhook;

import com.finflow.util.CryptoUtil;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;

public class WebhookVerifierTest {

    @Test
    public void testVerifyWebhook_Success() {
        String payload = "{\"event\":\"payment.settled\"}";
        String secret = "webhook-signing-secret-123";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        
        String signaturePayload = timestamp + "." + payload;
        String signature = CryptoUtil.generateHmacSha256(signaturePayload, secret);

        boolean isValid = WebhookVerifier.verifyWebhook(payload, timestamp, signature, secret);

        assertThat(isValid).isTrue();
    }

    @Test
    public void testVerifyWebhook_ExpiredTimestamp_Rejected() {
        String payload = "{\"event\":\"payment.settled\"}";
        String secret = "webhook-signing-secret-123";
        
        // Use a timestamp from 10 minutes ago
        String expiredTimestamp = String.valueOf(Instant.now().getEpochSecond() - 600);
        
        String signaturePayload = expiredTimestamp + "." + payload;
        String signature = CryptoUtil.generateHmacSha256(signaturePayload, secret);

        boolean isValid = WebhookVerifier.verifyWebhook(payload, expiredTimestamp, signature, secret);

        assertThat(isValid).isFalse();
    }

    @Test
    public void testVerifyWebhook_FutureTimestamp_Rejected() {
        String payload = "{\"event\":\"payment.settled\"}";
        String secret = "webhook-signing-secret-123";
        
        // Use a timestamp from 10 minutes in the future
        String futureTimestamp = String.valueOf(Instant.now().getEpochSecond() + 600);
        
        String signaturePayload = futureTimestamp + "." + payload;
        String signature = CryptoUtil.generateHmacSha256(signaturePayload, secret);

        boolean isValid = WebhookVerifier.verifyWebhook(payload, futureTimestamp, signature, secret);

        assertThat(isValid).isFalse();
    }

    @Test
    public void testVerifyWebhook_InvalidSignature_Rejected() {
        String payload = "{\"event\":\"payment.settled\"}";
        String secret = "webhook-signing-secret-123";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String badSignature = "bad-signature-value-here";

        boolean isValid = WebhookVerifier.verifyWebhook(payload, timestamp, badSignature, secret);

        assertThat(isValid).isFalse();
    }
}
