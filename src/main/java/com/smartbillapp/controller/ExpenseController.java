package com.smartbillapp.controller;

import com.smartbillapp.dto.ExpenseRequest;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    /**
     * Record a new expense.
     * The paidByUserId can be specified in the request body (for "Paid By" dropdown).
     * Falls back to the currently logged-in user if not provided.
     */
    @PostMapping
    public ResponseEntity<?> createExpense(
            @Valid @RequestBody ExpenseRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            // If frontend didn't send a paidByUserId, default to current user
            if (request.getPaidByUserId() == null) {
                request.setPaidByUserId(userDetails.getId());
            }
            expenseService.createExpense(request);
            return ResponseEntity.ok(Map.of("message", "Expense recorded successfully"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Failed to record expense: " + ex.getMessage()));
        }
    }
}