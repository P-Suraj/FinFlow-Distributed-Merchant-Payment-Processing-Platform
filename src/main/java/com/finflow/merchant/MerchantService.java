package com.finflow.merchant;

import com.finflow.exception.InvalidRequestException;
import com.finflow.merchant.dto.ApiKeyCreateRequest;
import com.finflow.merchant.dto.ApiKeyResponse;
import com.finflow.merchant.dto.ApiKeyMetadata;
import com.finflow.merchant.dto.MerchantProfileResponse;
import com.finflow.merchant.dto.MerchantRegistrationRequest;
import com.finflow.merchant.dto.MerchantRegistrationResponse;
import com.finflow.merchant.entity.ApiKey;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.webhook.repository.WebhookEndpointRepository;
import com.finflow.util.CryptoUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MerchantService {

    private static final Logger log = LoggerFactory.getLogger(MerchantService.class);

    private final MerchantRepository merchantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final WebhookEndpointRepository webhookEndpointRepository;

    public MerchantService(MerchantRepository merchantRepository, 
                           ApiKeyRepository apiKeyRepository,
                           WebhookEndpointRepository webhookEndpointRepository) {
        this.merchantRepository = merchantRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.webhookEndpointRepository = webhookEndpointRepository;
    }

    @Transactional(readOnly = true)
    public MerchantProfileResponse getProfile(Merchant merchant) {
        log.info("Fetching merchant profile details for merchant: {}", merchant.getId());

        // Refresh merchant state from DB
        Merchant dbMerchant = merchantRepository.findById(merchant.getId())
            .orElseThrow(() -> new InvalidRequestException("Merchant profile not found"));

        List<ApiKeyMetadata> keysMetadata = apiKeyRepository.findByMerchantId(dbMerchant.getId())
            .stream()
            .map(key -> new ApiKeyMetadata(
                key.getId(),
                key.getName(),
                key.getPrefix(),
                key.isActive(),
                key.getCreatedAt(),
                key.getExpiresAt()
            ))
            .collect(Collectors.toList());

        long webhookCount = webhookEndpointRepository.countByMerchantId(dbMerchant.getId());

        // Reserve balance placeholder: dynamically calculated as 10% of receivable balance for modern fintech simulation,
        // settlementSchedule placeholder set as Daily (T+2)
        BigDecimal reserveBalance = dbMerchant.getReceivableBalance().multiply(new BigDecimal("0.1000"));
        String settlementSchedule = "Daily (T+2)";

        return new MerchantProfileResponse(
            dbMerchant.getId(),
            dbMerchant.getName(),
            dbMerchant.getEmail(),
            dbMerchant.getReceivableBalance(),
            reserveBalance,
            settlementSchedule,
            dbMerchant.getCreatedAt(),
            keysMetadata,
            webhookCount
        );
    }

    @Transactional
    public MerchantRegistrationResponse registerMerchant(MerchantRegistrationRequest request) {
        log.info("Registering new merchant with email: {}", request.email());

        Merchant merchant = new Merchant(
            UUID.randomUUID().toString(),
            request.name(),
            request.email(),
            new BigDecimal("0.0000")
        );

        try {
            merchant = merchantRepository.saveAndFlush(merchant);
        } catch (DataIntegrityViolationException e) {
            throw new InvalidRequestException("Email address already registered: " + request.email());
        }

        // Generate initial API key
        String rawKey = CryptoUtil.generateKey();
        String prefix = "ff_live_";
        String fullKey = prefix + rawKey;
        String hashedKey = CryptoUtil.hashSha256(fullKey);

        ApiKey apiKey = new ApiKey(
            UUID.randomUUID().toString(),
            merchant,
            hashedKey,
            prefix,
            "Default Key",
            true,
            null // No expiration for default key
        );

        apiKeyRepository.save(apiKey);

        log.info("Merchant {} registered successfully. API key issued.", merchant.getId());

        return new MerchantRegistrationResponse(
            merchant.getId(),
            merchant.getName(),
            merchant.getEmail(),
            merchant.getReceivableBalance(),
            fullKey
        );
    }

    @Transactional
    public ApiKeyResponse createApiKey(Merchant merchant, ApiKeyCreateRequest request) {
        log.info("Generating additional API key for merchant: {}", merchant.getId());

        String rawKey = CryptoUtil.generateKey();
        String prefix = "ff_live_";
        String fullKey = prefix + rawKey;
        String hashedKey = CryptoUtil.hashSha256(fullKey);

        ApiKey apiKey = new ApiKey(
            UUID.randomUUID().toString(),
            merchant,
            hashedKey,
            prefix,
            request.name(),
            true,
            null
        );

        apiKey = apiKeyRepository.save(apiKey);

        return new ApiKeyResponse(
            apiKey.getId(),
            apiKey.getName(),
            apiKey.getPrefix(),
            fullKey,
            apiKey.isActive(),
            apiKey.getCreatedAt()
        );
    }
}
