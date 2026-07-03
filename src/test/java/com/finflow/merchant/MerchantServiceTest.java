package com.finflow.merchant;

import com.finflow.merchant.dto.*;
import com.finflow.merchant.entity.ApiKey;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.webhook.repository.WebhookEndpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MerchantServiceTest {

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private WebhookEndpointRepository webhookEndpointRepository;

    @InjectMocks
    private MerchantService merchantService;

    private Merchant merchant;

    @BeforeEach
    public void setUp() {
        merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", new BigDecimal("100.0000"));
        merchant.setCreatedAt(Instant.now());
    }

    @Test
    public void testGetProfile_Success() {
        ApiKey apiKey = new ApiKey("key-1", merchant, "hash-1", "ff_live_", "Default", true, null);
        
        when(merchantRepository.findById("merchant-1")).thenReturn(Optional.of(merchant));
        when(apiKeyRepository.findByMerchantId("merchant-1")).thenReturn(Collections.singletonList(apiKey));
        when(webhookEndpointRepository.countByMerchantId("merchant-1")).thenReturn(5L);

        MerchantProfileResponse response = merchantService.getProfile(merchant);

        assertThat(response).isNotNull();
        assertThat(response.id()).isEqualTo("merchant-1");
        assertThat(response.businessName()).isEqualTo("Test Merchant");
        assertThat(response.currentBalance()).isEqualByComparingTo("100.0000");
        assertThat(response.reserveBalance()).isEqualByComparingTo("10.0000"); // 10%
        assertThat(response.webhookCount()).isEqualTo(5L);
        assertThat(response.apiKeys()).hasSize(1);
        assertThat(response.apiKeys().get(0).name()).isEqualTo("Default");
    }

    @Test
    public void testRegisterMerchant_Success() {
        MerchantRegistrationRequest request = new MerchantRegistrationRequest("New Merchant", "new@merchant.com");
        
        when(merchantRepository.saveAndFlush(any(Merchant.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MerchantRegistrationResponse response = merchantService.registerMerchant(request);

        assertThat(response).isNotNull();
        assertThat(response.name()).isEqualTo("New Merchant");
        assertThat(response.email()).isEqualTo("new@merchant.com");
        assertThat(response.apiKey()).startsWith("ff_live_");

        verify(apiKeyRepository, times(1)).save(any(ApiKey.class));
    }

    @Test
    public void testCreateApiKey_Success() {
        ApiKeyCreateRequest request = new ApiKeyCreateRequest("Production Key");
        
        when(apiKeyRepository.save(any(ApiKey.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApiKeyResponse response = merchantService.createApiKey(merchant, request);

        assertThat(response).isNotNull();
        assertThat(response.name()).isEqualTo("Production Key");
        assertThat(response.prefix()).isEqualTo("ff_live_");
        assertThat(response.apiKey()).startsWith("ff_live_");
        assertThat(response.active()).isTrue();
    }
}
