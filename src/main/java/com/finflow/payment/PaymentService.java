package com.finflow.payment;

import com.finflow.common.MetricsService;
import com.finflow.exception.IdempotencyConflictException;
import com.finflow.exception.InvalidRequestException;
import com.finflow.exception.ResourceNotFoundException;
import com.finflow.merchant.entity.Merchant;
import com.finflow.messaging.EventPublisher;
import com.finflow.payment.dto.PaymentInitiateRequest;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.entity.PaymentEvent;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final WalletRepository walletRepository;
    private final IdempotencyService idempotencyService;
    private final EventPublisher eventPublisher;
    private final MetricsService metricsService;

    public PaymentService(PaymentRepository paymentRepository,
                          PaymentEventRepository paymentEventRepository,
                          WalletRepository walletRepository,
                          IdempotencyService idempotencyService,
                          EventPublisher eventPublisher,
                          MetricsService metricsService) {
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.walletRepository = walletRepository;
        this.idempotencyService = idempotencyService;
        this.eventPublisher = eventPublisher;
        this.metricsService = metricsService;
    }

    public Payment createPayment(Merchant merchant, PaymentInitiateRequest request, String headerIdempotencyKey) {
        // Resolve idempotency key (header takes precedence)
        String idempotencyKey = (headerIdempotencyKey != null && !headerIdempotencyKey.isBlank()) 
            ? headerIdempotencyKey 
            : request.idempotencyKey();

        String token = null;

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            IdempotencyService.IdempotencyResult result = idempotencyService.acquireLock(merchant.getId(), idempotencyKey);
            
            if (result.isInProgress()) {
                throw new IdempotencyConflictException("A payment request with this idempotency key is already in progress");
            }

            if (!result.isNewRequest() && result.getPaymentId() != null) {
                log.info("Duplicate payment request detected for key {}. Returning cached payment.", idempotencyKey);
                metricsService.incrementIdempotencyHits();
                return paymentRepository.findById(result.getPaymentId())
                    .orElseThrow(() -> new IllegalStateException("Cached payment ID not found in database"));
            }

            token = result.getToken();
        }

        try {
            Wallet wallet = null;
            if (request.paymentMethod() == Payment.PaymentMethod.WALLET) {
                if (request.customerRef() == null || request.customerRef().isBlank()) {
                    throw new InvalidRequestException("customer_ref is required for WALLET payments");
                }
                wallet = walletRepository.findByMerchantIdAndCustomerRef(merchant.getId(), request.customerRef())
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for customer_ref: " + request.customerRef()));
            }

            Payment payment = new Payment(
                UUID.randomUUID().toString(),
                merchant,
                request.amount(),
                request.currency(),
                Payment.PaymentStatus.PENDING,
                request.paymentMethod(),
                wallet,
                idempotencyKey
            );

            Payment savedPayment = savePendingPayment(payment);

            // Increment metrics
            metricsService.incrementPaymentCreated();

            // Publish async event to RabbitMQ
            eventPublisher.publishPaymentCreated(savedPayment.getId());

            // Update idempotency cache with lock token validation
            if (idempotencyKey != null && !idempotencyKey.isBlank() && token != null) {
                idempotencyService.updateLock(merchant.getId(), idempotencyKey, savedPayment.getId(), token);
            }

            return savedPayment;
        } catch (Exception e) {
            // Clear idempotency lock with ownership token validation
            if (idempotencyKey != null && !idempotencyKey.isBlank() && token != null) {
                idempotencyService.releaseLock(merchant.getId(), idempotencyKey, token);
            }
            throw e;
        }
    }

    @Transactional
    public Payment savePendingPayment(Payment payment) {
        try {
            Payment saved = paymentRepository.saveAndFlush(payment);

            PaymentEvent event = new PaymentEvent(
                UUID.randomUUID().toString(),
                saved,
                null,
                Payment.PaymentStatus.PENDING,
                "Payment initiated"
            );
            paymentEventRepository.save(event);
            return saved;
        } catch (DataIntegrityViolationException e) {
            // Fallback DB uniqueness constraint check (concurrency edge case)
            if (payment.getIdempotencyKey() != null) {
                log.warn("Database unique constraint triggered for idempotency key. Retrieving duplicate payment.");
                metricsService.incrementIdempotencyHits();
                return paymentRepository.findByMerchantIdAndIdempotencyKey(payment.getMerchant().getId(), payment.getIdempotencyKey())
                    .orElseThrow(() -> new IllegalStateException("Failed to retrieve payment after collision", e));
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public Payment getPayment(Merchant merchant, String paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
            .orElseThrow(() -> new ResourceNotFoundException("Payment not found with ID: " + paymentId));
        
        if (!payment.getMerchant().getId().equals(merchant.getId())) {
            throw new ResourceNotFoundException("Payment not found with ID: " + paymentId);
        }
        return payment;
    }

    @Transactional(readOnly = true)
    public Page<Payment> getPayments(Merchant merchant, Pageable pageable) {
        return paymentRepository.findByMerchantId(merchant.getId(), pageable);
    }
}
