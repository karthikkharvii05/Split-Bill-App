package com.smartbillapp.service;

import com.smartbillapp.model.Group;
import com.smartbillapp.model.GroupStatus;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.GroupMemberRepository;
import com.smartbillapp.repository.GroupRepository;
import com.smartbillapp.repository.TripVoteRepository;
import com.smartbillapp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TripClosureServiceTest {

    @Mock
    private GroupRepository groupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private TripVoteRepository tripVoteRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TripClosureService tripClosureService;

    @Test
    void initiateClosure_shouldClearOldVotesBeforeStartingFreshVote() {
        Group group = new Group();
        group.setId(7L);
        group.setStatus(GroupStatus.ACTIVE);

        when(groupRepository.findById(7L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroupIdAndUserId(7L, 3L)).thenReturn(true);

        tripClosureService.initiateClosure(7L, 3L);

        verify(tripVoteRepository).deleteByGroupId(7L);
        assertEquals(GroupStatus.CLOSURE_VOTING, group.getStatus());
    }
}
