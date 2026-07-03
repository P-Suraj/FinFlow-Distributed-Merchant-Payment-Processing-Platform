package com.finflow.ledger;

import com.finflow.ledger.dto.LedgerEntryResponse;
import com.finflow.ledger.entity.LedgerEntry;
import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.entity.Merchant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ledger")
@Tag(name = "Ledger", description = "Merchant double-entry accounting records")
@SecurityRequirement(name = "ApiKeyAuth")
public class LedgerController {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerController(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @GetMapping
    @Operation(summary = "Get ledger entries", description = "Retrieve double-entry journal records associated with the merchant's payments. Supports paymentId filtering and pagination.")
    public ResponseEntity<Page<LedgerEntryResponse>> getLedgerEntries(
            @AuthenticationPrincipal Merchant merchant,
            @RequestParam(required = false) String paymentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        Page<LedgerEntry> entries;

        if (paymentId != null && !paymentId.isBlank()) {
            entries = ledgerEntryRepository.findByMerchantIdAndPaymentId(merchant.getId(), paymentId, pageable);
        } else {
            entries = ledgerEntryRepository.findByMerchantId(merchant.getId(), pageable);
        }

        Page<LedgerEntryResponse> response = entries.map(LedgerEntryResponse::from);
        return ResponseEntity.ok(response);
    }
}
