package com.finflow.merchant.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record MerchantProfileResponse(
    String id,
    String businessName,
    String email,
    BigDecimal currentBalance,
    BigDecimal reserveBalance,
    String settlementSchedule,
    Instant createdAt,
    List<ApiKeyMetadata> apiKeys,
    long webhookCount
) {}
