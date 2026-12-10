package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CategoryFilterTest {

    private fun gasto(id: String, category: Category) =
        Gasto(id, "Concepto $id", 100, category, LocalDate.of(2026, 12, 1), createdMs = 0, pending = false)

    private val pan = gasto("pan", Category.COMIDA)
    private val luz = gasto("luz", Category.CASA)
    private val leche = gasto("leche", Category.COMIDA)
    private val all = listOf(pan, luz, leche)

    @Test
    fun nullCategory_returnsSameList() {
        assertEquals(all, filterByCategory(all, null))
    }

    @Test
    fun category_keepsOnlyThatCategory_inOrder() {
        assertEquals(listOf(pan, leche), filterByCategory(all, Category.COMIDA))
    }

    @Test
    fun noMatches_returnsEmpty() {
        assertTrue(filterByCategory(all, Category.SALUD).isEmpty())
    }
}
