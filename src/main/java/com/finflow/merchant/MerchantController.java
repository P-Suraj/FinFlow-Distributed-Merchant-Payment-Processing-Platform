package com.finflow.merchant;

import com.finflow.merchant.dto.ApiKeyCreateRequest;
import com.finflow.merchant.dto.ApiKeyResponse;
import com.finflow.merchant.dto.MerchantProfileResponse;
import com.finflow.merchant.dto.MerchantRegistrationRequest;
import com.finflow.merchant.dto.MerchantRegistrationResponse;
import com.finflow.merchant.entity.Merchant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/merchants")
@Tag(name = "Merchants", description = "Merchant registrations and credentials management")
public class MerchantController {

    private final MerchantService merchantService;

    public MerchantController(MerchantService merchantService) {
        this.merchantService = merchantService;
    }

    @PostMapping
    @Operation(summary = "Register a merchant", description = "Create a new merchant profile and generate the first API key (returned in response). Public endpoint.")
    public ResponseEntity<MerchantRegistrationResponse> register(
            @Valid @RequestBody MerchantRegistrationRequest request) {
        MerchantRegistrationResponse response = merchantService.registerMerchant(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/keys")
    @Operation(summary = "Generate an API key", description = "Generate an additional API key for the merchant. Secured endpoint.")
    @SecurityRequirement(name = "ApiKeyAuth")
    public ResponseEntity<ApiKeyResponse> createKey(
            @AuthenticationPrincipal Merchant merchant,
            @Valid @RequestBody ApiKeyCreateRequest request) {
        ApiKeyResponse response = merchantService.createApiKey(merchant, request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/me")
    @Operation(summary = "Get merchant profile", description = "Retrieve profile details, balance information, settlement metrics, and API keys metadata. Secured endpoint.")
    @SecurityRequirement(name = "ApiKeyAuth")
    public ResponseEntity<MerchantProfileResponse> getProfile(
            @AuthenticationPrincipal Merchant merchant) {
        MerchantProfileResponse response = merchantService.getProfile(merchant);
        return ResponseEntity.ok(response);
    }
}
