package com.finpilot.transactions.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transaction_categories")
public class TransactionCategoryEntity {
    @Id private UUID id;
    @Column(name = "user_id") private UUID userId;
    @Column(nullable = false, length = 60) private String name;
    @Column(nullable = false, length = 10) private String type;
    @Column(nullable = false, length = 20) private String color;
    @Column(nullable = false, length = 40) private String icon;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected TransactionCategoryEntity() {}
    public TransactionCategoryEntity(UUID userId, String name, String type, String color, String icon) {
        this.id = UUID.randomUUID(); this.userId = userId; this.name = name.trim();
        this.type = type; this.color = color; this.icon = icon; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getColor() { return color; }
    public String getIcon() { return icon; }
}
