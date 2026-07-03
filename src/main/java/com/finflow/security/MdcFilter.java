package com.finflow.security;

import com.finflow.merchant.entity.Merchant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

public class MdcFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // Extract or generate Trace ID and Request ID
        String traceId = request.getHeader("X-Trace-Id");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString();
        }

        String requestId = request.getHeader("X-Request-Id");
        if (requestId == null || requestId.isBlank()) {
            requestId = UUID.randomUUID().toString();
        }

        String correlationId = request.getHeader("X-Correlation-Id");
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        MDC.put("traceId", traceId);
        MDC.put("requestId", requestId);
        MDC.put("correlationId", correlationId);

        // Put merchant ID in MDC if already authenticated (or it will be updated by filter chain)
        updateMerchantMdc();

        // Inject trace headers into response for client traceability
        response.setHeader("X-Trace-Id", traceId);
        response.setHeader("X-Request-Id", requestId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Clear context to prevent leakage on thread reuse
            MDC.clear();
        }
    }

    private void updateMerchantMdc() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof ApiKeyAuthenticationToken && auth.isAuthenticated()) {
            Merchant merchant = ((ApiKeyAuthenticationToken) auth).getPrincipal();
            MDC.put("merchantId", merchant.getId());
        }
    }
}
