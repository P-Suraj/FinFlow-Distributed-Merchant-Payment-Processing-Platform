package com.finflow.wallet;

import com.finflow.merchant.entity.Merchant;
import com.finflow.wallet.dto.WalletResponse;
import com.finflow.wallet.dto.WalletTopUpRequest;
import com.finflow.wallet.entity.Wallet;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wallets")
@Tag(name = "Wallets", description = "Customer wallet balances and top-up operations")
@SecurityRequirement(name = "ApiKeyAuth")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/{customerRef}")
    @Operation(summary = "Get wallet balance", description = "Retrieve wallet details and current balance for a customer scoped to the authenticated merchant.")
    public ResponseEntity<WalletResponse> getBalance(
            @AuthenticationPrincipal Merchant merchant,
            @PathVariable String customerRef) {
        Wallet wallet = walletService.getWallet(merchant, customerRef);
        return ResponseEntity.ok(WalletResponse.from(wallet));
    }

    @PostMapping("/topup")
    @Operation(summary = "Top up wallet balance", description = "Pre-fund a customer wallet balance via external gateway settlement suspense.")
    public ResponseEntity<WalletResponse> topUp(
            @AuthenticationPrincipal Merchant merchant,
            @Valid @RequestBody WalletTopUpRequest request) {
        Wallet wallet = walletService.topUpWallet(
            merchant,
            request.customerRef(),
            request.amount(),
            request.currency()
        );
        return ResponseEntity.ok(WalletResponse.from(wallet));
    }
}
