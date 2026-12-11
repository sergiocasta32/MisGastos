package com.sergiocv.misgastos.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WidgetStateTest {

    private fun gasto(amount: Any?): Map<String, Any?> = mapOf(
        "concept" to "Pan",
        "amountCents" to amount,
        "category" to "comida",
        "date" to "2026-12-10",
    )

    @Test
    fun widgetState_noUser_isSignedOut() {
        assertEquals(WidgetState.SignedOut, widgetState(uid = null, read = null))
    }

    @Test
    fun widgetState_readFailed_isUnavailable() {
        assertEquals(WidgetState.Unavailable, widgetState(uid = "uid-1", read = null))
    }

    @Test
    fun widgetState_emptyFromCache_isUnavailable() {
        // Sin red y sin nada guardado: un 0 sería falso.
        val read = MonthRead(documents = emptyList(), fromCache = true)
        assertEquals(WidgetState.Unavailable, widgetState(uid = "uid-1", read = read))
    }

    @Test
    fun widgetState_emptyFromServer_isZero() {
        val read = MonthRead(documents = emptyList(), fromCache = false)
        assertEquals(WidgetState.Total(0), widgetState(uid = "uid-1", read = read))
    }

    @Test
    fun widgetState_sumsValidOnly() {
        val read = MonthRead(documents = listOf(gasto(250L), gasto(1000L), gasto("x")), fromCache = false)
        assertEquals(WidgetState.Total(1250), widgetState(uid = "uid-1", read = read))
    }

    @Test
    fun widgetTitleMonth_usesToday() {
        assertEquals("Diciembre", widgetTitleMonth(LocalDate.of(2026, 12, 10)))
    }
}
