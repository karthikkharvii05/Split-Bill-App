package com.smartbillapp.service;

import com.smartbillapp.dto.ExpenseRequest;
import com.smartbillapp.dto.ExpenseSummaryDTO;
import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.*;
import com.smartbillapp.repository.ExpenseRepository;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.UserRepository;
import com.smartbillapp.util.MoneyUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public ExpenseService(ExpenseRepository expenseRepository,
                          GroupRepository groupRepository,
                          GroupMemberRepository groupMemberRepository,
                          UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Expense createExpense(ExpenseRequest request) {
        Group group = groupRepository.findById(request.getGroupId())
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + request.getGroupId()));

        User paidBy = userRepository.findById(request.getPaidByUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + request.getPaidByUserId()));

        List<GroupMember> members = groupMemberRepository.findByGroupId(group.getId());
        if (members.isEmpty()) {
            throw new IllegalArgumentException("Cannot create expense for empty group");
        }

        Expense expense = new Expense(
                request.getDescription().trim(),
                MoneyUtils.format(request.getTotalAmount()),
                group,
                paidBy,
                request.getSplitType()
        );

        // Process splits based on Equal calculation
        if (request.getSplitType() == SplitType.EQUAL) {
            List<BigDecimal> equalShares = MoneyUtils.splitEqually(expense.getTotalAmount(), members.size());
            for (int i = 0; i < members.size(); i++) {
                expense.addSplit(new ExpenseSplit(expense, members.get(i).getUser(), equalShares.get(i)));
            }
        }

        return expenseRepository.save(expense);
    }

    @Transactional(readOnly = true)
    public List<Expense> getGroupExpenses(Long groupId) {
        return expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
    }

    /**
     * Returns a summary list of expenses with paidByName for the frontend expense table.
     * This fixes the "who paid" display issue.
     */
    @Transactional(readOnly = true)
    public List<ExpenseSummaryDTO> getGroupExpensesSummary(Long groupId) {
        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return expenses.stream()
                .map(e -> new ExpenseSummaryDTO(
                        e.getId(),
                        e.getDescription(),
                        e.getTotalAmount(),
                        e.getPaidBy().getFullName(),
                        e.getPaidBy().getEmail(),
                        e.getCreatedAt()
                ))
                .collect(java.util.stream.Collectors.toList());
    }
}