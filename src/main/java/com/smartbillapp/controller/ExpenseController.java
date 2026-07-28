package com.smartbillapp.controller;

import com.smartbillapp.dto.ExpenseRequest;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.ExpenseService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping("/create")
    public String addExpense(@Valid @ModelAttribute ExpenseRequest request,
                             @AuthenticationPrincipal CustomUserDetails userDetails) {
        request.setPaidByUserId(userDetails.getId());
        expenseService.createExpense(request);
        return "redirect:/groups/" + request.getGroupId();
    }
}