package com.finflow.webhook.repository;

import com.finflow.webhook.entity.WebhookDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, String> {

    List<WebhookDelivery> findByStatusAndNextAttemptAtBefore(
        WebhookDelivery.WebhookDeliveryStatus status, 
        Instant time
    );

    List<WebhookDelivery> findByPaymentId(String paymentId);
}
