package com.smartbillapp.service;

import com.smartbillapp.dto.SettlementDTO;
import com.smartbillapp.model.*;
import com.smartbillapp.repository.ExpenseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DebtSimplifierService — the settlement graph algorithm.
 *
 * Tests cover:
 *  - No expenses → empty settlements
 *  - Two members, one owes the other → single settlement
 *  - Three members, complex multi-way debt → minimal number of transactions
 *  - Perfectly balanced group → empty settlements (all settled up)
 */
@ExtendWith(MockitoExtension.class)
class DebtSimplifierServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @InjectMocks
    private DebtSimplifierService debtSimplifierService;

    private User alice, bob, carol;
    private Group group;

    @BeforeEach
    void setUp() {
        group = new Group();
        group.setId(1L);

        alice = new User("alice@test.com", "pass", "Alice");
        alice.setId(1L);

        bob = new User("bob@test.com", "pass", "Bob");
        bob.setId(2L);

        carol = new User("carol@test.com", "pass", "Carol");
        carol.setId(3L);
    }

    // ─── helper: create an expense + equal splits ────────────────────────────

    /**
     * Creates an expense paid by `payer` split equally among `participants`.
     * Each participant (including payer) owes amount/participants.size().
     */
    private Expense buildExpenseWithSplits(User payer, BigDecimal amount, List<User> participants) {
        Expense expense = new Expense("Test expense", amount, group, payer, SplitType.EQUAL);

        BigDecimal splitAmount = amount.divide(
                new BigDecimal(participants.size()), 2, java.math.RoundingMode.HALF_UP);

        List<ExpenseSplit> splits = new ArrayList<>();
        for (User participant : participants) {
            ExpenseSplit split = new ExpenseSplit();
            split.setUser(participant);
            split.setAmount(splitAmount);
            splits.add(split);
        }
        expense.setSplits(splits);
        return expense;
    }

    // ─── tests ───────────────────────────────────────────────────────────────

    @Test
    void simplifyDebts_noExpenses_returnsEmptyList() {
        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertNotNull(result);
        assertTrue(result.isEmpty(), "No expenses means no debts to settle");
    }

    @Test
    void simplifyDebts_alicePaidForBoth_bobOwesAlice() {
        // Alice pays ₹200 split equally between Alice and Bob.
        // Each owes ₹100. Alice already paid, so Bob owes Alice ₹100.
        BigDecimal totalAmount = new BigDecimal("200.00");
        Expense expense = buildExpenseWithSplits(alice, totalAmount, List.of(alice, bob));

        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(expense));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertEquals(1, result.size(), "Exactly one settlement expected");
        SettlementDTO settlement = result.get(0);
        assertEquals(bob.getId(), settlement.getFromUserId(), "Bob is the debtor");
        assertEquals(alice.getId(), settlement.getToUserId(), "Alice is the creditor");
        assertEquals(0, new BigDecimal("100.00").compareTo(settlement.getAmount()),
                "Bob owes Alice ₹100");
    }

    @Test
    void simplifyDebts_perfectlyBalanced_returnsEmptyList() {
        // Alice pays ₹100 for Alice+Bob (each owes ₹50).
        // Bob pays ₹100 for Alice+Bob (each owes ₹50).
        // Net: Alice paid 100, owes 50 → +50. Bob paid 100, owes 50 → +50. Balanced!
        // Actually both are creditors of equal amounts ⇒ no net debt.
        Expense e1 = buildExpenseWithSplits(alice, new BigDecimal("100.00"), List.of(alice, bob));
        Expense e2 = buildExpenseWithSplits(bob,   new BigDecimal("100.00"), List.of(alice, bob));

        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e1, e2));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertTrue(result.isEmpty(), "Perfectly balanced group has no outstanding debts");
    }

    @Test
    void simplifyDebts_threeMembers_minimisesTransactions() {
        // Alice paid ₹300 for all 3 (each owes ₹100). Net: Alice +200, Bob -100, Carol -100.
        // Expected settlements: Bob → Alice ₹100, Carol → Alice ₹100.
        Expense e = buildExpenseWithSplits(alice, new BigDecimal("300.00"), List.of(alice, bob, carol));

        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertEquals(2, result.size(), "Two debtors should produce two settlements");

        // All settlements go TO Alice
        assertTrue(result.stream().allMatch(s -> s.getToUserId().equals(alice.getId())),
                "All settlements should be directed to Alice (the payer)");

        // Both Bob and Carol appear as FROM
        assertTrue(result.stream().anyMatch(s -> s.getFromUserId().equals(bob.getId())),
                "Bob should owe Alice");
        assertTrue(result.stream().anyMatch(s -> s.getFromUserId().equals(carol.getId())),
                "Carol should owe Alice");

        // Each amount should be ₹100.00
        result.forEach(s ->
                assertEquals(0, new BigDecimal("100.00").compareTo(s.getAmount()),
                        "Each debtor owes exactly ₹100"));
    }

    @Test
    void simplifyDebts_chainedDebt_resolvesCorrectly() {
        // Alice paid ₹200 for Alice+Bob → Bob owes Alice ₹100.
        // Bob   paid ₹200 for Bob+Carol  → Carol owes Bob ₹100.
        // Net: Alice +100, Bob 0, Carol -100 → Carol pays Alice directly ₹100.
        Expense e1 = buildExpenseWithSplits(alice, new BigDecimal("200.00"), List.of(alice, bob));
        Expense e2 = buildExpenseWithSplits(bob,   new BigDecimal("200.00"), List.of(bob, carol));

        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e1, e2));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertEquals(1, result.size(), "Only one net settlement needed");
        assertEquals(carol.getId(), result.get(0).getFromUserId(), "Carol is the net debtor");
        assertEquals(alice.getId(), result.get(0).getToUserId(),   "Alice is the net creditor");
        assertEquals(0, new BigDecimal("100.00").compareTo(result.get(0).getAmount()));
    }

    @Test
    void settlementDTO_hasCorrectUserNames() {
        Expense e = buildExpenseWithSplits(alice, new BigDecimal("200.00"), List.of(alice, bob));
        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertEquals(1, result.size());
        assertEquals("Bob",   result.get(0).getFromUserName());
        assertEquals("Alice", result.get(0).getToUserName());
    }

    @Test
    void simplifyDebts_nullFullName_fallsBackToEmailWithoutError() {
        User nameless = new User("nameless@test.com", "pass", "");
        nameless.setId(4L);
        Expense e = buildExpenseWithSplits(alice, new BigDecimal("100.00"), List.of(alice, nameless));
        when(expenseRepository.findByGroupIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(e));

        List<SettlementDTO> result = debtSimplifierService.simplifyDebts(1L);

        assertEquals(1, result.size());
        assertEquals("nameless@test.com", result.get(0).getFromUserName());
        assertEquals("Alice", result.get(0).getToUserName());
    }
}
