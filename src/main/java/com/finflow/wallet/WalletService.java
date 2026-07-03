package com.finflow.wallet;

import com.finflow.exception.ResourceNotFoundException;
import com.finflow.ledger.entity.LedgerEntry;
import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.entity.Merchant;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.entity.PaymentEvent;
import com.finflow.payment.repository.PaymentEventRepository;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.entity.PlatformAccount;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.PlatformAccountRepository;
import com.finflow.wallet.repository.WalletRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Service to handle customer stored-value wallets operations.
 *
 * DESIGN DECISION: Pessimistic locking is chosen over optimistic locking because under high
 * concurrent wallet usage, optimistic locking version check conflicts would lead to a high volume of
 * transaction rollbacks, preventing successful top-ups and deductions. Pessimistic locking serialized
 * at the DB row level guarantees that concurrent balance changes execute reliably.
 *
 * LOCK ORDERING POLICY (to prevent deadlocks):
 * 1. Entity Type Priority: PlatformAccount (Priority 1) -> Wallet (Priority 2) -> Merchant (Priority 3).
 * 2. Primary Key ID Priority: Sorted alphabetically when locking multiple entities of the same type.
 */
@Service
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);

    private final WalletRepository walletRepository;
    private final PlatformAccountRepository platformAccountRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public WalletService(WalletRepository walletRepository,
                         PlatformAccountRepository platformAccountRepository,
                         PaymentRepository paymentRepository,
                         PaymentEventRepository paymentEventRepository,
                         LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.platformAccountRepository = platformAccountRepository;
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    public Wallet getOrCreateWallet(Merchant merchant, String customerRef) {
        Optional<Wallet> walletOpt = walletRepository.findByMerchantIdAndCustomerRef(merchant.getId(), customerRef);
        if (walletOpt.isPresent()) {
            return walletOpt.get();
        }

        try {
            Wallet newWallet = new Wallet(
                UUID.randomUUID().toString(),
                merchant,
                customerRef,
                new BigDecimal("0.0000")
            );
            return walletRepository.saveAndFlush(newWallet);
        } catch (DataIntegrityViolationException e) {
            // Concurrent request created the wallet first, fetch it
            return walletRepository.findByMerchantIdAndCustomerRef(merchant.getId(), customerRef)
                .orElseThrow(() -> new IllegalStateException("Failed to retrieve wallet after collision", e));
        }
    }

    @Transactional(readOnly = true)
    public Wallet getWallet(Merchant merchant, String customerRef) {
        return walletRepository.findByMerchantIdAndCustomerRef(merchant.getId(), customerRef)
            .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for customer_ref: " + customerRef));
    }

    @Transactional
    public Wallet topUpWallet(Merchant merchant, String customerRef, BigDecimal amount, String currency) {
        log.info("Processing top-up for merchant: {}, customer: {}, amount: {}", merchant.getId(), customerRef, amount);

        // Ensure wallet exists
        Wallet wallet = getOrCreateWallet(merchant, customerRef);

        // Lock Platform account and Wallet to prevent deadlocks (consistent order: platform first)
        PlatformAccount platformAccount = platformAccountRepository.findByIdForUpdate("SETTLEMENT_SUSPENSE")
            .orElseThrow(() -> new IllegalStateException("Settlement Suspense platform account not initialized"));

        Wallet lockedWallet = walletRepository.findByIdForUpdate(wallet.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        // Adjust Balances
        platformAccount.setBalance(platformAccount.getBalance().add(amount));
        lockedWallet.setPreFundedBalance(lockedWallet.getPreFundedBalance().add(amount));

        // Create Payment record for the top-up
        Payment payment = new Payment(
            UUID.randomUUID().toString(),
            merchant,
            amount,
            currency,
            Payment.PaymentStatus.SETTLED,
            Payment.PaymentMethod.GATEWAY,
            lockedWallet,
            "topup_" + UUID.randomUUID()
        );

        paymentRepository.save(payment);

        // Create Payment Audit Event
        PaymentEvent event = new PaymentEvent(
            UUID.randomUUID().toString(),
            payment,
            null,
            Payment.PaymentStatus.SETTLED,
            "Wallet top-up processed successfully"
        );
        paymentEventRepository.save(event);

        // Create Ledger entries: DEBIT platform_settlement, CREDIT wallet.balance
        LedgerEntry debitEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.PLATFORM,
            platformAccount.getId(),
            amount,
            BigDecimal.ZERO
        );

        LedgerEntry creditEntry = new LedgerEntry(
            UUID.randomUUID().toString(),
            payment,
            LedgerEntry.AccountType.WALLET,
            lockedWallet.getId(),
            BigDecimal.ZERO,
            amount
        );

        ledgerEntryRepository.save(debitEntry);
        ledgerEntryRepository.save(creditEntry);

        // Save entities
        platformAccountRepository.save(platformAccount);
        return walletRepository.save(lockedWallet);
    }
}
