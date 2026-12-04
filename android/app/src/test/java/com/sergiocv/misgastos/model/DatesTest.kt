package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class DatesTest {

    @Test
    fun parseIsoDate_validDate() {
        assertEquals(LocalDate.of(2026, 12, 5), parseIsoDate("2026-12-05"))
    }

    @Test
    fun parseIsoDate_invalidOrMissing_isNull() {
        assertNull(parseIsoDate("2026-13-01"))
        assertNull(parseIsoDate("2026-02-30"))
        assertNull(parseIsoDate("hoy"))
        assertNull(parseIsoDate(null))
    }

    @Test
    fun toIso_padsMonthAndDay() {
        assertEquals("2026-03-07", LocalDate.of(2026, 3, 7).toIso())
    }

    @Test
    fun shortLabel_dayAndShortMonth() {
        assertEquals("5 dic", LocalDate.of(2026, 12, 5).shortLabel())
        assertEquals("1 sep", LocalDate.of(2026, 9, 1).shortLabel())
    }

    @Test
    fun utcMillis_roundTrip_keepsTheDay() {
        val day = LocalDate.of(2026, 12, 5)
        assertEquals(day, utcMillisToLocalDate(day.toUtcMillis()))
    }

    @Test
    fun utcMillisToLocalDate_midnightUtc_isThatDay() {
        // 1764892800000 = 5 de diciembre de 2025 a las 00:00 UTC
        assertEquals(LocalDate.of(2025, 12, 5), utcMillisToLocalDate(1_764_892_800_000L))
    }
}
