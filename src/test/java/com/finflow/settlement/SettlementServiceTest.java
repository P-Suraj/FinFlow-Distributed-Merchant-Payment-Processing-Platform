package com.finflow.settlement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.messaging.EventPublisher;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.PlatformAccount;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.PlatformAccountRepository;
import com.finflow.wallet.repository.WalletRepository;
import com.finflow.webhook.repository.WebhookDeliveryRepository;
import com.finflow.webhook.repository.WebhookEndpointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class SettlementServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventRepository paymentEventRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private PlatformAccountRepository platformAccountRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private WebhookEndpointRepository webhookEndpointRepository;

    @Mock
    private WebhookDeliveryRepository webhookDeliveryRepository;

    @Mock
    private EventPublisher eventPublisher;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private com.finflow.common.MetricsService metricsService;

    @InjectMocks
    private SettlementService settlementService;

    private Merchant merchant;
    private Payment payment;

    @BeforeEach
    public void setUp() {
        merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", BigDecimal.ZERO);
    }

    @Test
    public void testProcessSettlement_Wallet_Success() {
        Wallet wallet = new Wallet("wallet-1", merchant, "customer-1", new BigDecimal("50.0000"));
        payment = new Payment("payment-1", merchant, new BigDecimal("30.0000"), "INR", 
            Payment.PaymentStatus.PENDING, Payment.PaymentMethod.WALLET, wallet, "idemp-1");

        when(paymentRepository.findByIdForUpdate("payment-1"))
            .thenReturn(Optional.of(payment));
        when(walletRepository.findByIdForUpdate("wallet-1"))
            .thenReturn(Optional.of(wallet));
        when(merchantRepository.findByIdForUpdate("merchant-1"))
            .thenReturn(Optional.of(merchant));
        when(webhookEndpointRepository.findByMerchantIdAndActive("merchant-1", true))
            .thenReturn(Collections.emptyList());

        settlementService.processSettlement("payment-1");

        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.SETTLED);
        assertThat(wallet.getPreFundedBalance()).isEqualByComparingTo("20.0000");
        assertThat(merchant.getReceivableBalance()).isEqualByComparingTo("30.0000");

        verify(ledgerEntryRepository, times(2)).save(any());
        verify(paymentEventRepository, times(1)).save(any());
    }

    @Test
    public void testProcessSettlement_Wallet_InsufficientBalance() {
        Wallet wallet = new Wallet("wallet-1", merchant, "customer-1", new BigDecimal("10.0000"));
        payment = new Payment("payment-1", merchant, new BigDecimal("30.0000"), "INR", 
            Payment.PaymentStatus.PENDING, Payment.PaymentMethod.WALLET, wallet, "idemp-1");

        when(paymentRepository.findByIdForUpdate("payment-1"))
            .thenReturn(Optional.of(payment));
        when(walletRepository.findByIdForUpdate("wallet-1"))
            .thenReturn(Optional.of(wallet));

        assertThatThrownBy(() -> settlementService.processSettlement("payment-1"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Insufficient wallet balance");

        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.FAILED);
        assertThat(wallet.getPreFundedBalance()).isEqualByComparingTo("10.0000"); // Unchanged
        assertThat(merchant.getReceivableBalance()).isEqualByComparingTo("0.0000"); // Unchanged

        verify(ledgerEntryRepository, never()).save(any());
        verify(paymentEventRepository, times(1)).save(any());
    }

    @Test
    public void testProcessSettlement_Gateway_Success() {
        payment = new Payment("payment-1", merchant, new BigDecimal("30.0000"), "INR", 
            Payment.PaymentStatus.PENDING, Payment.PaymentMethod.GATEWAY, null, "idemp-1");
        PlatformAccount platformAccount = new PlatformAccount("SETTLEMENT_SUSPENSE", "Suspense", new BigDecimal("100.0000"));

        when(paymentRepository.findByIdForUpdate("payment-1"))
            .thenReturn(Optional.of(payment));
        when(platformAccountRepository.findByIdForUpdate("SETTLEMENT_SUSPENSE"))
            .thenReturn(Optional.of(platformAccount));
        when(merchantRepository.findByIdForUpdate("merchant-1"))
            .thenReturn(Optional.of(merchant));
        when(webhookEndpointRepository.findByMerchantIdAndActive("merchant-1", true))
            .thenReturn(Collections.emptyList());

        settlementService.processSettlement("payment-1");

        assertThat(payment.getStatus()).isEqualTo(Payment.PaymentStatus.SETTLED);
        assertThat(platformAccount.getBalance()).isEqualByComparingTo("130.0000");
        assertThat(merchant.getReceivableBalance()).isEqualByComparingTo("30.0000");

        verify(ledgerEntryRepository, times(2)).save(any());
        verify(paymentEventRepository, times(1)).save(any());
    }
}
