package com.finpilot.transactions.controller;

import com.finpilot.common.ApiResponse;
import com.finpilot.transactions.dto.TransactionDtos;
import com.finpilot.transactions.service.TransactionService;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasRole('USER')")
public class TransactionController {
    private final TransactionService service;
    public TransactionController(TransactionService service) { this.service = service; }

    @GetMapping("/transactions/categories")
    ApiResponse<List<TransactionDtos.CategoryResponse>> categories(Authentication auth, @RequestParam(required = false) String type) {
        return ApiResponse.ok(service.categories(auth.getName(), type));
    }
    @PostMapping("/transactions/categories")
    ApiResponse<TransactionDtos.CategoryResponse> createCategory(Authentication auth, @Valid @RequestBody TransactionDtos.CategoryRequest body) {
        return ApiResponse.ok("Category created", service.createCategory(auth.getName(), body));
    }
    @GetMapping("/transactions")
    ApiResponse<List<TransactionDtos.TransactionResponse>> list(Authentication auth, @RequestParam(required = false) String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID categoryId) {
        if ((from == null) != (to == null)) throw new IllegalArgumentException("Provide both from and to dates");
        if (from != null && from.isAfter(to)) throw new IllegalArgumentException("'from' must be on or before 'to'");
        return ApiResponse.ok(service.list(auth.getName(), type, from, to, categoryId));
    }
    @PostMapping("/transactions")
    ApiResponse<TransactionDtos.TransactionResponse> create(Authentication auth, @Valid @RequestBody TransactionDtos.TransactionRequest body) {
        return ApiResponse.ok("Transaction created", service.create(auth.getName(), body));
    }
    @PutMapping("/transactions/{id}")
    ApiResponse<TransactionDtos.TransactionResponse> update(Authentication auth, @PathVariable UUID id, @Valid @RequestBody TransactionDtos.TransactionRequest body) {
        return ApiResponse.ok("Transaction updated", service.update(auth.getName(), id, body));
    }
    @DeleteMapping("/transactions/{id}")
    ApiResponse<Void> delete(Authentication auth, @PathVariable UUID id) {
        service.delete(auth.getName(), id); return ApiResponse.ok("Transaction deleted", null);
    }
    @GetMapping("/transactions/summary")
    ApiResponse<TransactionDtos.SummaryResponse> summary(Authentication auth, @RequestParam(required = false) String month) {
        YearMonth selected = month == null ? YearMonth.now() : YearMonth.parse(month);
        return ApiResponse.ok(service.summary(auth.getName(), selected));
    }
}
