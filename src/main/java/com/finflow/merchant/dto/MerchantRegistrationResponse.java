package com.finflow.merchant.dto;

import java.math.BigDecimal;

public record MerchantRegistrationResponse(
    String id,
    String name,
    String email,
    BigDecimal receivableBalance,
    String apiKey
) {}
