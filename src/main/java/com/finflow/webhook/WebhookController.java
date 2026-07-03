package com.finflow.webhook;

import com.finflow.exception.ResourceNotFoundException;
import com.finflow.merchant.entity.Merchant;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.webhook.dto.WebhookDeliveryResponse;
import com.finflow.webhook.dto.WebhookEndpointRegistrationRequest;
import com.finflow.webhook.dto.WebhookEndpointResponse;
import com.finflow.webhook.repository.WebhookDeliveryRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/webhooks")
@Tag(name = "Webhooks", description = "Merchant Webhook subscriptions and delivery history")
@SecurityRequirement(name = "ApiKeyAuth")
public class WebhookController {

    private final WebhookService webhookService;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final PaymentRepository paymentRepository;

    public WebhookController(WebhookService webhookService,
                             WebhookDeliveryRepository webhookDeliveryRepository,
                             PaymentRepository paymentRepository) {
        this.webhookService = webhookService;
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.paymentRepository = paymentRepository;
    }

    @PostMapping
    @Operation(summary = "Register a webhook endpoint", description = "Register a URL where payment lifecycle notifications will be sent.")
    public ResponseEntity<WebhookEndpointResponse> register(
            @AuthenticationPrincipal Merchant merchant,
            @Valid @RequestBody WebhookEndpointRegistrationRequest request) {
        WebhookEndpointResponse response = webhookService.registerEndpoint(merchant, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping
    @Operation(summary = "Get registered webhook endpoints", description = "Retrieve list of active webhook URLs registered under the merchant profile.")
    public ResponseEntity<List<WebhookEndpointResponse>> listEndpoints(
            @AuthenticationPrincipal Merchant merchant) {
        List<WebhookEndpointResponse> response = webhookService.getEndpoints(merchant);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/deliveries/{paymentId}")
    @Operation(summary = "Get webhook delivery history", description = "Retrieve list of webhook delivery attempts for a given payment. Validates merchant ownership.")
    public ResponseEntity<List<WebhookDeliveryResponse>> getDeliveryHistory(
            @AuthenticationPrincipal Merchant merchant,
            @PathVariable String paymentId) {
        
        // Validate merchant ownership
        Payment payment = paymentRepository.findById(paymentId)
            .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));
        
        if (!payment.getMerchant().getId().equals(merchant.getId())) {
            throw new ResourceNotFoundException("Payment not found: " + paymentId);
        }

        List<WebhookDeliveryResponse> deliveries = webhookDeliveryRepository.findByPaymentId(paymentId)
            .stream()
            .map(WebhookDeliveryResponse::from)
            .collect(Collectors.toList());
            
        return ResponseEntity.ok(deliveries);
    }
}
