package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    // ---------- parseEurosToCents ----------

    @Test
    fun parse_wholeEuros() {
        assertEquals(1200L, parseEurosToCents("12"))
    }

    @Test
    fun parse_oneDecimalWithComma() {
        assertEquals(1250L, parseEurosToCents("12,5"))
    }

    @Test
    fun parse_twoDecimalsWithDotAndSpaces() {
        assertEquals(1250L, parseEurosToCents(" 12.50 "))
    }

    @Test
    fun parse_maximumAllowed() {
        assertEquals(MAX_CENTS, parseEurosToCents("1000000"))
    }

    @Test
    fun parse_aboveMaximum_isNull() {
        assertNull(parseEurosToCents("1000000,01"))
    }

    @Test
    fun parse_zero_isNull() {
        assertNull(parseEurosToCents("0"))
    }

    @Test
    fun parse_threeDecimals_isNull() {
        assertNull(parseEurosToCents("12,505"))
    }

    @Test
    fun parse_thousandsSeparator_isNull() {
        assertNull(parseEurosToCents("1.000,50"))
    }

    @Test
    fun parse_notANumber_isNull() {
        assertNull(parseEurosToCents("abc"))
        assertNull(parseEurosToCents(""))
    }

    // ---------- formatCents ----------

    @Test
    fun format_zero() {
        assertEquals("0,00\u00A0€", formatCents(0))
    }

    @Test
    fun format_onlyCents() {
        assertEquals("0,05\u00A0€", formatCents(5))
    }

    @Test
    fun format_thousands() {
        assertEquals("1.115,19\u00A0€", formatCents(111519))
    }

    @Test
    fun format_millions() {
        assertEquals("1.000.000,00\u00A0€", formatCents(MAX_CENTS))
    }

    // ---------- centsToInput ----------

    @Test
    fun toInput_euroAndCents() {
        assertEquals("12,50", centsToInput(1250))
    }

    @Test
    fun toInput_onlyCents() {
        assertEquals("0,05", centsToInput(5))
    }
}
