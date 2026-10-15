package com.smartbillapp.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExcelExporterTest {

    @Test
    void sanitizeForFormulaInjection_shouldPrefixApostropheForFormulaTriggers() {
        assertEquals("'=SUM(A1:A10)", ExcelExporter.sanitizeForFormulaInjection("=SUM(A1:A10)"));
        assertEquals("'+12345", ExcelExporter.sanitizeForFormulaInjection("+12345"));
        assertEquals("'-CMD", ExcelExporter.sanitizeForFormulaInjection("-CMD"));
        assertEquals("'@SUM", ExcelExporter.sanitizeForFormulaInjection("@SUM"));
    }

    @Test
    void sanitizeForFormulaInjection_shouldNotPrefixNormalText() {
        assertEquals("Normal Dinner Expense", ExcelExporter.sanitizeForFormulaInjection("Normal Dinner Expense"));
        assertEquals("100.50", ExcelExporter.sanitizeForFormulaInjection("100.50"));
        assertEquals("", ExcelExporter.sanitizeForFormulaInjection(""));
        assertEquals("", ExcelExporter.sanitizeForFormulaInjection(null));
    }
}
