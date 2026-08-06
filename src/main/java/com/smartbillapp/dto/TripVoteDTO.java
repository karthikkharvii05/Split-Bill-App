package com.smartbillapp.dto;

import java.time.LocalDateTime;

public class TripVoteDTO {

    private Long userId;
    private String userName;
    private String userEmail;
    private Boolean approved; // true = Approved (End Trip), false = Rejected (Keep Open), null = Pending
    private LocalDateTime votedAt;

    public TripVoteDTO() {
    }

    public TripVoteDTO(Long userId, String userName, String userEmail, Boolean approved, LocalDateTime votedAt) {
        this.userId = userId;
        this.userName = userName;
        this.userEmail = userEmail;
        this.approved = approved;
        this.votedAt = votedAt;
    }

    // Getters and Setters
    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public Boolean getApproved() {
        return approved;
    }

    public void setApproved(Boolean approved) {
        this.approved = approved;
    }

    public LocalDateTime getVotedAt() {
        return votedAt;
    }

    public void setVotedAt(LocalDateTime votedAt) {
        this.votedAt = votedAt;
    }
}
