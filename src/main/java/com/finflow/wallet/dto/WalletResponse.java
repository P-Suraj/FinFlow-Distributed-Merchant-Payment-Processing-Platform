package com.finflow.wallet.dto;

import com.finflow.wallet.entity.Wallet;
import java.math.BigDecimal;
import java.time.Instant;

public record WalletResponse(
    String id,
    String merchantId,
    String customerRef,
    BigDecimal balance,
    Instant createdAt,
    Instant updatedAt
) {
    public static WalletResponse from(Wallet wallet) {
        return new WalletResponse(
            wallet.getId(),
            wallet.getMerchant().getId(),
            wallet.getCustomerRef(),
            wallet.getPreFundedBalance(),
            wallet.getCreatedAt(),
            wallet.getUpdatedAt()
        );
    }
}
