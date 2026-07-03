package com.finflow.wallet;

import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.entity.Merchant;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.PlatformAccount;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.PlatformAccountRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WalletServiceTest {

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private PlatformAccountRepository platformAccountRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventRepository paymentEventRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    private WalletService walletService;

    private Merchant merchant;

    @BeforeEach
    public void setUp() {
        merchant = new Merchant("merchant-1", "Test Merchant", "test@merchant.com", BigDecimal.ZERO);
    }

    @Test
    public void testGetOrCreateWallet_Existing() {
        Wallet wallet = new Wallet("wallet-1", merchant, "customer-1", BigDecimal.ZERO);
        
        when(walletRepository.findByMerchantIdAndCustomerRef("merchant-1", "customer-1"))
            .thenReturn(Optional.of(wallet));

        Wallet result = walletService.getOrCreateWallet(merchant, "customer-1");

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo("wallet-1");
        verify(walletRepository, never()).saveAndFlush(any());
    }

    @Test
    public void testGetOrCreateWallet_New() {
        when(walletRepository.findByMerchantIdAndCustomerRef("merchant-1", "customer-1"))
            .thenReturn(Optional.empty());
        when(walletRepository.saveAndFlush(any(Wallet.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        Wallet result = walletService.getOrCreateWallet(merchant, "customer-1");

        assertThat(result).isNotNull();
        assertThat(result.getCustomerRef()).isEqualTo("customer-1");
        assertThat(result.getPreFundedBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(walletRepository, times(1)).saveAndFlush(any(Wallet.class));
    }

    @Test
    public void testTopUpWallet_Success() {
        Wallet wallet = new Wallet("wallet-1", merchant, "customer-1", new BigDecimal("10.0000"));
        PlatformAccount platformAccount = new PlatformAccount("SETTLEMENT_SUSPENSE", "Suspense", new BigDecimal("50.0000"));

        when(walletRepository.findByMerchantIdAndCustomerRef("merchant-1", "customer-1"))
            .thenReturn(Optional.of(wallet));
        when(platformAccountRepository.findByIdForUpdate("SETTLEMENT_SUSPENSE"))
            .thenReturn(Optional.of(platformAccount));
        when(walletRepository.findByIdForUpdate("wallet-1"))
            .thenReturn(Optional.of(wallet));
        
        when(walletRepository.save(any(Wallet.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Wallet updatedWallet = walletService.topUpWallet(merchant, "customer-1", new BigDecimal("25.0000"), "INR");

        assertThat(updatedWallet.getPreFundedBalance()).isEqualByComparingTo("35.0000");
        assertThat(platformAccount.getBalance()).isEqualByComparingTo("75.0000");

        verify(paymentRepository, times(1)).save(any());
        verify(paymentEventRepository, times(1)).save(any());
        verify(ledgerEntryRepository, times(2)).save(any());
    }
}
