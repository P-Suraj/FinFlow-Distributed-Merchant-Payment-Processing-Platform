package com.finflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.merchant.entity.ApiKey;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.util.CryptoUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ApiKeyAuthenticationFilterTest {

    @Mock
    private ApiKeyRepository apiKeyRepository;

    @Mock
    private FilterChain filterChain;

    private ApiKeyAuthenticationFilter filter;
    private ObjectMapper objectMapper;

    @BeforeEach
    public void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        filter = new ApiKeyAuthenticationFilter(apiKeyRepository, objectMapper);
        SecurityContextHolder.clearContext();
    }

    @Test
    public void testFilter_PublicEndpoints_Bypassed() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/swagger-ui/index.html");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    public void testFilter_MissingApiKey_Unauthorized() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/payments");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(401);
        
        java.util.Map<?, ?> details = objectMapper.readValue(response.getContentAsString(), java.util.Map.class);
        assertThat(details.get("detail").toString()).contains("Missing X-API-KEY");
    }

    @Test
    public void testFilter_InvalidApiKey_Unauthorized() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/payments");
        request.addHeader("X-API-KEY", "ff_live_invalid_key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        String hashedKey = CryptoUtil.hashSha256("ff_live_invalid_key");
        when(apiKeyRepository.findByHashedKey(hashedKey)).thenReturn(Optional.empty());

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(401);
        
        java.util.Map<?, ?> details = objectMapper.readValue(response.getContentAsString(), java.util.Map.class);
        assertThat(details.get("detail").toString()).contains("Invalid X-API-KEY");
    }

    @Test
    public void testFilter_ValidApiKey_Authenticated() throws ServletException, IOException {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/payments");
        request.addHeader("X-API-KEY", "ff_live_valid_key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        Merchant merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", BigDecimal.ZERO);
        String hashedKey = CryptoUtil.hashSha256("ff_live_valid_key");
        ApiKey apiKey = new ApiKey("key-1", merchant, hashedKey, "ff_live_", "Default Key", true, null);

        when(apiKeyRepository.findByHashedKey(hashedKey)).thenReturn(Optional.of(apiKey));

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain, times(1)).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(merchant);
    }
}
