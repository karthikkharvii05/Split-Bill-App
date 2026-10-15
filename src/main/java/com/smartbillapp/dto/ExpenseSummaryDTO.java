package com.smartbillapp.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ExpenseSummaryDTO {

    private Long id;
    private String description;
    private BigDecimal totalAmount;
    private String paidByName;
    private String paidByEmail;
    private LocalDateTime createdAt;

    public ExpenseSummaryDTO() {
    }

    public ExpenseSummaryDTO(Long id, String description, BigDecimal totalAmount,
                              String paidByName, String paidByEmail, LocalDateTime createdAt) {
        this.id = id;
        this.description = description;
        this.totalAmount = totalAmount;
        this.paidByName = paidByName;
        this.paidByEmail = paidByEmail;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public String getFormattedAmount() {
        return com.smartbillapp.util.MoneyUtils.formatRupees(totalAmount);
    }

    public String getPaidByName() { return paidByName; }
    public void setPaidByName(String paidByName) { this.paidByName = paidByName; }

    public String getPaidByEmail() { return paidByEmail; }
    public void setPaidByEmail(String paidByEmail) { this.paidByEmail = paidByEmail; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
