package com.finpilot.transactions.repository;

import com.finpilot.transactions.entity.TransactionCategoryEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionCategoryRepository extends JpaRepository<TransactionCategoryEntity, UUID> {
    Optional<TransactionCategoryEntity> findByIdAndType(UUID id, String type);
    boolean existsByNameIgnoreCaseAndTypeAndUserId(String name, String type, UUID userId);
}
