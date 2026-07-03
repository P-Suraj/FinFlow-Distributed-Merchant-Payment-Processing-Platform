package com.finflow.settlement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.common.MetricsService;
import com.finflow.ledger.entity.LedgerEntry;
import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.messaging.EventPublisher;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.entity.PaymentEvent;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.PlatformAccount;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.PlatformAccountRepository;
import com.finflow.wallet.repository.WalletRepository;
import com.finflow.webhook.entity.WebhookDelivery;
import com.finflow.webhook.entity.WebhookEndpoint;
import com.finflow.webhook.repository.WebhookDeliveryRepository;
import com.finflow.webhook.repository.WebhookEndpointRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service to handle async payment settlements.
 *
 * DESIGN DECISION: Pessimistic locking is chosen over optimistic locking because of the hot-spot
 * nature of Merchant receivable balances and internal Platform accounts. If optimistic locking
 * was used, high concurrent payment volume for a single merchant would result in frequent
 * OptimisticLockingFailureExceptions, requiring expensive retries and causing transaction failures.
 * Pessimistic locking locks rows at the database level, ensuring high-concurrency reliability.
 *
 * LOCK ORDERING POLICY (to prevent deadlocks):
 * 1. Entity Type Priority: PlatformAccount (Priority 1) -> Wallet (Priority 2) -> Merchant (Priority 3).
 * 2. Primary Key ID Priority: Sorted alphabetically when locking multiple entities of the same type.
 */
@Service
public class SettlementService {

