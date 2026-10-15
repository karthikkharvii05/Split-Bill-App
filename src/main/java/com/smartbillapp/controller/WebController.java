package com.smartbillapp.controller;

import com.smartbillapp.dto.FilteredExpensesDTO;
import com.smartbillapp.dto.GroupSummaryDTO;
import com.smartbillapp.dto.MemberDTO;
import com.smartbillapp.model.Expense;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.security.GroupSecurityEvaluator;
import com.smartbillapp.service.ExpenseService;
import com.smartbillapp.service.GroupService;
import com.smartbillapp.util.ExcelExporter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;


import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
public class WebController {

    private static final Logger log = LoggerFactory.getLogger(WebController.class);

    private final GroupService groupService;
    private final ExpenseService expenseService;
    private final GroupSecurityEvaluator groupSecurityEvaluator;

    public WebController(GroupService groupService,
                         ExpenseService expenseService,
                         GroupSecurityEvaluator groupSecurityEvaluator) {
        this.groupService = groupService;
        this.expenseService = expenseService;
        this.groupSecurityEvaluator = groupSecurityEvaluator;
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
                               @RequestParam(name = "paidByUserId", required = false) Long paidByUserId,
                               @RequestParam(name = "from", required = false) String from,
                               @RequestParam(name = "to", required = false) String to,
                               @RequestParam(name = "keyword", required = false) String keyword,
                               @AuthenticationPrincipal CustomUserDetails userDetails,
                               Model model) {
        Long groupId = id != null ? id : paramId;
        if (groupId != null) {
            if (userDetails != null && !groupSecurityEvaluator.isMember(groupId, userDetails.getId())) {
                return "redirect:/?error=forbidden";
            }
            try {
                GroupSummaryDTO group = groupService.getGroupDetails(groupId);
                model.addAttribute("group", group);
                model.addAttribute("groupId", groupId);

                List<MemberDTO> members = groupService.getGroupMembers(groupId);
                model.addAttribute("members", members);

                FilteredExpensesDTO filteredExpenses = expenseService.getFilteredExpensesSummary(groupId, paidByUserId, from, to, keyword);
                model.addAttribute("filteredExpenses", filteredExpenses);
                model.addAttribute("expenses", filteredExpenses.getExpenses());
                model.addAttribute("totalCount", filteredExpenses.getTotalMatchingCount());
                model.addAttribute("totalGroupCount", filteredExpenses.getTotalGroupCount());
                model.addAttribute("hasMore", filteredExpenses.isHasMore());
                model.addAttribute("moreCount", filteredExpenses.getMoreCount());

                model.addAttribute("selectedPaidByUserId", paidByUserId);
                model.addAttribute("filterFrom", from);
                model.addAttribute("filterTo", to);
                model.addAttribute("filterKeyword", keyword);

            } catch (Exception e) {
                // Return view, dynamic JS will handle/report missing group
            }
        }
        return "group-details";
    }

    @GetMapping({"/groups/{id}/expenses/export", "/group-details/expenses/export"})
    public ResponseEntity<byte[]> exportGroupExpenses(
            @PathVariable(name = "id", required = false) Long pathId,
            @RequestParam(name = "id", required = false) Long queryId,
            @RequestParam(required = false) Long paidByUserId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String keyword,
            @AuthenticationPrincipal CustomUserDetails userDetails) {

        Long id = pathId != null ? pathId : queryId;
        if (id == null) {
            return ResponseEntity.badRequest().build();
        }

        if (userDetails == null || !groupSecurityEvaluator.isMember(id, userDetails.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        try {
            List<Expense> expenses = expenseService.getFilteredExpensesForExport(id, paidByUserId, from, to, keyword);
            byte[] excelBytes = ExcelExporter.exportExpensesToExcel(expenses);

            String filename = "smart-bill-expenses-" + LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) + ".xlsx";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"");
            headers.setContentLength(excelBytes.length);

            return new ResponseEntity<>(excelBytes, headers, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Excel export failed for group {}: {}", id, e.getMessage(), e);
            String errorMsg = "Export failed: " + e.getClass().getSimpleName() + ": " + e.getMessage();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(errorMsg.getBytes());
        }
    }
}
