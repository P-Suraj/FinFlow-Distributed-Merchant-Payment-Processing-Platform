package com.finflow.payment.dto;

import com.finflow.payment.entity.Payment;
import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
    String id,
    String merchantId,
    BigDecimal amount,
    String currency,
    Payment.PaymentStatus status,
    Payment.PaymentMethod paymentMethod,
    String walletId,
    String idempotencyKey,
    Instant createdAt,
    Instant updatedAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
            payment.getId(),
            payment.getMerchant().getId(),
            payment.getAmount(),
            payment.getCurrency(),
            payment.getStatus(),
            payment.getPaymentMethod(),
            payment.getWallet() != null ? payment.getWallet().getId() : null,
            payment.getIdempotencyKey(),
            payment.getCreatedAt(),
            payment.getUpdatedAt()
        );
    }
}
