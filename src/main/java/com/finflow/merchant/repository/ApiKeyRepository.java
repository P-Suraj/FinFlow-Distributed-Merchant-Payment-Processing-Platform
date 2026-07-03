package com.finflow.merchant.repository;

import com.finflow.merchant.entity.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, String> {
    Optional<ApiKey> findByHashedKey(String hashedKey);
    List<ApiKey> findByMerchantId(String merchantId);
}
