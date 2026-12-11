package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CategoryFilterTest {

    private fun gasto(id: String, categoryId: String) =
        Gasto(id, "Concepto $id", 100, categoryId, LocalDate.of(2026, 12, 1), createdMs = 0, pending = false)

    private val pan = gasto("pan", Category.COMIDA.id)
    private val luz = gasto("luz", Category.CASA.id)
    private val leche = gasto("leche", Category.COMIDA.id)
    private val all = listOf(pan, luz, leche)
    private val categories = Category.FIXED

    @Test
    fun nullCategory_returnsSameList() {
        assertEquals(all, filterByCategory(all, null, categories))
    }

    @Test
    fun category_keepsOnlyThatCategory_inOrder() {
        assertEquals(listOf(pan, leche), filterByCategory(all, Category.COMIDA.id, categories))
    }

    @Test
    fun noMatches_returnsEmpty() {
        assertTrue(filterByCategory(all, Category.SALUD.id, categories).isEmpty())
    }

    @Test
    fun otros_includesUnknownCategories() {
        val varios = gasto("varios", Category.OTROS.id)
        val huerfano = gasto("huerfano", "borrada")

        assertEquals(
            listOf(varios, huerfano),
            filterByCategory(all + varios + huerfano, Category.OTROS.id, categories),
        )
    }
}
