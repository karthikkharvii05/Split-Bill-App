package com.smartbillapp.dto;

import com.smartbillapp.model.GroupStatus;
import java.time.LocalDateTime;

public class GroupSummaryDTO {

    private Long id;
    private String name;
    private String description;
    private GroupStatus status;
    private String createdByEmail;
    private int memberCount;
    private LocalDateTime createdAt;

    public GroupSummaryDTO() {
    }

    public GroupSummaryDTO(Long id, String name, String description, GroupStatus status, String createdByEmail, int memberCount, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.status = status;
        this.createdByEmail = createdByEmail;
        this.memberCount = memberCount;
        this.createdAt = createdAt;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public GroupStatus getStatus() { return status; }
    public void setStatus(GroupStatus status) { this.status = status; }

    public String getCreatedByEmail() { return createdByEmail; }
    public void setCreatedByEmail(String createdByEmail) { this.createdByEmail = createdByEmail; }

    public int getMemberCount() { return memberCount; }
    public void setMemberCount(int memberCount) { this.memberCount = memberCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}