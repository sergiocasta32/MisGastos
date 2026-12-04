package com.sergiocv.misgastos.model

import java.time.LocalDate

/** Vista de la pantalla principal: un mes o un año completo. */
enum class ViewMode { MONTH, YEAR }

/**
 * Periodo visible. [start] es siempre el día 1 del mes (o el 1 de enero en [ViewMode.YEAR]):
 * créalo con [Period.of], que lo normaliza.
 * Los gastos del periodo son los de fecha en [start, endExclusive).
 */
data class Period(val mode: ViewMode, val start: LocalDate) {

    /** Primer día que ya NO pertenece al periodo (límite "<" de la consulta a Firestore). */
    val endExclusive: LocalDate
        get() = shift(1).start

    /** Título de la barra superior: "Diciembre 2026" o "2026". */
    val label: String
        get() = when (mode) {
            ViewMode.MONTH -> "${monthName()} ${start.year}"
            ViewMode.YEAR -> start.year.toString()
        }

    /** Texto encima del total: "Total · Diciembre" o "Total · 2026". */
    val totalCaption: String
        get() = when (mode) {
            ViewMode.MONTH -> "Total · ${monthName()}"
            ViewMode.YEAR -> "Total · ${start.year}"
        }

    /** Periodo anterior (step = -1) o siguiente (step = 1), como los botones ‹ y ›. */
    fun shift(step: Int): Period = when (mode) {
        // Seguro porque start es siempre día 1: el día 1 existe en todos los meses.
        ViewMode.MONTH -> copy(start = start.plusMonths(step.toLong()))
        ViewMode.YEAR -> copy(start = start.plusYears(step.toLong()))
    }

    private fun monthName(): String = MONTHS[start.monthValue - 1]

    companion object {
        /** Periodo que contiene [date], normalizado al día 1 del mes o al 1 de enero. */
        fun of(mode: ViewMode, date: LocalDate): Period = when (mode) {
            ViewMode.MONTH -> Period(mode, date.withDayOfMonth(1))
            ViewMode.YEAR -> Period(mode, date.withDayOfYear(1))
        }
    }
}
