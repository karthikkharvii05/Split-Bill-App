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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import com.smartbillapp.dto.TripVoteDTO;

@RestController
@RequestMapping("/api/groups")
public class GroupController {

    private static final Logger log = LoggerFactory.getLogger(GroupController.class);

    private final GroupService groupService;
    private final ExpenseService expenseService;
    private final DebtSimplifierService debtSimplifierService;
    private final TripClosureService tripClosureService;
    private final com.smartbillapp.security.GroupSecurityEvaluator groupSecurityEvaluator;

    public GroupController(GroupService groupService,
                           ExpenseService expenseService,
                           DebtSimplifierService debtSimplifierService,
                           TripClosureService tripClosureService,
                           com.smartbillapp.security.GroupSecurityEvaluator groupSecurityEvaluator) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.debtSimplifierService = debtSimplifierService;
        this.tripClosureService = tripClosureService;
        this.groupSecurityEvaluator = groupSecurityEvaluator;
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

    /** Get filtered expenses for a group (includes pagination metadata) */
    @GetMapping("/{id}/expenses")
    public ResponseEntity<com.smartbillapp.dto.FilteredExpensesDTO> getGroupExpenses(
            @PathVariable Long id,
            @RequestParam(required = false) Long paidByUserId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword) {
        return ResponseEntity.ok(expenseService.getFilteredExpensesSummary(id, paidByUserId, from, to, keyword));
    }

    /** Preview all matching expenses in Excel sheet format before downloading */
    @GetMapping("/{id}/expenses/preview")
    public ResponseEntity<?> previewExpenses(
            @PathVariable Long id,
            @RequestParam(required = false) Long paidByUserId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        if (userDetails == null || !groupSecurityEvaluator.isMember(id, userDetails.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "You do not have permission to preview expenses for this group."));
        }

        try {
            List<com.smartbillapp.model.Expense> expenses =
                    expenseService.getFilteredExpensesForExport(id, paidByUserId, from, to, keyword);
            String filename = "smart-bill-expenses-"
                    + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE)
                    + ".xlsx";

            com.smartbillapp.dto.ExcelPreviewDTO preview =
                    com.smartbillapp.util.ExcelExporter.buildExcelPreview(expenses, filename);
            return ResponseEntity.ok(preview);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to build Excel preview: " + e.getMessage()));
        }
    }

    /** Export all matching expenses for a group to Excel */
    @GetMapping({"/{id}/expenses/export", "/groups/{id}/expenses/export"})
    public ResponseEntity<byte[]> exportExpenses(
            @PathVariable Long id,
            @RequestParam(required = false) Long paidByUserId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        if (userDetails == null || !groupSecurityEvaluator.isMember(id, userDetails.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }

        try {
            List<com.smartbillapp.model.Expense> expenses = expenseService.getFilteredExpensesForExport(id, paidByUserId, from, to, keyword);
            byte[] excelBytes = com.smartbillapp.util.ExcelExporter.exportExpensesToExcel(expenses);

            String filename = "smart-bill-expenses-" + java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE) + ".xlsx";

            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDisposition(org.springframework.http.ContentDisposition.attachment().filename(filename).build());
            headers.setContentLength(excelBytes.length);

            return new ResponseEntity<>(excelBytes, headers, org.springframework.http.HttpStatus.OK);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /** Get simplified settlement graph data for a group */
    @GetMapping("/{id}/settlements")
    public ResponseEntity<?> getSettlements(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails != null && !groupSecurityEvaluator.isMember(id, userDetails.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "You do not have access to this group's settlements."));
        }
        try {
            return ResponseEntity.ok(debtSimplifierService.simplifyDebts(id));
        } catch (Exception e) {
            log.error("Failed to calculate settlements for group {}: {}", id, e.getMessage(), e);
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to calculate settlements: " + e.getMessage()));
        }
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

    /** Delete a group — admin only. Cascades to all related data. */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteGroup(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not authenticated"));
        }
        try {
            groupService.deleteGroup(id, userDetails.getId());
            return ResponseEntity.ok(Map.of("message", "Group deleted successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(403).body(Map.of("error", e.getMessage()));
        } catch (com.smartbillapp.exception.ResourceNotFoundException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Failed to delete group: " + e.getMessage()));
        }
    }

    /** Remove a member from a group — admin only */
    @DeleteMapping("/{groupId}/members/{userId}")
    public ResponseEntity<?> removeMember(
            @PathVariable Long groupId,
            @PathVariable Long userId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not authenticated"));
        }
        try {
            groupService.removeMemberFromGroup(groupId, userId, userDetails.getId());
            return ResponseEntity.ok(Map.of("message", "Member removed successfully"));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(403).body(Map.of("error", ex.getMessage()));
        } catch (com.smartbillapp.exception.ResourceNotFoundException ex) {
            return ResponseEntity.status(404).body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", "Failed to remove member: " + ex.getMessage()));
        }
    }
}