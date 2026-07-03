package com.finflow.wallet.dto;

import jakarta.validation.constraints.NotBlank;

public record WalletCreateRequest(
    @NotBlank(message = "customer_ref is required")
    String customerRef
) {}
