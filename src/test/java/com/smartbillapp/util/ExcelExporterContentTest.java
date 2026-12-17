package com.smartbillapp.util;

import com.smartbillapp.model.Expense;
import com.smartbillapp.model.Group;
import com.smartbillapp.model.SplitType;
import com.smartbillapp.model.User;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validates the content of the Excel workbook produced by ExcelExporter:
 * header row, data rows, SUM formula, numeric cells, column count, etc.
 */
class ExcelExporterContentTest {

    // ─── helpers ─────────────────────────────────────────────────────────────

    private Expense buildExpense(long id, String desc, String amount, User paidBy) throws Exception {
        Expense e = new Expense(desc, new BigDecimal(amount), new Group(), paidBy, SplitType.EQUAL);
        e.setId(id);
        // Inject createdAt via reflection (field is set by @PrePersist in real app)
        Field createdAtField = Expense.class.getDeclaredField("createdAt");
        createdAtField.setAccessible(true);
        createdAtField.set(e, LocalDateTime.of(2026, 5, 10, 12, 0));
        return e;
    }

    private User buildUser(long id, String name) {
        User u = new User(name + "@test.com", "hashed", name);
        u.setId(id);
        return u;
    }

    private Workbook parseWorkbook(byte[] bytes) throws IOException {
        return new XSSFWorkbook(new ByteArrayInputStream(bytes));
    }

    // ─── tests ───────────────────────────────────────────────────────────────

    @Test
    void export_emptyList_producesHeaderOnlySheet() throws IOException {
        byte[] bytes = ExcelExporter.exportExpensesToExcel(Collections.emptyList());

        assertNotNull(bytes);
        assertTrue(bytes.length > 0, "Workbook bytes must not be empty even for zero rows");

        try (Workbook wb = parseWorkbook(bytes)) {
            Sheet sheet = wb.getSheet("Expenses");
            assertNotNull(sheet, "Sheet named 'Expenses' must exist");

            Row header = sheet.getRow(0);
            assertNotNull(header, "Header row must exist even for empty list");
            assertEquals("ID", header.getCell(0).getStringCellValue());
            assertEquals("Description", header.getCell(1).getStringCellValue());
            assertEquals("Amount (₹)", header.getCell(2).getStringCellValue());
            assertEquals("Paid By", header.getCell(3).getStringCellValue());
            assertEquals("Date", header.getCell(4).getStringCellValue());

            // No data rows (row 1 should be null or not exist)
            assertNull(sheet.getRow(1), "No data rows expected for empty list");
        }
    }

    @Test
    void export_singleExpense_dataRowMatchesInput() throws Exception {
        User alice = buildUser(1L, "Alice");
        Expense e = buildExpense(42L, "Hotel", "1500.00", alice);

        byte[] bytes = ExcelExporter.exportExpensesToExcel(List.of(e));

        try (Workbook wb = parseWorkbook(bytes)) {
            Sheet sheet = wb.getSheet("Expenses");
            Row dataRow = sheet.getRow(1);
            assertNotNull(dataRow, "Data row at index 1 must exist");

            // ID column (numeric)
            assertEquals(42.0, dataRow.getCell(0).getNumericCellValue(), 0.001);
            // Description
            assertEquals("Hotel", dataRow.getCell(1).getStringCellValue());
            // Amount (numeric)
            assertEquals(1500.0, dataRow.getCell(2).getNumericCellValue(), 0.001);
            // Paid By
            assertEquals("Alice", dataRow.getCell(3).getStringCellValue());
            // Date (formatted string)
            assertEquals("10-05-2026", dataRow.getCell(4).getStringCellValue());
        }
    }

    @Test
    void export_multipleExpenses_totalRowHasSumFormula() throws Exception {
        User bob = buildUser(2L, "Bob");
        List<Expense> expenses = new ArrayList<>();
        expenses.add(buildExpense(1L, "Dinner", "300.00", bob));
        expenses.add(buildExpense(2L, "Taxi",   "150.00", bob));
        expenses.add(buildExpense(3L, "Petrol", "200.00", bob));

        byte[] bytes = ExcelExporter.exportExpensesToExcel(expenses);

        try (Workbook wb = parseWorkbook(bytes)) {
            Sheet sheet = wb.getSheet("Expenses");

            // Row 0 = header, rows 1-3 = data, row 4 = total
            Row totalRow = sheet.getRow(4);
            assertNotNull(totalRow, "Total row must exist after the last data row");

            Cell labelCell = totalRow.getCell(1);
            assertEquals("Total", labelCell.getStringCellValue());

            Cell formulaCell = totalRow.getCell(2);
            assertEquals(CellType.FORMULA, formulaCell.getCellType());
            // Formula should sum from C2 to C4 (rows 2–4 in 1-based Excel notation)
            assertEquals("SUM(C2:C4)", formulaCell.getCellFormula());
        }
    }

