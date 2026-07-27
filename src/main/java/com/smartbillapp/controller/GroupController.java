package com.smartbillapp.controller;

import com.smartbillapp.dto.GroupSummaryDTO;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.GroupService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/groups")
public class GroupController {

    private final GroupService groupService;

    public GroupController(GroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping
    public String listUserGroups(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        model.addAttribute("groups", groupService.getUserGroups(userDetails.getId()));
        return "index";
    }

    @PostMapping("/create")
    public String createGroup(@RequestParam String name,
                              @RequestParam(required = false) String description,
                              @AuthenticationPrincipal CustomUserDetails userDetails) {
        groupService.createGroup(name, description, userDetails.getId());
        return "redirect:/groups";
    }

    @GetMapping("/{id}")
    public String viewGroupDetails(@PathVariable Long id, Model model) {
        GroupSummaryDTO group = groupService.getGroupDetails(id);
        model.addAttribute("group", group);
        return "group-details";
    }

    @PostMapping("/{id}/add-member")
    public String addMember(@PathVariable Long id, @RequestParam String email) {
        groupService.addMemberToGroup(id, email);
        return "redirect:/groups/" + id;
    }
}