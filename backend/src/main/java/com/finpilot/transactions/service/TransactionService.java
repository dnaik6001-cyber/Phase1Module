package com.finpilot.transactions.service;

import com.finpilot.transactions.dto.TransactionDtos;
import com.finpilot.transactions.entity.FinancialTransactionEntity;
import com.finpilot.transactions.entity.TransactionCategoryEntity;
import com.finpilot.transactions.repository.FinancialTransactionRepository;
import com.finpilot.transactions.repository.TransactionCategoryRepository;
import com.finpilot.user.entity.UserEntity;
import com.finpilot.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class TransactionService {
    private final FinancialTransactionRepository transactions;
    private final TransactionCategoryRepository categories;
    private final UserRepository users;

    public TransactionService(FinancialTransactionRepository transactions, TransactionCategoryRepository categories, UserRepository users) {
        this.transactions = transactions; this.categories = categories; this.users = users;
    }

    private UUID userId(String email) {
        return users.findByEmailIgnoreCase(email).map(UserEntity::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Account not found"));
    }
    private TransactionCategoryEntity category(UUID id, String type, UUID owner) {
        TransactionCategoryEntity value = categories.findByIdAndType(id, type)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a category matching the transaction type"));
        if (value.getUserId() != null && !value.getUserId().equals(owner))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found");
        return value;
    }
    private TransactionDtos.TransactionResponse response(FinancialTransactionEntity t) {
        return new TransactionDtos.TransactionResponse(t.getId(), t.getCategory().getId(), t.getCategory().getName(),
                t.getCategory().getColor(), t.getType(), t.getAmount(), t.getCurrency(), t.getDescription(),
                t.getMerchant(), t.getPaymentMethod(), t.getTransactionDate(), t.getNotes());
    }
    @Transactional(readOnly = true)
    public List<TransactionDtos.CategoryResponse> categories(String email, String type) {
        UUID owner = userId(email);
        String filter = (type == null || type.isBlank()) ? null : type.toUpperCase(Locale.ROOT);
        return categories.findAll().stream()
                .filter(c -> (filter == null || c.getType().equals(filter)) && (c.getUserId() == null || c.getUserId().equals(owner)))
                .sorted(Comparator.comparing(TransactionCategoryEntity::getType).thenComparing(TransactionCategoryEntity::getName))
                .map(c -> new TransactionDtos.CategoryResponse(c.getId(), c.getName(), c.getType(), c.getColor(), c.getIcon(), c.getUserId() != null))
                .toList();
    }
    public TransactionDtos.CategoryResponse createCategory(String email, TransactionDtos.CategoryRequest request) {
        UUID owner = userId(email);
        String type = request.type().toUpperCase(Locale.ROOT);
        if (categories.existsByNameIgnoreCaseAndTypeAndUserId(request.name().trim(), type, owner))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have a category with this name");
        TransactionCategoryEntity saved = categories.save(new TransactionCategoryEntity(owner, request.name(), type,
                request.color() == null ? "#7C927B" : request.color(), request.icon() == null ? "circle" : request.icon()));
        return new TransactionDtos.CategoryResponse(saved.getId(), saved.getName(), saved.getType(), saved.getColor(), saved.getIcon(), true);
    }
    public TransactionDtos.TransactionResponse create(String email, TransactionDtos.TransactionRequest r) {
        UUID owner = userId(email);
        TransactionCategoryEntity c = category(r.categoryId(), r.type(), owner);
        return response(transactions.save(new FinancialTransactionEntity(owner, c, r.type(), r.amount(), "INR",
                r.description(), r.merchant(), r.paymentMethod(), r.transactionDate(), r.notes())));
    }
    public TransactionDtos.TransactionResponse update(String email, UUID id, TransactionDtos.TransactionRequest r) {
        UUID owner = userId(email);
        FinancialTransactionEntity existing = transactions.findByIdAndUserId(id, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
        existing.update(category(r.categoryId(), r.type(), owner), r.type(), r.amount(), "INR", r.description(),
                r.merchant(), r.paymentMethod(), r.transactionDate(), r.notes());
        return response(existing);
    }
    public void delete(String email, UUID id) {
        UUID owner = userId(email);
        FinancialTransactionEntity existing = transactions.findByIdAndUserId(id, owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
        transactions.delete(existing);
    }
    @Transactional(readOnly = true)
    public List<TransactionDtos.TransactionResponse> list(String email, String type, LocalDate from, LocalDate to, UUID categoryId) {
        UUID owner = userId(email);
        List<FinancialTransactionEntity> values = (from != null && to != null)
                ? transactions.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescCreatedAtDesc(owner, from, to)
                : transactions.findByUserIdOrderByTransactionDateDescCreatedAtDesc(owner);
        return values.stream().filter(t -> type == null || type.isBlank() || t.getType().equalsIgnoreCase(type))
                .filter(t -> categoryId == null || t.getCategory().getId().equals(categoryId)).map(this::response).toList();
    }
    @Transactional(readOnly = true)
    public TransactionDtos.SummaryResponse summary(String email, YearMonth month) {
        UUID owner = userId(email);
        LocalDate end = month.atEndOfMonth();
        LocalDate start = month.minusMonths(5).atDay(1);
        List<FinancialTransactionEntity> values = transactions.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescCreatedAtDesc(owner, start, end);
        List<FinancialTransactionEntity> current = values.stream().filter(t -> YearMonth.from(t.getTransactionDate()).equals(month)).toList();
        BigDecimal income = sum(current, "INCOME"), expenses = sum(current, "EXPENSE");
        List<TransactionDtos.TrendPoint> trend = new ArrayList<>();
        for (int i = 5; i >= 0; i--) {
            YearMonth m = month.minusMonths(i);
            List<FinancialTransactionEntity> monthValues = values.stream().filter(t -> YearMonth.from(t.getTransactionDate()).equals(m)).toList();
            trend.add(new TransactionDtos.TrendPoint(m.toString(), sum(monthValues, "INCOME"), sum(monthValues, "EXPENSE")));
        }
        List<TransactionDtos.CategoryTotal> incomeByCategory = categoryTotals(current, "INCOME");
        List<TransactionDtos.CategoryTotal> expenseByCategory = categoryTotals(current, "EXPENSE");
        return new TransactionDtos.SummaryResponse("INR", income, expenses, income.subtract(expenses), current.size(), trend, incomeByCategory, expenseByCategory);
    }
    private List<TransactionDtos.CategoryTotal> categoryTotals(List<FinancialTransactionEntity> values, String type) {\n        Map<String, List<FinancialTransactionEntity>> grouped = values.stream().filter(t -> t.getType().equals(type))\n                .collect(Collectors.groupingBy(t -> t.getCategory().getName()));\n        return grouped.entrySet().stream().map(e -> new TransactionDtos.CategoryTotal(e.getKey(), e.getValue().get(0).getCategory().getColor(),\n                e.getValue().stream().map(FinancialTransactionEntity::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)))\n                .sorted(Comparator.comparing(TransactionDtos.CategoryTotal::amount).reversed()).toList();\n    }\n    private BigDecimal sum(List<FinancialTransactionEntity> values, String type) {
        return values.stream().filter(t -> t.getType().equals(type)).map(FinancialTransactionEntity::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
