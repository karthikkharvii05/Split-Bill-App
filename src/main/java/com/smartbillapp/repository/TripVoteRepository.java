package com.smartbillapp.repository;

import com.smartbillapp.model.TripVote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TripVoteRepository extends JpaRepository<TripVote, Long> {

    List<TripVote> findByGroupId(Long groupId);

    Optional<TripVote> findByGroupIdAndUserId(Long groupId, Long userId);

    long countByGroupIdAndApprovedTrue(Long groupId);

    void deleteByGroupId(Long groupId);
}