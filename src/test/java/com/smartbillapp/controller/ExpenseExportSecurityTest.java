package com.smartbillapp.controller;

import com.smartbillapp.model.Expense;
import com.smartbillapp.model.Group;
import com.smartbillapp.model.User;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.security.GroupSecurityEvaluator;
import com.smartbillapp.service.ExpenseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExpenseExportSecurityTest {

    @Mock
    private ExpenseService expenseService;

    @Mock
    private GroupSecurityEvaluator groupSecurityEvaluator;

    @Mock
    private com.smartbillapp.service.GroupService groupService;

    @Mock
    private com.smartbillapp.service.DebtSimplifierService debtSimplifierService;

    @Mock
    private com.smartbillapp.service.TripClosureService tripClosureService;

    @InjectMocks
    private WebController webController;

    @InjectMocks
    private GroupController groupController;

    private CustomUserDetails memberUser;
    private CustomUserDetails nonMemberUser;

    @BeforeEach
    void setUp() {
        User member = new User("member@test.com", "password", "Group Member");
        member.setId(100L);
        memberUser = new CustomUserDetails(member);

        User nonMember = new User("nonmember@test.com", "password", "Non Member");
        nonMember.setId(200L);
        nonMemberUser = new CustomUserDetails(nonMember);

        lenient().when(groupSecurityEvaluator.isMember(1L, 100L)).thenReturn(true);
        lenient().when(groupSecurityEvaluator.isMember(1L, 200L)).thenReturn(false);

        Expense expense = new Expense("Test Expense", new BigDecimal("250.00"), new Group(), member, com.smartbillapp.model.SplitType.EQUAL);
        expense.setId(1L);
        lenient().when(expenseService.getFilteredExpensesForExport(eq(1L), any(), any(), any(), any()))
                .thenReturn(List.of(expense));
    }

    @Test
    void exportGroupExpenses_asGroupMember_shouldReturn200AndExcelFile() {
        ResponseEntity<byte[]> response = webController.exportGroupExpenses(1L, null, null, null, null, null, memberUser);
        
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().length > 0);
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", 
                response.getHeaders().getContentType().toString());
    }

    @Test
    void exportGroupExpenses_asNonGroupMember_shouldReturn403Forbidden() {
        ResponseEntity<byte[]> response = webController.exportGroupExpenses(1L, null, null, null, null, null, nonMemberUser);
        
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNull(response.getBody());
    }

    @Test
    void previewExpenses_asGroupMember_shouldReturn200WithPreviewData() {
        ResponseEntity<?> response = groupController.previewExpenses(1L, null, null, null, null, memberUser);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertInstanceOf(com.smartbillapp.dto.ExcelPreviewDTO.class, response.getBody());
        com.smartbillapp.dto.ExcelPreviewDTO preview = (com.smartbillapp.dto.ExcelPreviewDTO) response.getBody();
        assertEquals(1, preview.getTotalRecords());
        assertEquals("250.00", preview.getTotalAmountFormatted());
    }

    @Test
    void previewExpenses_asNonGroupMember_shouldReturn403Forbidden() {
        ResponseEntity<?> response = groupController.previewExpenses(1L, null, null, null, null, nonMemberUser);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }

    @Test
    void getSettlements_asGroupMember_shouldReturn200WithSettlements() {
        List<com.smartbillapp.dto.SettlementDTO> mockSettlements = List.of(
                new com.smartbillapp.dto.SettlementDTO(2L, "Bob", 1L, "Alice", new BigDecimal("100.00"))
        );
        lenient().when(debtSimplifierService.simplifyDebts(1L)).thenReturn(mockSettlements);

        ResponseEntity<?> response = groupController.getSettlements(1L, memberUser);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(mockSettlements, response.getBody());
    }

    @Test
    void getSettlements_asNonGroupMember_shouldReturn403Forbidden() {
        ResponseEntity<?> response = groupController.getSettlements(1L, nonMemberUser);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
    }
}
