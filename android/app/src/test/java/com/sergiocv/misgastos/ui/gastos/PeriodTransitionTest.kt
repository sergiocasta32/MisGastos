package com.sergiocv.misgastos.ui.gastos

import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodTransitionTest {

    private fun month(year: Int, month: Int) = Period(ViewMode.MONTH, LocalDate.of(year, month, 1))

    private fun year(year: Int) = Period(ViewMode.YEAR, LocalDate.of(year, 1, 1))

    @Test
    fun nextMonth_forward() {
        assertEquals(PeriodTransition.FORWARD, periodTransition(month(2026, 11), month(2026, 12)))
    }

    @Test
    fun previousMonth_backward() {
        assertEquals(PeriodTransition.BACKWARD, periodTransition(month(2026, 12), month(2026, 11)))
    }

    @Test
    fun acrossYearEnd_forward() {
        assertEquals(PeriodTransition.FORWARD, periodTransition(month(2026, 12), month(2027, 1)))
    }

    @Test
    fun jumpSeveralMonthsBack_backward() {
        // Guardar un gasto de marzo estando en diciembre salta varios meses atrás.
        assertEquals(PeriodTransition.BACKWARD, periodTransition(month(2026, 12), month(2026, 3)))
    }

    @Test
    fun previousYear_backward() {
        assertEquals(PeriodTransition.BACKWARD, periodTransition(year(2026), year(2025)))
    }

    @Test
    fun monthToYear_fade() {
        assertEquals(PeriodTransition.FADE, periodTransition(month(2026, 12), year(2026)))
    }

    @Test
    fun yearToMonth_fade() {
        // Pulsar una barra del gráfico anual.
        assertEquals(PeriodTransition.FADE, periodTransition(year(2026), month(2026, 1)))
    }
}
