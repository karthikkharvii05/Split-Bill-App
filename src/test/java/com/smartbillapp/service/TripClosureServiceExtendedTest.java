package com.smartbillapp.service;

import com.smartbillapp.dto.TripVoteDTO;
import com.smartbillapp.model.*;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.TripVoteRepository;
import com.smartbillapp.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Extended tests for TripClosureService covering:
 *  - Initiate closure: clears old votes, sets CLOSURE_VOTING status
 *  - castVote: partial votes keep group ACTIVE (CLOSURE_VOTING)
 *  - castVote: all members approved → group moves to SETTLED
 *  - castVote: non-member is rejected
 *  - castVote: wrong group status throws exception
 *  - getGroupVotes: merges member list with vote records
 */
@ExtendWith(MockitoExtension.class)
class TripClosureServiceExtendedTest {

    @Mock private GroupRepository groupRepository;
    @Mock private GroupMemberRepository groupMemberRepository;
    @Mock private TripVoteRepository tripVoteRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks
    private TripClosureService tripClosureService;

    private Group group;
    private User alice, bob;
    private GroupMember aliceMember, bobMember;

    @BeforeEach
    void setUp() {
        group = new Group();
        group.setId(10L);
        group.setStatus(GroupStatus.ACTIVE);

        alice = new User("alice@test.com", "pass", "Alice");
        alice.setId(1L);

        bob = new User("bob@test.com", "pass", "Bob");
        bob.setId(2L);

        aliceMember = new GroupMember(group, alice, false);
        bobMember   = new GroupMember(group, bob,   false);
    }

    // ─── initiateClosure ─────────────────────────────────────────────────────

    @Test
    void initiateClosure_setsStatusToClosureVoting() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, alice.getId())).thenReturn(true);

        tripClosureService.initiateClosure(10L, alice.getId());

        assertEquals(GroupStatus.CLOSURE_VOTING, group.getStatus());
        verify(groupRepository).save(group);
    }

    @Test
    void initiateClosure_clearsPreviousVotesFirst() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, alice.getId())).thenReturn(true);

        tripClosureService.initiateClosure(10L, alice.getId());

        // Must delete stale votes before setting CLOSURE_VOTING
        verify(tripVoteRepository).deleteByGroupId(10L);
    }

    @Test
    void initiateClosure_nonMember_throwsIllegalArgument() {
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, 99L)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> tripClosureService.initiateClosure(10L, 99L),
                "Non-member should not be able to initiate closure");
    }

    // ─── castVote — partial votes ─────────────────────────────────────────────

    @Test
    void castVote_partialApprovals_groupRemainsClosureVoting() {
        group.setStatus(GroupStatus.CLOSURE_VOTING);

        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, alice.getId())).thenReturn(true);
        when(userRepository.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(tripVoteRepository.findByGroupIdAndUserId(10L, alice.getId())).thenReturn(Optional.empty());
        when(tripVoteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1 of 2 members approved
        when(groupMemberRepository.findByGroupId(10L)).thenReturn(List.of(aliceMember, bobMember));
        when(tripVoteRepository.countByGroupIdAndApprovedTrue(10L)).thenReturn(1L);

        tripClosureService.castVote(10L, alice.getId(), true);

        // Should NOT move to SETTLED yet
        assertNotEquals(GroupStatus.SETTLED, group.getStatus(),
                "Group must stay in CLOSURE_VOTING until all members vote");
    }

    // ─── castVote — all approved → SETTLED ───────────────────────────────────

    @Test
    void castVote_allApproved_groupMovesToSettled() {
        group.setStatus(GroupStatus.CLOSURE_VOTING);

        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, bob.getId())).thenReturn(true);
        when(userRepository.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(tripVoteRepository.findByGroupIdAndUserId(10L, bob.getId())).thenReturn(Optional.empty());
        when(tripVoteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Both members (2) have now approved
        when(groupMemberRepository.findByGroupId(10L)).thenReturn(List.of(aliceMember, bobMember));
        when(tripVoteRepository.countByGroupIdAndApprovedTrue(10L)).thenReturn(2L);

        tripClosureService.castVote(10L, bob.getId(), true);

        assertEquals(GroupStatus.SETTLED, group.getStatus(),
                "All members voted → group must move to SETTLED");
        verify(groupRepository, atLeastOnce()).save(group);
    }

    // ─── castVote — wrong group status ───────────────────────────────────────

    @Test
    void castVote_groupNotInClosureVoting_throwsIllegalState() {
        group.setStatus(GroupStatus.ACTIVE); // Not accepting votes

        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(10L, alice.getId())).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> tripClosureService.castVote(10L, alice.getId(), true),
                "Should reject vote when group is not in CLOSURE_VOTING status");
    }

    // ─── getGroupVotes ────────────────────────────────────────────────────────

    @Test
    void getGroupVotes_returnsDTOForEachMember() {
        when(groupRepository.existsById(10L)).thenReturn(true);
        when(groupMemberRepository.findByGroupId(10L)).thenReturn(List.of(aliceMember, bobMember));

        // Alice has voted; Bob has not
        TripVote aliceVote = new TripVote(group, alice, true);
        when(tripVoteRepository.findByGroupId(10L)).thenReturn(List.of(aliceVote));

        List<TripVoteDTO> result = tripClosureService.getGroupVotes(10L);

        assertEquals(2, result.size(), "Should return one DTO per group member");

        TripVoteDTO aliceDTO = result.stream()
                .filter(d -> d.getUserId().equals(alice.getId())).findFirst().orElseThrow();
        TripVoteDTO bobDTO = result.stream()
                .filter(d -> d.getUserId().equals(bob.getId())).findFirst().orElseThrow();

        assertTrue(aliceDTO.getApproved(), "Alice's vote should be approved=true");
        assertNull(bobDTO.getApproved(), "Bob has not voted; approved should be null");
    }

    @Test
    void getGroupVotes_allPending_allNullApproved() {
        when(groupRepository.existsById(10L)).thenReturn(true);
        when(groupMemberRepository.findByGroupId(10L)).thenReturn(List.of(aliceMember, bobMember));
        when(tripVoteRepository.findByGroupId(10L)).thenReturn(List.of()); // no votes yet

        List<TripVoteDTO> result = tripClosureService.getGroupVotes(10L);

        assertEquals(2, result.size());
        result.forEach(dto -> assertNull(dto.getApproved(),
                "Members who haven't voted should have null approved"));
    }
}
