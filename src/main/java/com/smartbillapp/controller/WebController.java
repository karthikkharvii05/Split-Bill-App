package com.smartbillapp.controller;

import com.smartbillapp.dto.GroupSummaryDTO;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.GroupService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class WebController {

    private final GroupService groupService;

    public WebController(GroupService groupService) {
        this.groupService = groupService;
    }

    @GetMapping({"/"})
    public String root(@AuthenticationPrincipal CustomUserDetails userDetails, Model model) {
        if (userDetails != null) {
            // Logged-in user → show dashboard
            List<GroupSummaryDTO> groups = groupService.getUserGroups(userDetails.getId());
            model.addAttribute("groups", groups);
            model.addAttribute("currentUser", userDetails.getUser());
            return "index";
        }
        // Guest → show landing page
        return "landing";
    }

    @GetMapping({"/index", "/dashboard"})
    public String dashboard(Model model, @AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails != null) {
            List<GroupSummaryDTO> groups = groupService.getUserGroups(userDetails.getId());
            model.addAttribute("groups", groups);
            model.addAttribute("currentUser", userDetails.getUser());
        }
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    @GetMapping("/landing")
    public String landing() {
        return "landing";
    }

    @GetMapping("/forgot-password")
    public String forgotPassword() {
        return "forgot-password";
    }

    @GetMapping({"/groups/{id}", "/group-details"})
    public String groupDetails(@PathVariable(required = false) Long id,
                               @RequestParam(name = "id", required = false) Long paramId,
                               Model model) {
        Long groupId = id != null ? id : paramId;
        if (groupId != null) {
            try {
                GroupSummaryDTO group = groupService.getGroupDetails(groupId);
                model.addAttribute("group", group);
            } catch (Exception e) {
                // Return view, dynamic JS will handle/report missing group
            }
        }
        return "group-details";
    }
}
