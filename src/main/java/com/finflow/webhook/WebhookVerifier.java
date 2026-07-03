package com.finflow.webhook;

import com.finflow.util.CryptoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;

public class WebhookVerifier {

    private static final Logger log = LoggerFactory.getLogger(WebhookVerifier.class);
    private static final long ALLOWED_TIME_WINDOW_SECONDS = 300; // 5 minutes

    /**
     * Verifies that the webhook payload matches the signature computed using the secret.
     * Prevents replay attacks by checking that the request timestamp is within the allowed window.
     */
    public static boolean verifyWebhook(String payload, String timestampStr, String signatureHeader, String secret) {
        if (payload == null || timestampStr == null || signatureHeader == null || secret == null) {
            log.warn("Missing signature validation parameters");
            return false;
        }

        try {
            long timestamp = Long.parseLong(timestampStr);
            long currentEpoch = Instant.now().getEpochSecond();
            
            // Check if timestamp is in the future or older than 5 minutes
            if (Math.abs(currentEpoch - timestamp) > ALLOWED_TIME_WINDOW_SECONDS) {
                log.warn("Webhook validation failed: timestamp is outside the allowed 5-minute window");
                return false;
            }

            // Compute expected signature: timestamp + "." + payload
            String signaturePayload = timestampStr + "." + payload;
            String expectedSignature = CryptoUtil.generateHmacSha256(signaturePayload, secret);

            // Use constant-time comparison to prevent timing attacks
            boolean isValid = CryptoUtil.constantTimeEquals(expectedSignature, signatureHeader);
            if (!isValid) {
                log.warn("Webhook validation failed: signature mismatch");
            }
            return isValid;
        } catch (NumberFormatException e) {
            log.warn("Webhook validation failed: invalid timestamp format: {}", timestampStr);
            return false;
        }
    }
}
