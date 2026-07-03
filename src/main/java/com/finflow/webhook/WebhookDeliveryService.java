package com.finflow.webhook;

import com.finflow.common.MetricsService;
import com.finflow.messaging.EventPublisher;
import com.finflow.util.CryptoUtil;
import com.finflow.webhook.entity.WebhookDelivery;
import com.finflow.webhook.repository.WebhookDeliveryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Random;

@Service
public class WebhookDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(WebhookDeliveryService.class);
    private static final int MAX_ATTEMPTS = 5;
    private final Random random = new Random();

    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final EventPublisher eventPublisher;
    private final RestClient restClient;
    private final MetricsService metricsService;

    @org.springframework.beans.factory.annotation.Autowired
    public WebhookDeliveryService(WebhookDeliveryRepository webhookDeliveryRepository,
                                  EventPublisher eventPublisher,
                                  MetricsService metricsService) {
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.eventPublisher = eventPublisher;
        this.metricsService = metricsService;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(5000);

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    // Package-private constructor for testing injection
    WebhookDeliveryService(WebhookDeliveryRepository webhookDeliveryRepository,
                           EventPublisher eventPublisher,
                           RestClient restClient,
                           MetricsService metricsService) {
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.eventPublisher = eventPublisher;
        this.restClient = restClient;
        this.metricsService = metricsService;
    }

    @Transactional
    public void deliverWebhook(String deliveryId) {
        log.info("Processing webhook delivery for ID: {}", deliveryId);

        WebhookDelivery delivery = webhookDeliveryRepository.findById(deliveryId)
            .orElseThrow(() -> new IllegalArgumentException("Webhook delivery not found: " + deliveryId));

        if (delivery.getStatus() == WebhookDelivery.WebhookDeliveryStatus.SUCCESS) {
            log.info("Webhook delivery {} already succeeded. Skipping.", deliveryId);
            return;
        }

        String secret = delivery.getEndpoint().getSecret();
        String payload = delivery.getPayload();
        String url = delivery.getEndpoint().getUrl();

        // Hardened Webhook Signatures: sign timestamp + "." + payload
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signaturePayload = timestamp + "." + payload;
        String signature = CryptoUtil.generateHmacSha256(signaturePayload, secret);

        delivery.setAttemptCount(delivery.getAttemptCount() + 1);
        delivery.setLastAttemptAt(Instant.now());

        try {
            log.info("Sending webhook POST to {} (Attempt: {})", url, delivery.getAttemptCount());
            
            var response = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("X-FinFlow-Signature", signature)
                    .header("X-FinFlow-Timestamp", timestamp)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();

            int statusCode = response.getStatusCode().value();
            delivery.setResponseCode(statusCode);
            delivery.setResponseBody("OK");
            delivery.setStatus(WebhookDelivery.WebhookDeliveryStatus.SUCCESS);
            delivery.setNextAttemptAt(null);
            
            // Record Success Metric
            metricsService.incrementWebhookSuccess();
            
            log.info("Webhook delivery {} succeeded with status code {}", deliveryId, statusCode);

        } catch (Exception e) {
            log.warn("Webhook delivery {} failed: {}", deliveryId, e.getMessage());
            delivery.setResponseCode(500);
            delivery.setResponseBody(e.getMessage());
            
            if (delivery.getAttemptCount() >= MAX_ATTEMPTS) {
                delivery.setStatus(WebhookDelivery.WebhookDeliveryStatus.FAILED);
                delivery.setNextAttemptAt(null);
                
                // Record Failure Metric
                metricsService.incrementWebhookFailure();
                
                log.error("Webhook delivery {} failed permanently after {} attempts", deliveryId, MAX_ATTEMPTS);
            } else {
                // Exponential backoff with jitter: 2^attempt seconds + random jitter (0-1000ms)
                int jitterMs = random.nextInt(1000);
                int delaySeconds = (int) Math.pow(2, delivery.getAttemptCount());
                int totalDelayMs = (delaySeconds * 1000) + jitterMs;
                
                Instant nextAttempt = Instant.now().plusMillis(totalDelayMs);
                delivery.setNextAttemptAt(nextAttempt);
                
                // Record Retry Metric
                metricsService.incrementWebhookRetry();
                
                log.info("Scheduling webhook retry in {}ms (Attempt: {})", totalDelayMs, delivery.getAttemptCount() + 1);
                eventPublisher.publishWebhookRetry(delivery.getId(), totalDelayMs);
            }
        }

        webhookDeliveryRepository.save(delivery);
    }
}