    private static final Logger log = LoggerFactory.getLogger(SettlementService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final WalletRepository walletRepository;
    private final MerchantRepository merchantRepository;
    private final PlatformAccountRepository platformAccountRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final WebhookEndpointRepository webhookEndpointRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final EventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final MetricsService metricsService;

    public SettlementService(PaymentRepository paymentRepository,
                             PaymentEventRepository paymentEventRepository,
                             WalletRepository walletRepository,
                             MerchantRepository merchantRepository,
                             PlatformAccountRepository platformAccountRepository,
                             LedgerEntryRepository ledgerEntryRepository,
                             WebhookEndpointRepository webhookEndpointRepository,
                             WebhookDeliveryRepository webhookDeliveryRepository,
                             EventPublisher eventPublisher,
                             ObjectMapper objectMapper,
                             MetricsService metricsService) {
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.walletRepository = walletRepository;
        this.merchantRepository = merchantRepository;
        this.platformAccountRepository = platformAccountRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.webhookEndpointRepository = webhookEndpointRepository;
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.eventPublisher = eventPublisher;
        this.objectMapper = objectMapper;
        this.metricsService = metricsService;
    }

    @Transactional
    public void processSettlement(String paymentId) {
        log.info("Processing settlement for paymentId: {}", paymentId);
        long startTime = System.currentTimeMillis();

        // Lock payment row to check state (Payment is Locked first to define the workflow transaction boundary)
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
            .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));

        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            log.info("Payment {} is already in status {}. Skipping settlement.", paymentId, payment.getStatus());
            return;
        }

        try {
            if (payment.getPaymentMethod() == Payment.PaymentMethod.WALLET) {
                settleWalletPayment(payment);
            } else {
                settleGatewayPayment(payment);
            }
            metricsService.incrementSettlementSuccess();
        } catch (Exception e) {
            log.error("Failed to settle payment {}. Transitioning to FAILED.", paymentId, e);
            failPayment(payment, e.getMessage());
            metricsService.incrementSettlementFailure();
            throw e;
        } finally {
            metricsService.recordSettlementDuration(System.currentTimeMillis() - startTime);
        }

        createAndQueueWebhooks(payment);
    }

    private void settleWalletPayment(Payment payment) {
        Wallet wallet = payment.getWallet();
        if (wallet == null) {
            throw new IllegalStateException("Wallet is missing for WALLET payment");
        }

        // Lock acquisition follows lock ordering rules: Wallet (Priority 2) -> Merchant (Priority 3)
        Wallet lockedWallet = walletRepository.findByIdForUpdate(wallet.getId())
            .orElseThrow(() -> new IllegalStateException("Wallet not found: " + wallet.getId()));

        if (lockedWallet.getPreFundedBalance().compareTo(payment.getAmount()) < 0) {
            throw new IllegalStateException("Insufficient wallet balance: " + lockedWallet.getPreFundedBalance());
        }

        Merchant merchant = merchantRepository.findByIdForUpdate(payment.getMerchant().getId())
            .orElseThrow(() -> new IllegalStateException("Merchant not found: " + payment.getMerchant().getId()));

        // Adjust Balances
        lockedWallet.setPreFundedBalance(lockedWallet.getPreFundedBalance().subtract(payment.getAmount()));
        merchant.setReceivableBalance(merchant.getReceivableBalance().add(payment.getAmount()));

        // Record Ledger Entries
        LedgerEntry debitEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.WALLET,
            lockedWallet.getId(),
            payment.getAmount(),
            BigDecimal.ZERO
        );

        LedgerEntry creditEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.MERCHANT,
            merchant.getId(),
            BigDecimal.ZERO,
            payment.getAmount()
        );

        ledgerEntryRepository.save(debitEntry);
        ledgerEntryRepository.save(creditEntry);

        // Transition Status
        payment.setStatus(Payment.PaymentStatus.SETTLED);
        paymentRepository.save(payment);

        PaymentEvent event = new PaymentEvent(
            UUID.randomUUID().toString(),
            payment,
            Payment.PaymentStatus.PENDING,
            Payment.PaymentStatus.SETTLED,
            "Settled successfully via Wallet balance"
        );
        paymentEventRepository.save(event);

        walletRepository.save(lockedWallet);
        merchantRepository.save(merchant);

        // Record metrics
        metricsService.incrementPaymentSuccess();
        metricsService.incrementWalletBalanceUpdates();

        log.info("Payment {} successfully settled via wallet", payment.getId());
    }

    private void settleGatewayPayment(Payment payment) {
        // Lock acquisition follows lock ordering rules: PlatformAccount (Priority 1) -> Merchant (Priority 3)
        PlatformAccount platformAccount = platformAccountRepository.findByIdForUpdate("SETTLEMENT_SUSPENSE")
            .orElseThrow(() -> new IllegalStateException("Platform account SETTLEMENT_SUSPENSE not found"));

        Merchant merchant = merchantRepository.findByIdForUpdate(payment.getMerchant().getId())
            .orElseThrow(() -> new IllegalStateException("Merchant not found: " + payment.getMerchant().getId()));

        // Adjust Balances
        platformAccount.setBalance(platformAccount.getBalance().add(payment.getAmount()));
        merchant.setReceivableBalance(merchant.getReceivableBalance().add(payment.getAmount()));

        // Record Ledger Entries
        LedgerEntry debitEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.PLATFORM,
            platformAccount.getId(),
            payment.getAmount(),
            BigDecimal.ZERO
        );

        LedgerEntry creditEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.MERCHANT,
            merchant.getId(),
            BigDecimal.ZERO,
            payment.getAmount()
        );

        ledgerEntryRepository.save(debitEntry);
        ledgerEntryRepository.save(creditEntry);

        // Transition Status
        payment.setStatus(Payment.PaymentStatus.SETTLED);
        paymentRepository.save(payment);

        PaymentEvent event = new PaymentEvent(
            UUID.randomUUID().toString(),
            payment,
            Payment.PaymentStatus.PENDING,
            Payment.PaymentStatus.SETTLED,
            "Settled successfully via External Gateway"
        );
        paymentEventRepository.save(event);

        platformAccountRepository.save(platformAccount);
        merchantRepository.save(merchant);

        // Record metrics
        metricsService.incrementPaymentSuccess();

        log.info("Payment {} successfully settled via external gateway", payment.getId());
    }

    private void failPayment(Payment payment, String reason) {
        payment.setStatus(Payment.PaymentStatus.FAILED);
        paymentRepository.save(payment);

        PaymentEvent event = new PaymentEvent(
            UUID.randomUUID().toString(),
            payment,
            Payment.PaymentStatus.PENDING,
            Payment.PaymentStatus.FAILED,
            reason
        );
        paymentEventRepository.save(event);

        metricsService.incrementPaymentFailed();
    }

    private void createAndQueueWebhooks(Payment payment) {
        List<WebhookEndpoint> endpoints = webhookEndpointRepository.findByMerchantIdAndActive(payment.getMerchant().getId(), true);
        if (endpoints.isEmpty()) {
            log.info("No active webhook endpoints configured for merchant {}", payment.getMerchant().getId());
            return;
        }

        String eventType = payment.getStatus() == Payment.PaymentStatus.SETTLED ? "payment.settled" : "payment.failed";
        
        try {
            Map<String, Object> payloadMap = Map.of(
                "event", eventType,
                "data", Map.of(
                    "id", payment.getId(),
                    "amount", payment.getAmount().toString(),
                    "currency", payment.getCurrency(),
                    "status", payment.getStatus().name(),
                    "payment_method", payment.getPaymentMethod().name(),
                    "idempotency_key", payment.getIdempotencyKey() != null ? payment.getIdempotencyKey() : "",
                    "created_at", payment.getCreatedAt().toString()
                )
            );
            String payloadJson = objectMapper.writeValueAsString(payloadMap);

            for (WebhookEndpoint endpoint : endpoints) {
                WebhookDelivery delivery = new WebhookDelivery(
                    UUID.randomUUID().toString(),
                    endpoint,
                    payment,
                    eventType,
                    payloadJson,
                    WebhookDelivery.WebhookDeliveryStatus.PENDING
                );
                
                webhookDeliveryRepository.save(delivery);
                eventPublisher.publishWebhookDelivery(delivery.getId());
            }
        } catch (Exception e) {
            log.error("Failed to generate webhook payloads for payment {}", payment.getId(), e);
        }
    }
}
