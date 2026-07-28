package com.smartbillapp.controller;

import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.TripClosureService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups/{groupId}/vote")
public class VoteController {

    private final TripClosureService tripClosureService;

    public VoteController(TripClosureService tripClosureService) {
        this.tripClosureService = tripClosureService;
    }

    @PostMapping("/initiate")
    public String initiateClosure(@PathVariable Long groupId,
                                  @AuthenticationPrincipal CustomUserDetails userDetails) {
        tripClosureService.initiateClosure(groupId, userDetails.getId());
        return "redirect:/groups/" + groupId;
    }

    @PostMapping
    public String castVote(@PathVariable Long groupId,
                           @RequestParam boolean approve,
                           @AuthenticationPrincipal CustomUserDetails userDetails) {
        tripClosureService.castVote(groupId, userDetails.getId(), approve);
        return "redirect:/groups/" + groupId;
    }
}