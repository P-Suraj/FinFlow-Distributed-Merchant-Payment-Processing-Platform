package com.finflow.ledger.repository;

import com.finflow.ledger.entity.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, String> {

    List<LedgerEntry> findByPaymentId(String paymentId);

    @Query("SELECT COALESCE(SUM(le.debitAmount), 0) - COALESCE(SUM(le.creditAmount), 0) FROM LedgerEntry le")
    BigDecimal getReconciliationBalance();

    @Query("SELECT le FROM LedgerEntry le JOIN FETCH le.payment p WHERE p.merchant.id = :merchantId")
    Page<LedgerEntry> findByMerchantId(@Param("merchantId") String merchantId, Pageable pageable);

    @Query("SELECT le FROM LedgerEntry le JOIN FETCH le.payment p WHERE p.merchant.id = :merchantId AND p.id = :paymentId")
    Page<LedgerEntry> findByMerchantIdAndPaymentId(@Param("merchantId") String merchantId, @Param("paymentId") String paymentId, Pageable pageable);
}
