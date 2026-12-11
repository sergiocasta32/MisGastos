package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Espacio de no separación de formatCents (antes de "€"). */
private const val N = " "

class YearLinesTest {

    private fun gasto(cents: Long, date: LocalDate) =
        Gasto("id-$date-$cents", "Concepto", cents, Category.OTROS.id, date, createdMs = 0, pending = false)

    /** Línea de 12 meses a 0 con los meses indicados rellenos (índice → céntimos). */
    private fun line(year: Int, vararg months: Pair<Int, Long>): YearLine {
        val totals = MutableList<Long?>(12) { 0L }
        months.forEach { (index, cents) -> totals[index] = cents }
        return YearLine(year, totals)
    }

    // ---------- Años disponibles ----------

    @Test
    fun availableYears_fromOldestToCurrent_desc() {
        assertEquals(listOf(2026, 2025, 2024), availableYears(2024, 2026, 2026))
    }

    @Test
    fun availableYears_noOldest_onlyVisible() {
        assertEquals(listOf(2026), availableYears(null, 2026, 2026))
    }

    @Test
    fun availableYears_visibleBeforeOldest_included() {
        assertEquals(listOf(2026, 2025, 2024, 2023), availableYears(2025, 2026, 2023))
    }

    // ---------- Selección ----------

    @Test
    fun defaultCompared_previousIfAvailable() {
        assertEquals(listOf(2025), defaultComparedYears(2026, listOf(2026, 2025, 2024)))
    }

    @Test
    fun defaultCompared_noPrevious_empty() {
        assertEquals(emptyList<Int>(), defaultComparedYears(2024, listOf(2026, 2025, 2024)))
    }

    @Test
    fun toggle_addsInActivationOrder() {
        assertEquals(listOf(2025, 2023), toggleComparedYear(listOf(2025), 2023, 2026))
    }

    @Test
    fun toggle_removes() {
        assertEquals(listOf(2023), toggleComparedYear(listOf(2025, 2023), 2025, 2026))
    }

    @Test
    fun toggle_overLimit_dropsOldestActivated() {
        assertEquals(listOf(2023, 2022), toggleComparedYear(listOf(2025, 2023), 2022, 2026))
    }

    @Test
    fun toggle_visibleYear_noChange() {
        assertEquals(listOf(2025), toggleComparedYear(listOf(2025), 2026, 2026))
    }

    // ---------- Totales por mes ----------

    @Test
    fun yearSeries_currentYear_futureMonthsNull() {
        // Hoy, 15 de marzo de 2026: enero, febrero y marzo con dato; de abril a diciembre, null.
        val series = yearSeries(
            listOf(gasto(500, LocalDate.of(2026, 3, 2))),
            year = 2026,
            today = LocalDate.of(2026, 3, 15),
        )
        assertEquals(listOf<Long?>(0L, 0L, 500L) + List<Long?>(9) { null }, series)
    }

    @Test
    fun yearSeries_pastYear_allMonths() {
        assertEquals(List<Long?>(12) { 0L }, yearSeries(emptyList(), 2025, LocalDate.of(2026, 3, 15)))
    }

    @Test
    fun yearSeries_futureYear_allNull() {
        assertEquals(List<Long?>(12) { null }, yearSeries(emptyList(), 2027, LocalDate.of(2026, 3, 15)))
    }

    // ---------- Accesibilidad ----------

    @Test
    fun monthLabel_twoLines() {
        assertEquals(
            "Marzo: 2026, 780,00$N€; 2025, 900,00$N€",
            monthAccessibilityLabel(2, listOf(line(2026, 2 to 78000L), line(2025, 2 to 90000L))),
        )
    }

    @Test
    fun monthLabel_futureMonth_onlyComparedYears() {
        // Abril de 2026 aún no ha llegado, pero el de 2025 sí tiene dato.
        assertEquals(
            "Abril: 2025, 50,00$N€",
            monthAccessibilityLabel(3, listOf(YearLine(2026, List(12) { null }), line(2025, 3 to 5000L))),
        )
    }

    @Test
    fun monthLabel_noData() {
        assertEquals("Abril: sin datos", monthAccessibilityLabel(3, listOf(YearLine(2026, List(12) { null }))))
    }
}
