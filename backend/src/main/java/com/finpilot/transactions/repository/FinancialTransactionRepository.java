package com.finpilot.transactions.repository;

import com.finpilot.transactions.entity.FinancialTransactionEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinancialTransactionRepository extends JpaRepository<FinancialTransactionEntity, UUID> {
    List<FinancialTransactionEntity> findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescCreatedAtDesc(UUID userId, LocalDate from, LocalDate to);
    Optional<FinancialTransactionEntity> findByIdAndUserId(UUID id, UUID userId);
    List<FinancialTransactionEntity> findByUserIdOrderByTransactionDateDescCreatedAtDesc(UUID userId);
}
