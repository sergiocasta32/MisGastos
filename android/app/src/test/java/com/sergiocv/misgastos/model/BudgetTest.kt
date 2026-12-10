package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class BudgetTest {

    private val december = LocalDate.of(2026, 12, 1)
    private val november = LocalDate.of(2026, 11, 1)
    private val today = LocalDate.of(2026, 12, 10)

    /** Presupuesto de 10,00 € en el mes de hoy, salvo que el test diga otra cosa. */
    private fun status(spent: Long, budget: Long = 1000, month: LocalDate = december, now: LocalDate = today) =
        budgetStatus(budgetCents = budget, spentCents = spent, month = month, today = now)

    @Test
    fun level_below80_isNormal() {
        assertEquals(BudgetLevel.NORMAL, status(spent = 799).level)
    }

    @Test
    fun level_at80_isWarning() {
        assertEquals(BudgetLevel.WARNING, status(spent = 800).level)
    }

    @Test
    fun level_at100_isWarning_remainingZero() {
        val s = status(spent = 1000)
        assertEquals(BudgetLevel.WARNING, s.level)
        assertEquals(0L, s.remainingCents)
    }

    @Test
    fun level_over100_isOver() {
        val s = status(spent = 1001)
        assertEquals(BudgetLevel.OVER, s.level)
        assertEquals(-1L, s.remainingCents)
    }

    @Test
    fun fraction_capsAtOne() {
        assertEquals(1f, status(spent = 1500).fraction, 0.0001f)
        assertEquals(0.25f, status(spent = 250).fraction, 0.0001f)
    }

    @Test
    fun perDay_currentMonth_floors() {
        // Quedan 230,00 € y 22 días (del 10 al 31, contando hoy): 23000 / 22 = 1045,45… → 1045.
        assertEquals(1045L, status(spent = 57000, budget = 80000).perDayCents)
    }

    @Test
    fun perDay_lastDayOfMonth_isRemaining() {
        val s = status(spent = 600, now = LocalDate.of(2026, 12, 31))
        assertEquals(s.remainingCents, s.perDayCents)
    }

    @Test
    fun perDay_otherMonth_isNull() {
        assertNull(status(spent = 500, month = november).perDayCents)
    }

    @Test
    fun perDay_nothingLeft_isNull() {
        assertNull(status(spent = 1000).perDayCents)
        assertNull(status(spent = 1200).perDayCents)
    }
}
