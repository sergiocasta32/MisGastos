package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GastoSummaryTest {

    private fun gasto(
        id: String,
        category: Category = Category.OTROS,
        cents: Long = 100,
        date: LocalDate = LocalDate.of(2026, 12, 1),
        createdMs: Long = 0,
    ) = Gasto(id, "Concepto $id", cents, category, date, createdMs, pending = false)

    @Test
    fun empty_list() {
        val summary = summarize(emptyList())
        assertEquals("Sin movimientos", summary.countLabel)
        assertEquals(0L, summary.totalCents)
        assertTrue(summary.byCategory.isEmpty())
        assertTrue(summary.items.isEmpty())
    }

    @Test
    fun countLabel_singularAndPlural() {
        assertEquals("1 movimiento", summarize(listOf(gasto("a"))).countLabel)
        assertEquals("3 movimientos", summarize(listOf(gasto("a"), gasto("b"), gasto("c"))).countLabel)
    }

    @Test
    fun items_newestDateFirst_thenNewestCreated() {
        val old = gasto("old", date = LocalDate.of(2026, 12, 1), createdMs = 5)
        val first = gasto("first", date = LocalDate.of(2026, 12, 5), createdMs = 1)
        val second = gasto("second", date = LocalDate.of(2026, 12, 5), createdMs = 2)

        val ids = summarize(listOf(old, first, second)).items.map { it.id }

        assertEquals(listOf("second", "first", "old"), ids)
    }

    @Test
    fun totals_andPercentages_byCategory() {
        val summary = summarize(
            listOf(
                gasto("cena", Category.COMIDA, 6840),
                gasto("alquiler", Category.CASA, 78000),
                gasto("super", Category.COMIDA, 3160),
            ),
        )

        assertEquals(88000L, summary.totalCents)
        // 78000 / 88000 = 88,6 % → 89 · 10000 / 88000 = 11,4 % → 11
        assertEquals(
            listOf(
                CategoryTotal(Category.CASA, 78000, 89),
                CategoryTotal(Category.COMIDA, 10000, 11),
            ),
            summary.byCategory,
        )
    }
}
