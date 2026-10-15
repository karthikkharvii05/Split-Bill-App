package com.smartbillapp.service;

import com.smartbillapp.dto.FilteredExpensesDTO;
import com.smartbillapp.model.Expense;
import com.smartbillapp.model.Group;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.ExpenseRepository;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseFilterServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ExpenseService expenseService;

    @Test
    void getFilteredExpensesSummary_shouldSliceTop5AndCalculateHiddenCount() {
        Group group = new Group();
        group.setId(1L);

        User user = new User("user@test.com", "pass", "Test User");
        user.setId(10L);

        List<Expense> mockExpenses = new ArrayList<>();
        for (long i = 1; i <= 5; i++) {
            Expense e = new Expense("Expense " + i, new BigDecimal("100.00"), group, user, com.smartbillapp.model.SplitType.EQUAL);
            e.setId(i);
            mockExpenses.add(e);
        }

        Page<Expense> mockPage = new PageImpl<>(mockExpenses, org.springframework.data.domain.PageRequest.of(0, 5), 12);

        when(expenseRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(mockPage);
        when(expenseRepository.count(any(Specification.class))).thenReturn(15L);

        FilteredExpensesDTO result = expenseService.getFilteredExpensesSummary(1L, 10L, "2026-01-01", "2026-12-31", "Expense");

        assertNotNull(result);
        assertEquals(5, result.getExpenses().size());
        assertEquals(12, result.getTotalMatchingCount());
        assertEquals(15, result.getTotalGroupCount());
        assertTrue(result.isHasMore());
        assertEquals(7, result.getMoreCount()); // 12 total matching - 5 shown = 7 hidden
    }

    @Test
    void getFilteredExpensesSummary_shouldHandle5OrFewerExpensesWithoutHasMore() {
        Group group = new Group();
        group.setId(1L);

        User user = new User("user@test.com", "pass", "Test User");
        user.setId(10L);

        List<Expense> mockExpenses = new ArrayList<>();
        for (long i = 1; i <= 3; i++) {
            Expense e = new Expense("Dinner " + i, new BigDecimal("50.00"), group, user, com.smartbillapp.model.SplitType.EQUAL);
            e.setId(i);
            mockExpenses.add(e);
        }

        Page<Expense> mockPage = new PageImpl<>(mockExpenses, org.springframework.data.domain.PageRequest.of(0, 5), 3);

        when(expenseRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(mockPage);
        when(expenseRepository.count(any(Specification.class))).thenReturn(3L);

        FilteredExpensesDTO result = expenseService.getFilteredExpensesSummary(1L, null, null, null, "Dinner");

        assertNotNull(result);
        assertEquals(3, result.getExpenses().size());
        assertEquals(3, result.getTotalMatchingCount());
        assertFalse(result.isHasMore());
        assertEquals(0, result.getMoreCount());
    }
}
