package com.smartbillapp.service;

import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.*;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.TripVoteRepository;
import com.smartbillapp.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TripClosureService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final TripVoteRepository tripVoteRepository;
    private final UserRepository userRepository;

    public TripClosureService(GroupRepository groupRepository,
                              GroupMemberRepository groupMemberRepository,
                              TripVoteRepository tripVoteRepository,
                              UserRepository userRepository) {
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.tripVoteRepository = tripVoteRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void initiateClosure(Long groupId, Long requestingUserId) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + groupId));

        if (!groupMemberRepository.existsByGroupIdAndUserId(groupId, requestingUserId)) {
            throw new IllegalArgumentException("User is not a member of this group");
        }

        group.setStatus(GroupStatus.CLOSURE_VOTING);
        groupRepository.save(group);
    }

    @Transactional
    public void castVote(Long groupId, Long userId, boolean approve) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + groupId));

        if (group.getStatus() != GroupStatus.CLOSURE_VOTING) {
            throw new IllegalStateException("Group is not currently accepting closure votes");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        TripVote vote = tripVoteRepository.findByGroupIdAndUserId(groupId, userId)
                .orElse(new TripVote(group, user, approve));

        vote.setApproved(approve);
        tripVoteRepository.save(vote);

        // Check if all members have approved
        List<GroupMember> members = groupMemberRepository.findByGroupId(groupId);
        long approvalCount = tripVoteRepository.countByGroupIdAndApprovedTrue(groupId);

        if (approvalCount >= members.size()) {
            group.setStatus(GroupStatus.SETTLED);
            groupRepository.save(group);
        }
    }
}