package com.finflow.webhook;

import com.finflow.merchant.entity.Merchant;
import com.finflow.util.CryptoUtil;
import com.finflow.webhook.dto.WebhookEndpointRegistrationRequest;
import com.finflow.webhook.dto.WebhookEndpointResponse;
import com.finflow.webhook.entity.WebhookEndpoint;
import com.finflow.webhook.repository.WebhookEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);
    private final WebhookEndpointRepository webhookEndpointRepository;

    public WebhookService(WebhookEndpointRepository webhookEndpointRepository) {
        this.webhookEndpointRepository = webhookEndpointRepository;
    }

    @Transactional
    public WebhookEndpointResponse registerEndpoint(Merchant merchant, WebhookEndpointRegistrationRequest request) {
        log.info("Registering webhook endpoint for merchant: {} to URL: {}", merchant.getId(), request.url());

        // Generate a whsec_ prefix secret
        String secret = "whsec_" + CryptoUtil.generateKey();
        
        WebhookEndpoint endpoint = new WebhookEndpoint(
            UUID.randomUUID().toString(),
            merchant,
            request.url(),
            secret,
            true
        );

        endpoint = webhookEndpointRepository.save(endpoint);
        return WebhookEndpointResponse.from(endpoint);
    }

    @Transactional(readOnly = true)
    public List<WebhookEndpointResponse> getEndpoints(Merchant merchant) {
        return webhookEndpointRepository.findByMerchantIdAndActive(merchant.getId(), true)
            .stream()
            .map(WebhookEndpointResponse::from)
            .collect(Collectors.toList());
    }
}
