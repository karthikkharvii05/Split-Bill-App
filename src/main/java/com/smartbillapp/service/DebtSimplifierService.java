package com.smartbillapp.service;

import com.smartbillapp.dto.SettlementDTO;
import com.smartbillapp.model.Expense;
import com.smartbillapp.model.ExpenseSplit;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.ExpenseRepository;
import com.smartbillapp.util.MoneyUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class DebtSimplifierService {

    private final ExpenseRepository expenseRepository;

    public DebtSimplifierService(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Transactional(readOnly = true)
    public List<SettlementDTO> simplifyDebts(Long groupId) {
        List<Expense> expenses = expenseRepository.findByGroupIdOrderByCreatedAtDesc(groupId);
        if (expenses == null || expenses.isEmpty()) {
            return Collections.emptyList();
        }

        // 1. Calculate Net Balance for each user in the group keyed by User ID
        // (Keying by Long ID prevents Hibernate lazy-proxy equals/hashCode mismatches)
        // Positive balance = User is owed money (creditor)
        // Negative balance = User owes money (debtor)
        Map<Long, BigDecimal> netBalances = new HashMap<>();
        Map<Long, User> usersById = new HashMap<>();

        for (Expense expense : expenses) {
            User payer = expense.getPaidBy();
            if (payer != null && payer.getId() != null) {
                Long payerId = payer.getId();
                usersById.putIfAbsent(payerId, payer);
                BigDecimal amount = expense.getTotalAmount() != null ? expense.getTotalAmount() : BigDecimal.ZERO;
                netBalances.put(payerId, netBalances.getOrDefault(payerId, BigDecimal.ZERO).add(amount));
            }

            if (expense.getSplits() != null) {
                for (ExpenseSplit split : expense.getSplits()) {
                    User debtor = split.getUser();
                    if (debtor != null && debtor.getId() != null) {
                        Long debtorId = debtor.getId();
                        usersById.putIfAbsent(debtorId, debtor);
                        BigDecimal splitAmount = split.getAmount() != null ? split.getAmount() : BigDecimal.ZERO;
                        netBalances.put(debtorId, netBalances.getOrDefault(debtorId, BigDecimal.ZERO).subtract(splitAmount));
                    }
                }
            }
        }

        // 2. Separate into Debtors and Creditors lists
        List<MemberBalance> debtors = new ArrayList<>();
        List<MemberBalance> creditors = new ArrayList<>();

        for (Map.Entry<Long, BigDecimal> entry : netBalances.entrySet()) {
            BigDecimal balance = MoneyUtils.format(entry.getValue());
            User user = usersById.get(entry.getKey());
            if (user == null) {
                continue;
            }
            if (balance.compareTo(BigDecimal.ZERO) < 0) {
                debtors.add(new MemberBalance(user, balance.abs()));
            } else if (balance.compareTo(BigDecimal.ZERO) > 0) {
                creditors.add(new MemberBalance(user, balance));
            }
        }

        // Sort descending by magnitude to prioritize largest debts/credits first
        debtors.sort((a, b) -> b.amount.compareTo(a.amount));
        creditors.sort((a, b) -> b.amount.compareTo(a.amount));

        // 3. Greedy Debt Resolution Algorithm
        List<SettlementDTO> settlements = new ArrayList<>();
        int i = 0; // debtor index
        int j = 0; // creditor index

        while (i < debtors.size() && j < creditors.size()) {
            MemberBalance debtor = debtors.get(i);
            MemberBalance creditor = creditors.get(j);

            BigDecimal minAmount = debtor.amount.min(creditor.amount);
            minAmount = MoneyUtils.format(minAmount);

            if (minAmount.compareTo(BigDecimal.ZERO) > 0) {
                String fromName = resolveDisplayName(debtor.user);
                String toName = resolveDisplayName(creditor.user);
                settlements.add(new SettlementDTO(
                        debtor.user.getId(),
                        fromName,
                        creditor.user.getId(),
                        toName,
                        minAmount
                ));
            }

            debtor.amount = debtor.amount.subtract(minAmount);
            creditor.amount = creditor.amount.subtract(minAmount);

            if (debtor.amount.compareTo(BigDecimal.ZERO) <= 0) {
                i++;
            }
            if (creditor.amount.compareTo(BigDecimal.ZERO) <= 0) {
                j++;
            }
        }

        return settlements;
    }

    private String resolveDisplayName(User user) {
        if (user == null) {
            return "Member";
        }
        if (user.getFullName() != null && !user.getFullName().isBlank()) {
            return user.getFullName();
        }
        return user.getEmail() != null ? user.getEmail() : "Member";
    }

    private static class MemberBalance {
        User user;
        BigDecimal amount;

        MemberBalance(User user, BigDecimal amount) {
            this.user = user;
            this.amount = amount;
        }
    }
}