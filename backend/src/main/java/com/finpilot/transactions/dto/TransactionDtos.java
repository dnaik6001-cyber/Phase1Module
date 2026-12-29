package com.finpilot.transactions.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class TransactionDtos {
    private TransactionDtos() {}
    public record CategoryRequest(@NotBlank @Size(max = 60) String name, @NotBlank @Pattern(regexp = "INCOME|EXPENSE") String type,
            @Pattern(regexp = "#[0-9A-Fa-f]{6}") String color, @Size(max = 40) String icon) {}
    public record CategoryResponse(UUID id, String name, String type, String color, String icon, boolean custom) {}
    public record TransactionRequest(@NotNull UUID categoryId, @NotBlank @Pattern(regexp = "INCOME|EXPENSE") String type,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 120) String description, @Size(max = 120) String merchant,
            @Size(max = 40) String paymentMethod, @NotNull LocalDate transactionDate, @Size(max = 500) String notes) {}
    public record TransactionResponse(UUID id, UUID categoryId, String categoryName, String categoryColor, String type,
            BigDecimal amount, String currency, String description, String merchant, String paymentMethod,
            LocalDate transactionDate, String notes) {}
    public record TrendPoint(String month, BigDecimal income, BigDecimal expenses) {}
    public record CategoryTotal(String categoryName, String color, BigDecimal amount) {}
    public record SummaryResponse(String currency, BigDecimal income, BigDecimal expenses, BigDecimal net,
            long transactionCount, java.util.List<TrendPoint> monthlyTrend, java.util.List<CategoryTotal> incomeByCategory, java.util.List<CategoryTotal> expenseByCategory) {}
}
