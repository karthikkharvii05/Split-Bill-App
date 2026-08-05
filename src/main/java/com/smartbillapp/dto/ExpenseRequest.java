package com.smartbillapp.dto;

import com.smartbillapp.model.SplitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Map;

public class ExpenseRequest {

    @NotBlank(message = "Description is required")
    private String description;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    private BigDecimal totalAmount;

    @NotNull(message = "Group ID is required")
    private Long groupId;

    @NotNull(message = "Payer User ID is required")
    private Long paidByUserId;

    @NotNull(message = "Split type is required")
    private SplitType splitType = SplitType.EQUAL;

    // Optional map of UserId -> Value (used for EXACT amounts or PERCENTAGE inputs)
    private Map<Long, BigDecimal> splitValues;

    public ExpenseRequest() {
    }

    public String getDescription() { 
    	return description; 
    }
    public void setDescription(String description) { 
    	this.description = description;
    }

    public BigDecimal getTotalAmount() { 
    	return totalAmount;
    }
    public void setTotalAmount(BigDecimal totalAmount) { 
    	this.totalAmount = totalAmount; 
    }

    public Long getGroupId() { 
    	return groupId; 
    }
    public void setGroupId(Long groupId) { 
    	this.groupId = groupId; 
    }

    public Long getPaidByUserId() { 
    	return paidByUserId; 
    }
    public void setPaidByUserId(Long paidByUserId) { 
    	this.paidByUserId = paidByUserId; 
    }

    public SplitType getSplitType() { 
    	return splitType; 
    }
    public void setSplitType(SplitType splitType) { 
    	this.splitType = splitType; 
    }

    public Map<Long, BigDecimal> getSplitValues() { 
    	return splitValues; 
    }
    public void setSplitValues(Map<Long, BigDecimal> splitValues) { 
    	this.splitValues = splitValues; 
    }
}