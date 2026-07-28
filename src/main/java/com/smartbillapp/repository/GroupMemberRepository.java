package com.smartbillapp.repository;

import com.smartbillapp.model.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    boolean existsByGroupIdAndUserId(Long groupId, Long userId);

    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);

    List<GroupMember> findByGroupId(Long groupId);

    // ADD THESE TWO METHODS TO FIX COMPILATION ERRORS IN SERVICE:
    List<GroupMember> findByUserId(Long userId);

    long countByGroupId(Long groupId);
}