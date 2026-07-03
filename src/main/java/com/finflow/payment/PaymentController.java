package com.finflow.payment;

import com.finflow.merchant.entity.Merchant;
import com.finflow.payment.dto.PaymentInitiateRequest;
import com.finflow.payment.dto.PaymentResponse;
import com.finflow.payment.entity.Payment;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "Payment initiation and status query endpoints")
@SecurityRequirement(name = "ApiKeyAuth")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @Operation(summary = "Initiate a payment", description = "Creates a payment in PENDING state and queues it for settlement. Handles client idempotency.")
    public ResponseEntity<PaymentResponse> initiatePayment(
            @AuthenticationPrincipal Merchant merchant,
            @RequestHeader(value = "Idempotency-Key", required = false) String headerIdempotencyKey,
            @Valid @RequestBody PaymentInitiateRequest request) {
        Payment payment = paymentService.createPayment(merchant, request, headerIdempotencyKey);
        return ResponseEntity.ok(PaymentResponse.from(payment));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get payment details", description = "Query current status and event history of a payment.")
    public ResponseEntity<PaymentResponse> getPayment(
            @AuthenticationPrincipal Merchant merchant,
            @PathVariable String id) {
        Payment payment = paymentService.getPayment(merchant, id);
        return ResponseEntity.ok(PaymentResponse.from(payment));
    }

    @GetMapping
    @Operation(summary = "List payments", description = "List all payments for the merchant, with support for pagination.")
    public ResponseEntity<Page<PaymentResponse>> listPayments(
            @AuthenticationPrincipal Merchant merchant,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<Payment> payments = paymentService.getPayments(merchant, pageable);
        Page<PaymentResponse> responses = payments.map(PaymentResponse::from);
        return ResponseEntity.ok(responses);
    }
}
