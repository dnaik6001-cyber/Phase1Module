package com.finpilot.transactions.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "financial_transactions")
public class FinancialTransactionEntity {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false) private TransactionCategoryEntity category;
    @Column(nullable = false, length = 10) private String type;
    @Column(nullable = false, precision = 14, scale = 2) private BigDecimal amount;
    @Column(nullable = false, length = 3) private String currency;
    @Column(nullable = false, length = 120) private String description;
    @Column(length = 120) private String merchant;
    @Column(name = "payment_method", length = 40) private String paymentMethod;
    @Column(name = "transaction_date", nullable = false) private LocalDate transactionDate;
    @Column(length = 500) private String notes;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected FinancialTransactionEntity() {}
    public FinancialTransactionEntity(UUID userId, TransactionCategoryEntity category, String type, BigDecimal amount,
            String currency, String description, String merchant, String paymentMethod, LocalDate transactionDate, String notes) {
        this.id = UUID.randomUUID(); this.userId = userId; this.category = category; this.type = type;
        this.amount = amount; this.currency = currency; this.description = description.trim();
        this.merchant = merchant; this.paymentMethod = paymentMethod; this.transactionDate = transactionDate;
        this.notes = notes; this.createdAt = Instant.now(); this.updatedAt = this.createdAt;
    }
    public void update(TransactionCategoryEntity category, String type, BigDecimal amount, String currency,
            String description, String merchant, String paymentMethod, LocalDate transactionDate, String notes) {
        this.category = category; this.type = type; this.amount = amount; this.currency = currency;
        this.description = description.trim(); this.merchant = merchant; this.paymentMethod = paymentMethod;
        this.transactionDate = transactionDate; this.notes = notes; this.updatedAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public TransactionCategoryEntity getCategory() { return category; }
    public String getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getDescription() { return description; }
    public String getMerchant() { return merchant; }
    public String getPaymentMethod() { return paymentMethod; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public String getNotes() { return notes; }
}
