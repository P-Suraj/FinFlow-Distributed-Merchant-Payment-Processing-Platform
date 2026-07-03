package com.finflow.ledger.dto;

import com.finflow.ledger.entity.LedgerEntry;
import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryResponse(
    String id,
    String paymentId,
    String accountType,
    String accountId,
    BigDecimal debitAmount,
    BigDecimal creditAmount,
    Instant createdAt
) {
    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
            entry.getId(),
            entry.getPayment().getId(),
            entry.getAccountType().name(),
            entry.getAccountId(),
            entry.getDebitAmount(),
            entry.getCreditAmount(),
            entry.getCreatedAt()
        );
    }
}
