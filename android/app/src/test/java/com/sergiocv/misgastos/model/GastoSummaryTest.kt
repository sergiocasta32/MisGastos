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
    ) = Gasto(id, "Concepto $id", cents, category.id, date, createdMs, pending = false)

    @Test
    fun empty_list() {
        val summary = summarize(emptyList(), Category.FIXED)
        assertEquals("Sin movimientos", summary.countLabel)
        assertEquals(0L, summary.totalCents)
        assertTrue(summary.byCategory.isEmpty())
        assertTrue(summary.items.isEmpty())
    }

    @Test
    fun countLabel_singularAndPlural() {
        assertEquals("1 movimiento", summarize(listOf(gasto("a")), Category.FIXED).countLabel)
        assertEquals("3 movimientos", summarize(listOf(gasto("a"), gasto("b"), gasto("c")), Category.FIXED).countLabel)
    }

    @Test
    fun items_newestDateFirst_thenNewestCreated() {
        val old = gasto("old", date = LocalDate.of(2026, 12, 1), createdMs = 5)
        val first = gasto("first", date = LocalDate.of(2026, 12, 5), createdMs = 1)
        val second = gasto("second", date = LocalDate.of(2026, 12, 5), createdMs = 2)

        val ids = summarize(listOf(old, first, second), Category.FIXED).items.map { it.id }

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
            Category.FIXED,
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

    @Test
    fun byCategory_customAndDeleted() {
        val mascotas = Category("custom-1", "Mascotas", 0xFF1F8A8A, "🐶", createdMs = 1)
        val categories = allCategories(listOf(mascotas))
        val summary = summarize(
            listOf(
                gasto("pienso", mascotas, 3000),
                // Su categoría ya no existe: suma en Otros, junto a los de Otros.
                gasto("viejo", mascotas.copy(id = "borrada"), 500),
                gasto("varios", Category.OTROS, 500),
            ),
            categories,
        )

        assertEquals(
            listOf(
                CategoryTotal(mascotas, 3000, 75),
                CategoryTotal(Category.OTROS, 1000, 25),
            ),
            summary.byCategory,
        )
    }

    @Test
    fun monthlyTotals_empty_twelveZeros() {
        assertEquals(List(12) { 0L }, monthlyTotals(emptyList()))
    }

    @Test
    fun monthlyTotals_sumsByMonth() {
        val totals = monthlyTotals(
            listOf(
                gasto("a", cents = 100, date = LocalDate.of(2026, 1, 5)),
                gasto("b", cents = 250, date = LocalDate.of(2026, 1, 31)),
                gasto("c", cents = 700, date = LocalDate.of(2026, 12, 1)),
            ),
        )

        assertEquals(12, totals.size)
        assertEquals(350L, totals[0])
        assertEquals(700L, totals[11])
        assertEquals(1050L, totals.sum())
    }
}
