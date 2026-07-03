package com.finflow.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.merchant.entity.Merchant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;

public class RateLimitingFilter extends OncePerRequestFilter {

    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;

    public RateLimitingFilter(RateLimiterService rateLimiterService, ObjectMapper objectMapper) {
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication instanceof ApiKeyAuthenticationToken && authentication.isAuthenticated()) {
            Merchant merchant = ((ApiKeyAuthenticationToken) authentication).getPrincipal();
            
            // Limit: 100 requests per minute
            RateLimitResult result = rateLimiterService.checkLimit(merchant.getId(), 100, 60000);
            
            if (!result.isAllowed()) {
                response.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
                writeTooManyRequestsResponse(response, "Rate limit exceeded. Maximum 100 requests per minute.", result.retryAfterSeconds());
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void writeTooManyRequestsResponse(HttpServletResponse response, String message, int retryAfterSeconds) throws IOException {
        response.setStatus(429); // Too Many Requests
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, message);
        problemDetail.setTitle("Rate Limit Exceeded");
        problemDetail.setType(URI.create("https://finflow.com/errors/rate-limit"));
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setProperty("retry_after_seconds", retryAfterSeconds);

        response.getWriter().write(objectMapper.writeValueAsString(problemDetail));
    }
}
