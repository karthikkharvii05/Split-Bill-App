package com.smartbillapp.controller;

import com.smartbillapp.dto.ExpenseSummaryDTO;
import com.smartbillapp.dto.MemberDTO;
import com.smartbillapp.dto.GroupSummaryDTO;
import com.smartbillapp.dto.SettlementDTO;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.DebtSimplifierService;
import com.smartbillapp.service.ExpenseService;
import com.smartbillapp.service.GroupService;
import com.smartbillapp.service.TripClosureService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import com.smartbillapp.dto.TripVoteDTO;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private final GroupService groupService;
    private final ExpenseService expenseService;
    private final DebtSimplifierService debtSimplifierService;
    private final TripClosureService tripClosureService;

    public GroupController(GroupService groupService,
                           ExpenseService expenseService,
                           DebtSimplifierService debtSimplifierService,
                           TripClosureService tripClosureService) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.debtSimplifierService = debtSimplifierService;
        this.tripClosureService = tripClosureService;
    }

    /** List all groups the logged-in user belongs to */
    @GetMapping
    public ResponseEntity<List<GroupSummaryDTO>> getUserGroups(
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(groupService.getUserGroups(userDetails.getId()));
    }

    /** Create a new group */
    @PostMapping
    public ResponseEntity<?> createGroup(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            String name = body.get("name");
            String description = body.getOrDefault("description", "");
            if (name == null || name.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Group name is required"));
            }
            GroupSummaryDTO created = groupService.createGroup(name, description, userDetails.getId());
            return ResponseEntity.ok(created);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** Get details of a specific group */
    @GetMapping("/{id}")
    public ResponseEntity<?> getGroupDetails(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(groupService.getGroupDetails(id));
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    /** List members of a group */
    @GetMapping("/{id}/members")
    public ResponseEntity<List<MemberDTO>> getGroupMembers(@PathVariable Long id) {
        return ResponseEntity.ok(groupService.getGroupMembers(id));
    }

    /** Add a member to a group by email */
    @PostMapping("/{id}/members")
    public ResponseEntity<?> addMember(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }
            groupService.addMemberToGroup(id, email);
            return ResponseEntity.ok(Map.of("message", "Member added successfully"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    /** Get all expenses for a group (includes paidByName) */
    @GetMapping("/{id}/expenses")
    public ResponseEntity<List<ExpenseSummaryDTO>> getGroupExpenses(@PathVariable Long id) {
        return ResponseEntity.ok(expenseService.getGroupExpensesSummary(id));
    }

    /** Get simplified settlement graph data for a group */
    @GetMapping("/{id}/settlements")
    public ResponseEntity<List<SettlementDTO>> getSettlements(@PathVariable Long id) {
        return ResponseEntity.ok(debtSimplifierService.simplifyDebts(id));
    }

    /** Get voting status of all members for a group */
    @GetMapping("/{id}/votes")
    public ResponseEntity<List<TripVoteDTO>> getVotes(@PathVariable Long id) {
        return ResponseEntity.ok(tripClosureService.getGroupVotes(id));
    }

    /** Initiate a closure vote */
    @PostMapping("/{id}/vote/initiate")
    public ResponseEntity<?> initiateVote(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            tripClosureService.initiateClosure(id, userDetails.getId());
            return ResponseEntity.ok(Map.of("message", "Vote initiated successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /** Cast a vote for group closure */
    @PostMapping("/{id}/vote")
    public ResponseEntity<?> castVote(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            boolean approve = Boolean.TRUE.equals(body.get("approve"));
            tripClosureService.castVote(id, userDetails.getId(), approve);
            return ResponseEntity.ok(Map.of("message", "Vote cast successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}