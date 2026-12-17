package com.smartbillapp.util;

import com.smartbillapp.dto.ExcelPreviewDTO;
import com.smartbillapp.dto.ExcelPreviewDTO.ExcelCellDTO;
import com.smartbillapp.dto.ExcelPreviewDTO.ExcelRowDTO;
import com.smartbillapp.model.Expense;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExcelExporter {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final List<String> COLUMN_LETTERS = List.of("A", "B", "C", "D", "E");

    /**
     * Prevents CSV/Excel formula injection by prefixing strings that start with =, +, -, or @ with an apostrophe.
     */
    public static String sanitizeForFormulaInjection(String text) {
        if (text == null) {
            return "";
        }
        if (text.startsWith("=") || text.startsWith("+") || text.startsWith("-") || text.startsWith("@")) {
            return "'" + text;
        }
        return text;
    }

    public static byte[] exportExpensesToExcel(List<Expense> expenses) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Expenses");

            // Freeze header row
            sheet.createFreezePane(0, 1);

            // Create styles
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            CellStyle headerCellStyle = workbook.createCellStyle();
            headerCellStyle.setFont(headerFont);

            CellStyle amountCellStyle = workbook.createCellStyle();
            DataFormat dataFormat = workbook.createDataFormat();
            amountCellStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            CellStyle boldAmountCellStyle = workbook.createCellStyle();
            boldAmountCellStyle.setFont(headerFont);
            boldAmountCellStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            // Header row
            Row headerRow = sheet.createRow(0);
            String[] columns = {"ID", "Description", "Amount (₹)", "Paid By", "Date"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerCellStyle);
            }

            int rowIdx = 1;
            for (Expense expense : expenses) {
                Row row = sheet.createRow(rowIdx++);

                // ID
                row.createCell(0).setCellValue(expense.getId() != null ? expense.getId() : 0);

                // Description (sanitized)
                String desc = sanitizeForFormulaInjection(expense.getDescription());
                row.createCell(1).setCellValue(desc);

                // Amount (₹) - numeric cell with #,##0.00 format
                Cell amountCell = row.createCell(2);
                BigDecimal amount = expense.getTotalAmount() != null ? expense.getTotalAmount() : BigDecimal.ZERO;
                amountCell.setCellValue(amount.doubleValue());
                amountCell.setCellStyle(amountCellStyle);

                // Paid By (sanitized)
                String paidBy = expense.getPaidBy() != null ? sanitizeForFormulaInjection(expense.getPaidBy().getFullName()) : "";
                row.createCell(3).setCellValue(paidBy);

                // Date (dd-MM-yyyy)
                String dateStr = "";
                if (expense.getCreatedAt() != null) {
                    dateStr = expense.getCreatedAt().format(DATE_FORMATTER);
                }
                row.createCell(4).setCellValue(dateStr);
            }

            // Total row if there are records or even for empty sheet (Total row with formula if >0 rows)
            if (!expenses.isEmpty()) {
                Row totalRow = sheet.createRow(rowIdx);

                Cell totalLabelCell = totalRow.createCell(1);
                totalLabelCell.setCellValue("Total");
                totalLabelCell.setCellStyle(headerCellStyle);

                Cell totalFormulaCell = totalRow.createCell(2);
                // Formula SUM(C2:C{rowIdx})
                String formula = String.format("SUM(C2:C%d)", rowIdx);
                totalFormulaCell.setCellFormula(formula);
                totalFormulaCell.setCellStyle(boldAmountCellStyle);
            }

            // Auto-size columns
            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    /**
     * Generates the exact .xlsx workbook in memory and parses it with Apache POI's
     * DataFormatter + FormulaEvaluator so the interactive UI preview matches the
     * downloadable Excel file cell-for-cell.
     */
    public static ExcelPreviewDTO buildExcelPreview(List<Expense> expenses, String fileName) throws IOException {
        byte[] xlsxBytes = exportExpensesToExcel(expenses);

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = workbook.getSheet("Expenses");
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            DataFormatter formatter = new DataFormatter(Locale.US);

            List<String> headers = new ArrayList<>();
            Row headerRow = sheet.getRow(0);
            int colCount = COLUMN_LETTERS.size();
            for (int c = 0; c < colCount; c++) {
                Cell cell = headerRow != null ? headerRow.getCell(c) : null;
                headers.add(cell != null ? formatter.formatCellValue(cell, evaluator) : "");
            }

            List<ExcelRowDTO> previewRows = new ArrayList<>();
            String totalAmountFormatted = "0.00";
            int lastRowNum = sheet.getLastRowNum();

            for (int r = 1; r <= lastRowNum; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }

                boolean isTotalRow = !expenses.isEmpty() && r == lastRowNum;
                int excelRowNumber = r + 1; // 1-based Excel row index
                List<ExcelCellDTO> cells = new ArrayList<>();

                for (int c = 0; c < colCount; c++) {
                    String ref = COLUMN_LETTERS.get(c) + excelRowNumber;
                    Cell cell = row.getCell(c);

                    if (cell == null) {
                        cells.add(new ExcelCellDTO(ref, "", null, "EMPTY", isTotalRow, c == 0 || c == 2));
                        continue;
                    }

                    String displayValue = formatter.formatCellValue(cell, evaluator);
                    String formula = cell.getCellType() == CellType.FORMULA ? "=" + cell.getCellFormula() : null;
                    String type = switch (cell.getCellType()) {
                        case NUMERIC -> "NUMBER";
                        case FORMULA -> "FORMULA";
                        case STRING -> (c == 4 ? "DATE" : "TEXT");
                        default -> "EMPTY";
                    };
                    boolean rightAligned = (c == 0 || c == 2);

                    if (isTotalRow && c == 2) {
                        totalAmountFormatted = displayValue;
                    }

                    cells.add(new ExcelCellDTO(ref, displayValue, formula, type, isTotalRow, rightAligned));
                }

                previewRows.add(new ExcelRowDTO(excelRowNumber, isTotalRow, cells));
            }

            return new ExcelPreviewDTO(
                    fileName,
                    sheet.getSheetName(),
                    COLUMN_LETTERS,
                    headers,
                    previewRows,
                    expenses.size(),
                    totalAmountFormatted
            );
        }
    }
}
