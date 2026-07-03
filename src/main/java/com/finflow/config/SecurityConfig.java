package com.finflow.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.merchant.repository.ApiKeyRepository;
import com.finflow.security.ApiKeyAuthenticationFilter;
import com.finflow.security.MdcFilter;
import com.finflow.security.RateLimiterService;
import com.finflow.security.RateLimitingFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final ApiKeyRepository apiKeyRepository;
    private final RateLimiterService rateLimiterService;
    private final ObjectMapper objectMapper;

    public SecurityConfig(ApiKeyRepository apiKeyRepository, 
                          RateLimiterService rateLimiterService, 
                          ObjectMapper objectMapper) {
        this.apiKeyRepository = apiKeyRepository;
        this.rateLimiterService = rateLimiterService;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(AbstractHttpConfigurer::disable) // In production, configure CORS properly
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/merchants").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(
                new MdcFilter(),
                UsernamePasswordAuthenticationFilter.class
            )
            .addFilterBefore(
                new ApiKeyAuthenticationFilter(apiKeyRepository, objectMapper), 
                UsernamePasswordAuthenticationFilter.class
            )
            .addFilterAfter(
                new RateLimitingFilter(rateLimiterService, objectMapper),
                ApiKeyAuthenticationFilter.class
            );

        return http.build();
    }
}
