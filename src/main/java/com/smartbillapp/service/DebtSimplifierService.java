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
        
        // 1. Calculate Net Balance for each user in the group
        // Positive balance = User is owed money (creditor)
        // Negative balance = User owes money (debtor)
        Map<User, BigDecimal> netBalances = new HashMap<>();

        for (Expense expense : expenses) {
            User payer = expense.getPaidBy();
            netBalances.put(payer, netBalances.getOrDefault(payer, BigDecimal.ZERO).add(expense.getTotalAmount()));

            for (ExpenseSplit split : expense.getSplits()) {
                User debtor = split.getUser();
                netBalances.put(debtor, netBalances.getOrDefault(debtor, BigDecimal.ZERO).subtract(split.getAmount()));
            }
        }

        // 2. Separate into Debtors and Creditors lists
        List<MemberBalance> debtors = new ArrayList<>();
        List<MemberBalance> creditors = new ArrayList<>();

        for (Map.Entry<User, BigDecimal> entry : netBalances.entrySet()) {
            BigDecimal balance = MoneyUtils.format(entry.getValue());
            if (balance.compareTo(BigDecimal.ZERO) < 0) {
                debtors.add(new MemberBalance(entry.getKey(), balance.abs()));
            } else if (balance.compareTo(BigDecimal.ZERO) > 0) {
                creditors.add(new MemberBalance(entry.getKey(), balance));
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

            settlements.add(new SettlementDTO(
                    debtor.user.getId(),
                    debtor.user.getFullName(),
                    creditor.user.getId(),
                    creditor.user.getFullName(),
                    minAmount
            ));

            debtor.amount = debtor.amount.subtract(minAmount);
            creditor.amount = creditor.amount.subtract(minAmount);

            if (debtor.amount.compareTo(BigDecimal.ZERO) == 0) {
                i++;
            }
            if (creditor.amount.compareTo(BigDecimal.ZERO) == 0) {
                j++;
            }
        }

        return settlements;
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