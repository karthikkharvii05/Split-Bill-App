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

    @GetMapping({"/", "/index", "/dashboard"})
    public String index(Model model, @AuthenticationPrincipal CustomUserDetails userDetails) {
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
