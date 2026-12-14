package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticFormattingTest {
    @Test
    fun formatsBytesAcrossUnits() {
        assertEquals("0 B", DiagnosticFormatting.formatBytes(0))
        assertEquals("1.0 KB", DiagnosticFormatting.formatBytes(1024))
        assertEquals("1.0 MB", DiagnosticFormatting.formatBytes(1024L * 1024L))
    }

    @Test
    fun percentageIsBoundedAndHandlesInvalidTotals() {
        assertEquals(0, DiagnosticFormatting.percent(1, 0))
        assertEquals(0, DiagnosticFormatting.percent(-10, 100))
        assertEquals(100, DiagnosticFormatting.percent(150, 100))
        assertEquals(25, DiagnosticFormatting.percent(1, 4))
    }
}
