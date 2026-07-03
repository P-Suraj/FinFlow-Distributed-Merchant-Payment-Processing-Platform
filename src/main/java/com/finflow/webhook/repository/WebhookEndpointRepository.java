package com.finflow.webhook.repository;

import com.finflow.webhook.entity.WebhookEndpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, String> {
    List<WebhookEndpoint> findByMerchantIdAndActive(String merchantId, boolean active);
    List<WebhookEndpoint> findByMerchantId(String merchantId);
    long countByMerchantId(String merchantId);
}
