package com.smartbillapp.dto;

import java.util.List;

/**
 * Structured representation of the generated Excel workbook for interactive in-browser preview.
 * Mirrors the exact sheets, columns, formatted cell values, and Excel formulas produced by ExcelExporter.
 */
public class ExcelPreviewDTO {

    private String fileName;
    private String sheetName;
    private List<String> columnLetters;
    private List<String> headers;
    private List<ExcelRowDTO> rows;
    private int totalRecords;
    private String totalAmountFormatted;

    public ExcelPreviewDTO() {
    }

    public ExcelPreviewDTO(String fileName,
                           String sheetName,
                           List<String> columnLetters,
                           List<String> headers,
                           List<ExcelRowDTO> rows,
                           int totalRecords,
                           String totalAmountFormatted) {
        this.fileName = fileName;
        this.sheetName = sheetName;
        this.columnLetters = columnLetters;
        this.headers = headers;
        this.rows = rows;
        this.totalRecords = totalRecords;
        this.totalAmountFormatted = totalAmountFormatted;
    }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getSheetName() { return sheetName; }
    public void setSheetName(String sheetName) { this.sheetName = sheetName; }

    public List<String> getColumnLetters() { return columnLetters; }
    public void setColumnLetters(List<String> columnLetters) { this.columnLetters = columnLetters; }

    public List<String> getHeaders() { return headers; }
    public void setHeaders(List<String> headers) { this.headers = headers; }

    public List<ExcelRowDTO> getRows() { return rows; }
    public void setRows(List<ExcelRowDTO> rows) { this.rows = rows; }

    public int getTotalRecords() { return totalRecords; }
    public void setTotalRecords(int totalRecords) { this.totalRecords = totalRecords; }

    public String getTotalAmountFormatted() { return totalAmountFormatted; }
    public void setTotalAmountFormatted(String totalAmountFormatted) { this.totalAmountFormatted = totalAmountFormatted; }

    public static class ExcelRowDTO {
        private int rowNumber;
        private boolean totalRow;
        private List<ExcelCellDTO> cells;

        public ExcelRowDTO() {
        }

        public ExcelRowDTO(int rowNumber, boolean totalRow, List<ExcelCellDTO> cells) {
            this.rowNumber = rowNumber;
            this.totalRow = totalRow;
            this.cells = cells;
        }

        public int getRowNumber() { return rowNumber; }
        public void setRowNumber(int rowNumber) { this.rowNumber = rowNumber; }

        public boolean isTotalRow() { return totalRow; }
        public void setTotalRow(boolean totalRow) { this.totalRow = totalRow; }

        public List<ExcelCellDTO> getCells() { return cells; }
        public void setCells(List<ExcelCellDTO> cells) { this.cells = cells; }
    }

    public static class ExcelCellDTO {
        private String ref;
        private String displayValue;
        private String formula;
        private String type;
        private boolean bold;
        private boolean rightAligned;

        public ExcelCellDTO() {
        }

        public ExcelCellDTO(String ref, String displayValue, String formula, String type, boolean bold, boolean rightAligned) {
            this.ref = ref;
            this.displayValue = displayValue;
            this.formula = formula;
            this.type = type;
            this.bold = bold;
            this.rightAligned = rightAligned;
        }

        public String getRef() { return ref; }
        public void setRef(String ref) { this.ref = ref; }

        public String getDisplayValue() { return displayValue; }
        public void setDisplayValue(String displayValue) { this.displayValue = displayValue; }

        public String getFormula() { return formula; }
        public void setFormula(String formula) { this.formula = formula; }

        public String getType() { return type; }
        public void setType(String type) { this.type = type; }

        public boolean isBold() { return bold; }
        public void setBold(boolean bold) { this.bold = bold; }

        public boolean isRightAligned() { return rightAligned; }
        public void setRightAligned(boolean rightAligned) { this.rightAligned = rightAligned; }
    }
}
