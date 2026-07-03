package com.finflow.common;

import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.repository.MerchantRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class MetricsService {

    private final MeterRegistry registry;

    // Pre-registered Counters
    private final Counter paymentCreatedCounter;
    private final Counter paymentSuccessCounter;
    private final Counter paymentFailedCounter;
    private final Counter settlementSuccessCounter;
    private final Counter settlementFailureCounter;
    private final Counter webhookSuccessCounter;
    private final Counter webhookFailureCounter;
    private final Counter webhookRetryCounter;
    private final Counter rateLimitHitsCounter;
    private final Counter idempotencyHitsCounter;
    private final Counter walletBalanceUpdatesCounter;

    public MetricsService(MeterRegistry registry,
                          LedgerEntryRepository ledgerEntryRepository,
                          MerchantRepository merchantRepository,
                          RabbitAdmin rabbitAdmin) {
        this.registry = registry;

        // Counters
        this.paymentCreatedCounter = registry.counter("payment_created_total");
        this.paymentSuccessCounter = registry.counter("payment_success_total");
        this.paymentFailedCounter = registry.counter("payment_failed_total");
        this.settlementSuccessCounter = registry.counter("settlement_success_total");
        this.settlementFailureCounter = registry.counter("settlement_failure_total");
        this.webhookSuccessCounter = registry.counter("webhook_success_total");
        this.webhookFailureCounter = registry.counter("webhook_failure_total");
        this.webhookRetryCounter = registry.counter("webhook_retry_total");
        this.rateLimitHitsCounter = registry.counter("rate_limit_hits_total");
        this.idempotencyHitsCounter = registry.counter("idempotency_hits_total");
        this.walletBalanceUpdatesCounter = registry.counter("wallet_balance_updates_total");

        // Dynamic Gauges
        registry.gauge("ledger_imbalance_total", ledgerEntryRepository, 
            repo -> repo.getReconciliationBalance().abs().doubleValue());
            
        registry.gauge("active_merchants", merchantRepository, 
            repo -> (double) repo.count());
            
        registry.gauge("ledger_entries_total", ledgerEntryRepository,
            repo -> (double) repo.count());

        // RabbitMQ queue metrics using RabbitAdmin
        registry.gauge("rabbitmq_queue_depth", rabbitAdmin,
            admin -> {
                try {
                    var props = admin.getQueueProperties("payment.created.queue");
                    return props != null ? ((Number) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT)).doubleValue() : 0.0;
                } catch (Exception e) {
                    return 0.0;
                }
            });

        registry.gauge("rabbitmq_dlq_depth", rabbitAdmin,
            admin -> {
                try {
                    var props = admin.getQueueProperties("payment.settlement.dlq");
                    return props != null ? ((Number) props.get(RabbitAdmin.QUEUE_MESSAGE_COUNT)).doubleValue() : 0.0;
                } catch (Exception e) {
                    return 0.0;
                }
            });
    }

    public void incrementPaymentCreated() {
        paymentCreatedCounter.increment();
    }

    public void incrementPaymentSuccess() {
        paymentSuccessCounter.increment();
    }

    public void incrementPaymentFailed() {
        paymentFailedCounter.increment();
    }

    public void incrementSettlementSuccess() {
        settlementSuccessCounter.increment();
    }

    public void incrementSettlementFailure() {
        settlementFailureCounter.increment();
    }

    public void recordSettlementDuration(long durationMs) {
        Timer.builder("settlement_duration")
             .description("Duration of payment settlements")
             .register(registry)
             .record(durationMs, TimeUnit.MILLISECONDS);
    }

    public void incrementWebhookSuccess() {
        webhookSuccessCounter.increment();
    }

    public void incrementWebhookFailure() {
        webhookFailureCounter.increment();
    }

    public void incrementWebhookRetry() {
        webhookRetryCounter.increment();
    }

    public void incrementRateLimitHits() {
        rateLimitHitsCounter.increment();
    }

    public void incrementIdempotencyHits() {
        idempotencyHitsCounter.increment();
    }

    public void incrementWalletBalanceUpdates() {
        walletBalanceUpdatesCounter.increment();
    }
}