    @Test
    void export_formulaInjectionInDescription_isPrefixedWithApostrophe() throws Exception {
        User carol = buildUser(3L, "Carol");
        Expense malicious = buildExpense(99L, "=MALICIOUS()", "100.00", carol);

        byte[] bytes = ExcelExporter.exportExpensesToExcel(List.of(malicious));

        try (Workbook wb = parseWorkbook(bytes)) {
            Sheet sheet = wb.getSheet("Expenses");
            // ExcelExporter.sanitizeForFormulaInjection prepends apostrophe
            String desc = sheet.getRow(1).getCell(1).getStringCellValue();
            assertTrue(desc.startsWith("'"), "Formula-injection string must be prefixed with apostrophe");
        }
    }

    @Test
    void export_nullPaidBy_usesEmptyString() throws Exception {
        // Construct expense with null paidBy to test null-safety guard
        Expense e = new Expense("NoPayer", new BigDecimal("50.00"), new Group(), null, SplitType.EQUAL);
        e.setId(5L);
        // createdAt stays null → date cell should also be empty

        // ExcelExporter has a null-check: getPaidBy() != null ? ... : ""
        byte[] bytes = ExcelExporter.exportExpensesToExcel(List.of(e));

        try (Workbook wb = parseWorkbook(bytes)) {
            Sheet sheet = wb.getSheet("Expenses");
            Row row = sheet.getRow(1);
            assertEquals("", row.getCell(3).getStringCellValue(), "Null paidBy must produce empty string cell");
            assertEquals("", row.getCell(4).getStringCellValue(), "Null createdAt must produce empty string cell");
        }
    }

    @Test
    void export_returnsValidXlsxBytes() throws IOException {
        byte[] bytes = ExcelExporter.exportExpensesToExcel(Collections.emptyList());
        // XLSX magic bytes: PK\x03\x04 (ZIP header)
        assertEquals(0x50, bytes[0] & 0xFF, "First byte should be 'P' (ZIP/XLSX magic)");
        assertEquals(0x4B, bytes[1] & 0xFF, "Second byte should be 'K' (ZIP/XLSX magic)");
    }

    @Test
    void buildExcelPreview_multipleExpenses_evaluatesSumFormulaAndMatchesWorkbook() throws Exception {
        User alice = buildUser(1L, "Alice");
        List<Expense> expenses = List.of(
                buildExpense(10L, "Hotel", "1250.50", alice),
                buildExpense(11L, "=CMD()", "249.50", alice)
        );

        com.smartbillapp.dto.ExcelPreviewDTO preview =
                ExcelExporter.buildExcelPreview(expenses, "smart-bill-expenses-test.xlsx");

        assertEquals("smart-bill-expenses-test.xlsx", preview.getFileName());
        assertEquals("Expenses", preview.getSheetName());
        assertEquals(List.of("ID", "Description", "Amount (₹)", "Paid By", "Date"), preview.getHeaders());
        assertEquals(2, preview.getTotalRecords());
        assertEquals("1,500.00", preview.getTotalAmountFormatted());

        // 2 data rows + 1 total row = 3 rows
        assertEquals(3, preview.getRows().size());

        // Check formula injection sanitization in row 2 (index 1)
        assertEquals("'=CMD()", preview.getRows().get(1).getCells().get(1).getDisplayValue());

        // Check total row (row 4 in Excel -> index 2)
        com.smartbillapp.dto.ExcelPreviewDTO.ExcelRowDTO totalRow = preview.getRows().get(2);
        assertTrue(totalRow.isTotalRow());
        assertEquals(4, totalRow.getRowNumber());
        assertEquals("Total", totalRow.getCells().get(1).getDisplayValue());
        assertEquals("1,500.00", totalRow.getCells().get(2).getDisplayValue());
        assertEquals("=SUM(C2:C3)", totalRow.getCells().get(2).getFormula());
        assertEquals("C4", totalRow.getCells().get(2).getRef());
    }

    @Test
    void buildExcelPreview_emptyList_returnsHeadersOnlyAndZeroTotal() throws IOException {
        com.smartbillapp.dto.ExcelPreviewDTO preview =
                ExcelExporter.buildExcelPreview(Collections.emptyList(), "empty.xlsx");

        assertEquals(0, preview.getTotalRecords());
        assertEquals("0.00", preview.getTotalAmountFormatted());
        assertTrue(preview.getRows().isEmpty());
        assertEquals(5, preview.getHeaders().size());
    }
}
