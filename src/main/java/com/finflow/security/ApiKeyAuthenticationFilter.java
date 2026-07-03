package com.finflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.merchant.entity.ApiKey;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.util.CryptoUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final ApiKeyRepository apiKeyRepository;
    private final ObjectMapper objectMapper;

    public ApiKeyAuthenticationFilter(ApiKeyRepository apiKeyRepository, ObjectMapper objectMapper) {
        this.apiKeyRepository = apiKeyRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // Skip auth for Swagger / OpenAPI / Actuator public endpoints and merchant onboarding
        if (path.startsWith("/swagger-ui") || path.startsWith("/v3/api-docs") || path.startsWith("/actuator/health") ||
            (path.equals("/api/v1/merchants") && request.getMethod().equalsIgnoreCase("POST"))) {
            filterChain.doFilter(request, response);
            return;
        }

        String apiKeyHeader = request.getHeader("X-API-KEY");

        if (apiKeyHeader == null || apiKeyHeader.isBlank()) {
            writeUnauthorizedResponse(response, "Missing X-API-KEY request header");
            return;
        }

        String hashedKey = CryptoUtil.hashSha256(apiKeyHeader);
        Optional<ApiKey> apiKeyOpt = apiKeyRepository.findByHashedKey(hashedKey);

        if (apiKeyOpt.isEmpty()) {
            writeUnauthorizedResponse(response, "Invalid X-API-KEY");
            return;
        }

        ApiKey apiKey = apiKeyOpt.get();

        if (!apiKey.isActive()) {
            writeUnauthorizedResponse(response, "Revoked API Key");
            return;
        }

        if (apiKey.getExpiresAt() != null && apiKey.getExpiresAt().isBefore(Instant.now())) {
            writeUnauthorizedResponse(response, "Expired API Key");
            return;
        }

        // Set authentication in security context
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_MERCHANT");
        ApiKeyAuthenticationToken auth = new ApiKeyAuthenticationToken(
            apiKey.getMerchant(),
            apiKeyHeader,
            List.of(authority)
        );

        SecurityContextHolder.getContext().setAuthentication(auth);
        org.slf4j.MDC.put("merchantId", apiKey.getMerchant().getId());
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorizedResponse(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, message);
        problemDetail.setTitle("Unauthorized Access");
        problemDetail.setType(URI.create("https://finflow.com/errors/unauthorized"));
        problemDetail.setProperty("timestamp", Instant.now());

        response.getWriter().write(objectMapper.writeValueAsString(problemDetail));
    }
}
