package com.kasho.app.data

import com.kasho.app.data.export.CsvExporter
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExporterTest {
    @Test fun escapesSpecialCharacters() {
        assertEquals("plain", CsvExporter.escape("plain"))
        assertEquals("\"a,b\"", CsvExporter.escape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvExporter.escape("say \"hi\""))
        assertEquals("\"line\nbreak\"", CsvExporter.escape("line\nbreak"))
    }

    @Test fun neutralizesFormulaInjectionButKeepsNegativeNumbers() {
        assertEquals("'=SUM(A1)", CsvExporter.escape("=SUM(A1)"))
        assertEquals("'@cmd", CsvExporter.escape("@cmd"))
        assertEquals("-12.50", CsvExporter.escape("-12.50"))
    }
}
