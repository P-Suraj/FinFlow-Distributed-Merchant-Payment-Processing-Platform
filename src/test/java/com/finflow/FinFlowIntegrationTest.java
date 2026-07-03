package com.finflow;

import com.finflow.ledger.repository.LedgerEntryRepository;
import com.finflow.merchant.dto.MerchantRegistrationRequest;
import com.finflow.merchant.dto.MerchantRegistrationResponse;
import com.finflow.merchant.entity.Merchant;
import com.finflow.merchant.repository.MerchantRepository;
import com.finflow.payment.dto.PaymentInitiateRequest;
import com.finflow.payment.dto.PaymentResponse;
import com.finflow.payment.entity.Payment;
import com.finflow.payment.repository.PaymentRepository;
import com.finflow.wallet.dto.WalletResponse;
import com.finflow.wallet.dto.WalletTopUpRequest;
import com.finflow.wallet.entity.Wallet;
import com.finflow.wallet.repository.WalletRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

public class FinFlowIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Test
    public void testEndToEndPaymentLifecycle() {
        String baseUrl = "http://localhost:" + port;

        // 1. Register Merchant
        MerchantRegistrationRequest registerReq = new MerchantRegistrationRequest(
            "AutoPrint",
            "billing@autoprint.com"
        );
        
        ResponseEntity<MerchantRegistrationResponse> registerRes = restTemplate.postForEntity(
            baseUrl + "/api/v1/merchants",
            registerReq,
            MerchantRegistrationResponse.class
        );

        assertThat(registerRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        MerchantRegistrationResponse merchantDto = registerRes.getBody();
        assertThat(merchantDto).isNotNull();
        assertThat(merchantDto.apiKey()).isNotBlank();
        
        String apiKey = merchantDto.apiKey();
        String merchantId = merchantDto.id();

        // Setup Headers for Authenticated calls
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-API-KEY", apiKey);
        headers.setContentType(MediaType.APPLICATION_JSON);

        // 2. Pre-fund Customer Wallet (Top-up)
        WalletTopUpRequest topUpReq = new WalletTopUpRequest(
            "student_007@college.edu",
            new BigDecimal("100.0000"),
            "INR"
        );
        
        HttpEntity<WalletTopUpRequest> topUpEntity = new HttpEntity<>(topUpReq, headers);
        ResponseEntity<WalletResponse> topUpRes = restTemplate.postForEntity(
            baseUrl + "/api/v1/wallets/topup",
            topUpEntity,
            WalletResponse.class
        );

        assertThat(topUpRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        WalletResponse walletDto = topUpRes.getBody();
        assertThat(walletDto).isNotNull();
        assertThat(walletDto.balance()).isEqualByComparingTo("100.0000");

        // 3. Query Wallet Balance
        HttpEntity<Void> getBalanceEntity = new HttpEntity<>(headers);
        ResponseEntity<WalletResponse> balanceRes = restTemplate.exchange(
            baseUrl + "/api/v1/wallets/student_007@college.edu",
            HttpMethod.GET,
            getBalanceEntity,
            WalletResponse.class
        );
        assertThat(balanceRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(balanceRes.getBody().balance()).isEqualByComparingTo("100.0000");

        // 4. Create Payment via Wallet
        String idempotencyKey = UUID.randomUUID().toString();
        PaymentInitiateRequest paymentReq = new PaymentInitiateRequest(
            new BigDecimal("35.5000"),
            "INR",
            Payment.PaymentMethod.WALLET,
            "student_007@college.edu",
            idempotencyKey
        );

        HttpEntity<PaymentInitiateRequest> paymentEntity = new HttpEntity<>(paymentReq, headers);
        ResponseEntity<PaymentResponse> paymentInitRes = restTemplate.postForEntity(
            baseUrl + "/api/v1/payments",
            paymentEntity,
            PaymentResponse.class
        );

        assertThat(paymentInitRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        PaymentResponse initDto = paymentInitRes.getBody();
        assertThat(initDto).isNotNull();
        assertThat(initDto.status()).isEqualTo(Payment.PaymentStatus.PENDING);
        String paymentId = initDto.id();

        // 5. Wait for Settlement Worker (RabbitMQ Queue consumption)
        await().atMost(5, TimeUnit.SECONDS).untilAsserted(() -> {
            Payment p = paymentRepository.findById(paymentId).orElse(null);
            assertThat(p).isNotNull();
            assertThat(p.getStatus()).isEqualTo(Payment.PaymentStatus.SETTLED);
        });

        // 6. Verify Wallet balance deduction (100.00 - 35.50 = 64.50)
        Wallet updatedWallet = walletRepository.findByMerchantIdAndCustomerRef(merchantId, "student_007@college.edu").orElseThrow();
        assertThat(updatedWallet.getPreFundedBalance()).isEqualByComparingTo("64.5000");

        // 7. Verify Merchant receivable balance increment
        Merchant updatedMerchant = merchantRepository.findById(merchantId).orElseThrow();
        assertThat(updatedMerchant.getReceivableBalance()).isEqualByComparingTo("35.5000");

        // 8. Idempotency Check: Fire duplicate payment request
        headers.set("Idempotency-Key", idempotencyKey);
        HttpEntity<PaymentInitiateRequest> duplicateEntity = new HttpEntity<>(paymentReq, headers);
        ResponseEntity<PaymentResponse> duplicateRes = restTemplate.postForEntity(
            baseUrl + "/api/v1/payments",
            duplicateEntity,
            PaymentResponse.class
        );
        assertThat(duplicateRes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(duplicateRes.getBody().id()).isEqualTo(paymentId);

        // 9. Reconciliation Query: Ensure double-entry ledger matches perfectly
        BigDecimal reconcilationDiff = ledgerEntryRepository.getReconciliationBalance();
        assertThat(reconcilationDiff).isEqualByComparingTo("0.0000");
    }
}
