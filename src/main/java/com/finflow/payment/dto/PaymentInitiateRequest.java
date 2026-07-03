package com.finflow.payment.dto;

import com.finflow.payment.entity.Payment;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentInitiateRequest(
    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    BigDecimal amount,

    @NotBlank(message = "currency is required")
    @Size(min = 3, max = 3, message = "currency must be a 3-character ISO code")
    String currency,

    @NotNull(message = "payment_method is required")
    Payment.PaymentMethod paymentMethod,

    // Required if paymentMethod is WALLET
    String customerRef,

    // Client idempotency key (can also be passed in header)
    String idempotencyKey
) {}
