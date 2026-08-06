package com.smartbillapp.controller;

import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.TripClosureService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.smartbillapp.dto.TripVoteDTO;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/groups/{groupId}/vote")
public class VoteController {

    private final TripClosureService tripClosureService;

    public VoteController(TripClosureService tripClosureService) {
        this.tripClosureService = tripClosureService;
    }

    @GetMapping
    public ResponseEntity<List<TripVoteDTO>> getVotes(@PathVariable Long groupId) {
        return ResponseEntity.ok(tripClosureService.getGroupVotes(groupId));
    }

    @PostMapping("/initiate")
    public ResponseEntity<?> initiateClosure(
            @PathVariable Long groupId,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            tripClosureService.initiateClosure(groupId, userDetails.getId());
            return ResponseEntity.ok(Map.of("message", "Closure vote initiated"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> castVote(
            @PathVariable Long groupId,
            @RequestParam boolean approve,
            @AuthenticationPrincipal CustomUserDetails userDetails) {
        try {
            tripClosureService.castVote(groupId, userDetails.getId(), approve);
            return ResponseEntity.ok(Map.of("message", "Vote cast successfully"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}