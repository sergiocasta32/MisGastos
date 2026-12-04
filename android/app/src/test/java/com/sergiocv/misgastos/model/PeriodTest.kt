package com.sergiocv.misgastos.model

import com.sergiocv.misgastos.model.ViewMode.MONTH
import com.sergiocv.misgastos.model.ViewMode.YEAR
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodTest {

    @Test
    fun of_month_startsOnDayOne() {
        assertEquals(LocalDate.of(2026, 3, 1), Period.of(MONTH, LocalDate.of(2026, 3, 31)).start)
    }

    @Test
    fun shift_back_fromMarch31_goesToFebruary() {
        val february = Period.of(MONTH, LocalDate.of(2026, 3, 31)).shift(-1)
        assertEquals(LocalDate.of(2026, 2, 1), february.start)
    }

    @Test
    fun shift_forward_fromDecember_goesToNextYear() {
        val january = Period.of(MONTH, LocalDate.of(2026, 12, 10)).shift(1)
        assertEquals(LocalDate.of(2027, 1, 1), january.start)
    }

    @Test
    fun endExclusive_ofDecember_isJanuaryFirst() {
        assertEquals(LocalDate.of(2027, 1, 1), Period.of(MONTH, LocalDate.of(2026, 12, 10)).endExclusive)
    }

    @Test
    fun of_year_coversTheWholeYear() {
        val year = Period.of(YEAR, LocalDate.of(2026, 6, 15))
        assertEquals(LocalDate.of(2026, 1, 1), year.start)
        assertEquals(LocalDate.of(2027, 1, 1), year.endExclusive)
    }

    @Test
    fun shift_year() {
        assertEquals(LocalDate.of(2025, 1, 1), Period.of(YEAR, LocalDate.of(2026, 6, 15)).shift(-1).start)
    }

    @Test
    fun labels_month() {
        val december = Period.of(MONTH, LocalDate.of(2026, 12, 1))
        assertEquals("Diciembre 2026", december.label)
        assertEquals("Total · Diciembre", december.totalCaption)
    }

    @Test
    fun labels_year() {
        val year = Period.of(YEAR, LocalDate.of(2026, 12, 1))
        assertEquals("2026", year.label)
        assertEquals("Total · 2026", year.totalCaption)
    }
}
