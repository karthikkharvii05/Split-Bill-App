package com.smartbillapp.service;

import com.smartbillapp.dto.ExpenseRequest;
import com.smartbillapp.dto.ExpenseSummaryDTO;
import com.smartbillapp.dto.FilteredExpensesDTO;
import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.*;
import com.smartbillapp.repository.ExpenseRepository;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.UserRepository;
import com.smartbillapp.util.MoneyUtils;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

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
     */
    @Transactional(readOnly = true)
    public List<ExpenseSummaryDTO> getGroupExpensesSummary(Long groupId) {
        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        return expenses.stream()
                .map(this::toSummaryDTO)
                .collect(Collectors.toList());
    }

    /**
     * Returns top 5 filtered expenses summary along with metadata (total matching, total group count, hasMore, moreCount).
     */
    @Transactional(readOnly = true)
    public FilteredExpensesDTO getFilteredExpensesSummary(Long groupId, Long paidByUserId, String fromStr, String toStr, String keyword) {
        Specification<Expense> spec = buildFilterSpecification(groupId, paidByUserId, fromStr, toStr, keyword);
        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        Pageable pageable = PageRequest.of(0, 5, sort);

        Page<Expense> page = expenseRepository.findAll(spec, pageable);
        List<ExpenseSummaryDTO> summaryDTOs = page.getContent().stream()
                .map(this::toSummaryDTO)
                .collect(Collectors.toList());

        long totalMatchingCount = page.getTotalElements();
        long totalGroupCount = expenseRepository.count((root, query, cb) -> cb.equal(root.get("group").get("id"), groupId));
        boolean hasMore = totalMatchingCount > 5;
        long moreCount = Math.max(0, totalMatchingCount - 5);

        return new FilteredExpensesDTO(summaryDTOs, totalMatchingCount, totalGroupCount, hasMore, moreCount);
    }

    /**
     * Returns ALL matching expenses for Excel export.
     */
    @Transactional(readOnly = true)
    public List<Expense> getFilteredExpensesForExport(Long groupId, Long paidByUserId, String fromStr, String toStr, String keyword) {
        Specification<Expense> spec = buildFilterSpecification(groupId, paidByUserId, fromStr, toStr, keyword);
        Sort sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return expenseRepository.findAll(spec, sort);
    }

    public static Specification<Expense> buildFilterSpecification(Long groupId, Long paidByUserId, String fromStr, String toStr, String keyword) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(root.get("group").get("id"), groupId));

            if (paidByUserId != null) {
                predicates.add(cb.equal(root.get("paidBy").get("id"), paidByUserId));
            }

            LocalDate fromDate = parseLocalDate(fromStr);
            LocalDate toDate = parseLocalDate(toStr);

            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                LocalDate temp = fromDate;
                fromDate = toDate;
                toDate = temp;
            }

            if (fromDate != null) {
                LocalDateTime startOfDay = fromDate.atStartOfDay();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startOfDay));
            }

            if (toDate != null) {
                LocalDateTime endOfDay = toDate.atTime(LocalTime.MAX);
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endOfDay));
            }

            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(root.get("description")), pattern));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static LocalDate parseLocalDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private ExpenseSummaryDTO toSummaryDTO(Expense e) {
        return new ExpenseSummaryDTO(
                e.getId(),
                e.getDescription(),
                e.getTotalAmount(),
                e.getPaidBy() != null ? e.getPaidBy().getFullName() : "Unknown",
                e.getPaidBy() != null ? e.getPaidBy().getEmail() : "",
                e.getCreatedAt()
        );
    }
}