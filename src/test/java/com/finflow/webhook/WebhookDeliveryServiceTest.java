package com.finflow.webhook;

import com.finflow.merchant.entity.Merchant;
import com.finflow.messaging.EventPublisher;
import com.finflow.payment.entity.Payment;
import com.finflow.webhook.entity.WebhookDelivery;
import com.finflow.webhook.entity.WebhookEndpoint;
import com.finflow.webhook.repository.WebhookDeliveryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WebhookDeliveryServiceTest {

    @Mock
    private WebhookDeliveryRepository webhookDeliveryRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private RestClient restClient;

    @Mock
    private com.finflow.common.MetricsService metricsService;

    private WebhookDeliveryService webhookDeliveryService;

    private WebhookDelivery delivery;
    private WebhookEndpoint endpoint;

    @BeforeEach
    public void setUp() {
        webhookDeliveryService = new WebhookDeliveryService(webhookDeliveryRepository, eventPublisher, restClient, metricsService);
        
        Merchant merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", BigDecimal.ZERO);
        endpoint = new WebhookEndpoint("endpoint-1", merchant, "https://test.com/callback", "secret-key", true);
        Payment payment = new Payment("payment-1", merchant, new BigDecimal("10.00"), "INR", 
            Payment.PaymentStatus.SETTLED, Payment.PaymentMethod.GATEWAY, null, "idemp-1");
        
        delivery = new WebhookDelivery("delivery-1", endpoint, payment, "payment.settled", "{}", 
            WebhookDelivery.WebhookDeliveryStatus.PENDING);
    }

    @Test
    public void testDeliverWebhook_Success() {
        when(webhookDeliveryRepository.findById("delivery-1"))
            .thenReturn(Optional.of(delivery));

        ResponseEntity<Void> response = ResponseEntity.ok().build();
        
        when(restClient.post()
                .uri("https://test.com/callback")
                .contentType(any())
                .header(eq("X-FinFlow-Signature"), anyString())
                .header(eq("X-FinFlow-Timestamp"), anyString())
                .body(anyString())
                .retrieve()
                .toBodilessEntity())
            .thenReturn(response);

        webhookDeliveryService.deliverWebhook("delivery-1");

        assertThat(delivery.getStatus()).isEqualTo(WebhookDelivery.WebhookDeliveryStatus.SUCCESS);
        assertThat(delivery.getResponseCode()).isEqualTo(200);
        assertThat(delivery.getAttemptCount()).isEqualTo(1);
        
        verify(webhookDeliveryRepository, times(1)).save(delivery);
        verify(eventPublisher, never()).publishWebhookRetry(any(), anyInt());
    }

    @Test
    public void testDeliverWebhook_Failure_Retry() {
        when(webhookDeliveryRepository.findById("delivery-1"))
            .thenReturn(Optional.of(delivery));

        when(restClient.post()
                .uri("https://test.com/callback")
                .contentType(any())
                .header(eq("X-FinFlow-Signature"), anyString())
                .header(eq("X-FinFlow-Timestamp"), anyString())
                .body(anyString())
                .retrieve()
                .toBodilessEntity())
            .thenThrow(new RuntimeException("Connection Timeout"));

        webhookDeliveryService.deliverWebhook("delivery-1");

        assertThat(delivery.getStatus()).isEqualTo(WebhookDelivery.WebhookDeliveryStatus.PENDING);
        assertThat(delivery.getResponseCode()).isEqualTo(500);
        assertThat(delivery.getAttemptCount()).isEqualTo(1);
        assertThat(delivery.getNextAttemptAt()).isNotNull();

        verify(webhookDeliveryRepository, times(1)).save(delivery);
        // Verify it triggers a retry with a delay (which has 0-1000ms jitter)
        verify(eventPublisher, times(1)).publishWebhookRetry(eq("delivery-1"), anyInt());
    }

    @Test
    public void testDeliverWebhook_Failure_Permanent() {
        delivery.setAttemptCount(4); // Next attempt will be the 5th attempt (max)
        
        when(webhookDeliveryRepository.findById("delivery-1"))
            .thenReturn(Optional.of(delivery));

        when(restClient.post()
                .uri("https://test.com/callback")
                .contentType(any())
                .header(eq("X-FinFlow-Signature"), anyString())
                .header(eq("X-FinFlow-Timestamp"), anyString())
                .body(anyString())
                .retrieve()
                .toBodilessEntity())
            .thenThrow(new RuntimeException("Connection Timeout"));

        webhookDeliveryService.deliverWebhook("delivery-1");

        assertThat(delivery.getStatus()).isEqualTo(WebhookDelivery.WebhookDeliveryStatus.FAILED);
        assertThat(delivery.getResponseCode()).isEqualTo(500);
        assertThat(delivery.getAttemptCount()).isEqualTo(5);
        assertThat(delivery.getNextAttemptAt()).isNull();

        verify(webhookDeliveryRepository, times(1)).save(delivery);
        verify(eventPublisher, never()).publishWebhookRetry(any(), anyInt());
    }
}
