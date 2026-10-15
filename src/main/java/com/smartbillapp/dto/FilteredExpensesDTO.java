package com.smartbillapp.dto;

import java.util.List;

public class FilteredExpensesDTO {

    private List<ExpenseSummaryDTO> expenses;
    private long totalMatchingCount;
    private long totalGroupCount;
    private boolean hasMore;
    private long moreCount;

    public FilteredExpensesDTO() {
    }

    public FilteredExpensesDTO(List<ExpenseSummaryDTO> expenses, long totalMatchingCount, long totalGroupCount, boolean hasMore, long moreCount) {
        this.expenses = expenses;
        this.totalMatchingCount = totalMatchingCount;
        this.totalGroupCount = totalGroupCount;
        this.hasMore = hasMore;
        this.moreCount = moreCount;
    }

    public List<ExpenseSummaryDTO> getExpenses() {
        return expenses;
    }

    public void setExpenses(List<ExpenseSummaryDTO> expenses) {
        this.expenses = expenses;
    }

    public long getTotalMatchingCount() {
        return totalMatchingCount;
    }

    public void setTotalMatchingCount(long totalMatchingCount) {
        this.totalMatchingCount = totalMatchingCount;
    }

    public long getTotalGroupCount() {
        return totalGroupCount;
    }

    public void setTotalGroupCount(long totalGroupCount) {
        this.totalGroupCount = totalGroupCount;
    }

    public boolean isHasMore() {
        return hasMore;
    }

    public void setHasMore(boolean hasMore) {
        this.hasMore = hasMore;
    }

    public long getMoreCount() {
        return moreCount;
    }

    public void setMoreCount(long moreCount) {
        this.moreCount = moreCount;
    }
}
