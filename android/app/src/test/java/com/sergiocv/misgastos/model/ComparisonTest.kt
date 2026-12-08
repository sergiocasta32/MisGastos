package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Espacio de no separación: el que va antes de "%" y de "€" (no se ve, por eso se escribe así). */
private const val N = " "

class ComparisonTest {

    private val november = Period(ViewMode.MONTH, LocalDate.of(2026, 11, 1))
    private val year2025 = Period(ViewMode.YEAR, LocalDate.of(2025, 1, 1))

    @Test
    fun bothZero_noLine() {
        assertNull(compareTotals(0, 0, november))
    }

    @Test
    fun previousZero_noExpensesIn() {
        assertEquals(Comparison("Sin gastos en noviembre", Trend.SAME), compareTotals(500, 0, november))
    }

    @Test
    fun equal_sameAs() {
        assertEquals(Comparison("= que noviembre", Trend.SAME), compareTotals(38100, 38100, november))
    }

    @Test
    fun up() {
        assertEquals(
            Comparison("▲ 12$N% · noviembre: 381,00$N€", Trend.UP),
            compareTotals(42672, 38100, november),
        )
    }

    @Test
    fun down() {
        assertEquals(
            Comparison("▼ 18$N% · noviembre: 381,00$N€", Trend.DOWN),
            compareTotals(31242, 38100, november),
        )
    }

    @Test
    fun currentZero_down100() {
        assertEquals(
            Comparison("▼ 100$N% · noviembre: 381,00$N€", Trend.DOWN),
            compareTotals(0, 38100, november),
        )
    }

    @Test
    fun half_roundsUp() {
        // 125 / 1000 = 12,5 % → 13
        assertEquals("▲ 13$N% · noviembre: 10,00$N€", compareTotals(1125, 1000, november)?.text)
    }

    @Test
    fun tinyDifference_showsOnePercent() {
        // 1 céntimo sobre 1.000 € = 0,001 % → redondea a 0, pero los importes son distintos: 1 %
        assertEquals("▲ 1$N% · noviembre: 1.000,00$N€", compareTotals(100001, 100000, november)?.text)
    }

    @Test
    fun noCap() {
        assertEquals("▲ 1500$N% · noviembre: 1,00$N€", compareTotals(1600, 100, november)?.text)
    }

    @Test
    fun previousYear_usesYearName() {
        assertEquals(
            Comparison("▼ 50$N% · 2025: 2,00$N€", Trend.DOWN),
            compareTotals(100, 200, year2025),
        )
    }
}
