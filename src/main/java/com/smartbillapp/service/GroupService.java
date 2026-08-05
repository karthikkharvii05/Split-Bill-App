package com.smartbillapp.service;

import com.smartbillapp.dto.GroupSummaryDTO;
import com.smartbillapp.dto.MemberDTO;
import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.Group;
import com.smartbillapp.model.GroupMember;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class GroupService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public GroupService(GroupRepository groupRepository, 
                        GroupMemberRepository groupMemberRepository, 
                        UserRepository userRepository) {
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public GroupSummaryDTO createGroup(String name, String description, Long creatorUserId) {
        User creator = userRepository.findById(creatorUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + creatorUserId));

        Group group = new Group(name.trim(), description != null ? description.trim() : "", creator);
        group.addMember(creator, true); // Creator is automatically added as admin

        Group savedGroup = groupRepository.save(group);
        return mapToDTO(savedGroup);
    }

    @Transactional
    public void addMemberToGroup(Long groupId, String memberEmail) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + groupId));

        User userToAdd = userRepository.findByEmail(memberEmail.toLowerCase().trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + memberEmail));

        if (groupMemberRepository.existsByGroupIdAndUserId(groupId, userToAdd.getId())) {
            throw new IllegalArgumentException("User is already a member of this group!");
        }

        GroupMember member = new GroupMember(group, userToAdd, false);
        groupMemberRepository.save(member);
    }

    @Transactional(readOnly = true)
    public List<GroupSummaryDTO> getUserGroups(Long userId) {
        List<GroupMember> memberships = groupMemberRepository.findByUserId(userId);
        return memberships.stream()
                .map(membership -> mapToDTO(membership.getGroup()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public GroupSummaryDTO getGroupDetails(Long groupId) {
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found with id: " + groupId));
        return mapToDTO(group);
    }

    /**
     * Returns all members of a group as MemberDTO list.
     * Used by the frontend to populate the "Paid By" dropdown and the member list.
     */
    @Transactional(readOnly = true)
    public List<MemberDTO> getGroupMembers(Long groupId) {
        List<GroupMember> members = groupMemberRepository.findByGroupId(groupId);
        return members.stream()
                .map(m -> new MemberDTO(
                        m.getUser().getId(),
                        m.getUser().getFullName(),
                        m.getUser().getEmail(),
                        m.isAdmin()
                ))
                .collect(Collectors.toList());
    }

    private GroupSummaryDTO mapToDTO(Group group) {
        long memberCount = groupMemberRepository.countByGroupId(group.getId());

        return new GroupSummaryDTO(
                group.getId(),
                group.getName(),
                group.getDescription(),
                group.getStatus(),
                group.getCreatedBy() != null ? group.getCreatedBy().getEmail() : "",
                (int) memberCount,
                group.getCreatedAt()
        );
    }
}