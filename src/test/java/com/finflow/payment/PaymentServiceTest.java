package com.finflow.payment;

import com.finflow.exception.IdempotencyConflictException;
import com.finflow.exception.InvalidRequestException;
import com.finflow.merchant.entity.Merchant;
import com.finflow.messaging.EventPublisher;
import com.finflow.payment.dto.PaymentInitiateRequest;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventRepository paymentEventRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private com.finflow.common.MetricsService metricsService;

    @InjectMocks
    private PaymentService paymentService;

    private Merchant merchant;

    @BeforeEach
    public void setUp() {
        merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", BigDecimal.ZERO);
    }

    @Test
    public void testCreatePayment_Wallet_MissingCustomerRef() {
        PaymentInitiateRequest request = new PaymentInitiateRequest(
            new BigDecimal("10.00"),
            "INR",
            Payment.PaymentMethod.WALLET,
            null, // customerRef is null
            "idemp-1"
        );

        when(idempotencyService.acquireLock(any(), any()))
            .thenReturn(IdempotencyService.IdempotencyResult.newRequest("mock-token"));

        assertThatThrownBy(() -> paymentService.createPayment(merchant, request, null))
            .isInstanceOf(InvalidRequestException.class)
            .hasMessageContaining("customer_ref is required");

        verify(idempotencyService, times(1)).releaseLock(eq("merchant-1"), eq("idemp-1"), eq("mock-token"));
    }

    @Test
    public void testCreatePayment_IdempotencyConflict() {
        PaymentInitiateRequest request = new PaymentInitiateRequest(
            new BigDecimal("10.00"),
            "INR",
            Payment.PaymentMethod.GATEWAY,
            null,
            "idemp-1"
        );

        when(idempotencyService.acquireLock("merchant-1", "idemp-1"))
            .thenReturn(IdempotencyService.IdempotencyResult.inProgress());

        assertThatThrownBy(() -> paymentService.createPayment(merchant, request, null))
            .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    public void testCreatePayment_IdempotencyDuplicate_Completed() {
        PaymentInitiateRequest request = new PaymentInitiateRequest(
            new BigDecimal("10.00"),
            "INR",
            Payment.PaymentMethod.GATEWAY,
            null,
            "idemp-1"
        );

        Payment existingPayment = new Payment("payment-1", merchant, new BigDecimal("10.00"), "INR", 
            Payment.PaymentStatus.SETTLED, Payment.PaymentMethod.GATEWAY, null, "idemp-1");

        when(idempotencyService.acquireLock("merchant-1", "idemp-1"))
            .thenReturn(IdempotencyService.IdempotencyResult.duplicateCompleted("payment-1"));
        when(paymentRepository.findById("payment-1"))
            .thenReturn(Optional.of(existingPayment));

        Payment result = paymentService.createPayment(merchant, request, null);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("payment-1");
        verify(paymentRepository, never()).save(any());
    }

    @Test
    public void testCreatePayment_NewRequest_Wallet_Success() {
        PaymentInitiateRequest request = new PaymentInitiateRequest(
            new BigDecimal("10.00"),
            "INR",
            Payment.PaymentMethod.WALLET,
            "customer-1",
            "idemp-1"
        );

        Wallet wallet = new Wallet("wallet-1", merchant, "customer-1", new BigDecimal("50.00"));

        when(idempotencyService.acquireLock("merchant-1", "idemp-1"))
            .thenReturn(IdempotencyService.IdempotencyResult.newRequest("mock-token"));
        when(walletRepository.findByMerchantIdAndCustomerRef("merchant-1", "customer-1"))
            .thenReturn(Optional.of(wallet));
        when(paymentRepository.saveAndFlush(any(Payment.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.createPayment(merchant, request, null);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(Payment.PaymentStatus.PENDING);
        assertThat(result.getWallet().getId()).isEqualTo("wallet-1");

        verify(eventPublisher, times(1)).publishPaymentCreated(any());
        verify(idempotencyService, times(1)).updateLock(eq("merchant-1"), eq("idemp-1"), any(), eq("mock-token"));
    }
}
