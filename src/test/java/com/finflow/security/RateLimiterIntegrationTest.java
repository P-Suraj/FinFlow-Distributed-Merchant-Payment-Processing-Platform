package com.finflow.security;

import com.finflow.BaseIntegrationTest;
import com.finflow.merchant.entity.ApiKey;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.util.CryptoUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

public class RateLimiterIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    @MockBean
    private RateLimiterService rateLimiterService;

    @Test
    public void testRateLimitingFilter_Blocked_Returns429WithHeaders() {
        // 1. Create a mock merchant and api key
        Merchant merchant = new Merchant("m-ratelimit", "Rate Limit Test", "limit@test.com", BigDecimal.ZERO);
        merchantRepository.save(merchant);

        String rawKey = "ff_live_ratelimit_key";
        String hashedKey = CryptoUtil.hashSha256(rawKey);
        ApiKey apiKey = new ApiKey("key-ratelimit", merchant, hashedKey, "ff_live_", "Default Key", true, Instant.now().plusSeconds(3600));
        apiKeyRepository.save(apiKey);

        // 2. Stub RateLimiterService to block
        when(rateLimiterService.checkLimit(eq(merchant.getId()), anyInt(), anyLong()))
            .thenReturn(new RateLimitResult(false, 42)); // Wait 42 seconds

        // 3. Make HTTP request
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-API-KEY", rawKey);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<Map> response = restTemplate.exchange(
            "http://localhost:" + port + "/api/v1/wallets/student_007@college.edu",
            HttpMethod.GET,
            entity,
            Map.class
        );

        // 4. Assert responses
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("42");

        Map<?, ?> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("title").toString()).contains("Rate Limit Exceeded");
        assertThat(body.get("retry_after_seconds")).isEqualTo(42);
    }
}
