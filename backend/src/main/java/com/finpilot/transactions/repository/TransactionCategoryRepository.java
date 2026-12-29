package com.finpilot.transactions.repository;

import com.finpilot.transactions.entity.TransactionCategoryEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionCategoryRepository extends JpaRepository<TransactionCategoryEntity, UUID> {
    List<TransactionCategoryEntity> findByTypeAndUserIdIsNullOrTypeAndUserIdOrderByNameAsc(String globalType, UUID ignored, String userType, UUID userId);
    Optional<TransactionCategoryEntity> findByIdAndType(UUID id, String type);
    boolean existsByNameIgnoreCaseAndTypeAndUserId(String name, String type, UUID userId);
}
