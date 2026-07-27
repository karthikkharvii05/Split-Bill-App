package com.smartbillapp.security;

import com.smartbillapp.model.GroupMember;
import com.smartbillapp.repository.GroupMemberRepository;
import org.springframework.stereotype.Component;

@Component("groupSecurityEvaluator")
public class GroupSecurityEvaluator {

    private final GroupMemberRepository groupMemberRepository;

    public GroupSecurityEvaluator(GroupMemberRepository groupMemberRepository) {
        this.groupMemberRepository = groupMemberRepository;
    }

    public boolean isMember(Long groupId, Long userId) {
        return groupMemberRepository.existsByGroupIdAndUserId(groupId, userId);
    }

    public boolean isAdmin(Long groupId, Long userId) {
        return groupMemberRepository.findByGroupIdAndUserId(groupId, userId)
                .map(GroupMember::isAdmin)
                .orElse(false);
    }
}