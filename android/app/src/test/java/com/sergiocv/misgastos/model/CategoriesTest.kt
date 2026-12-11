package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoriesTest {

    private fun custom(id: String, name: String, createdMs: Long, color: Long = CATEGORY_COLORS[0]) =
        Category(id, name, color, "🐶", createdMs)

    private val mascotas = custom("custom-1", "Mascotas", 100)

    @Test
    fun allCategories_noCustom_isFixed() {
        assertEquals(Category.FIXED, allCategories(emptyList()))
    }

    @Test
    fun allCategories_customBetweenComprasAndOtros_byCreation() {
        val later = custom("b", "Regalos", 200)
        val earlier = custom("a", "Libros", 100)

        val ids = allCategories(listOf(later, earlier)).map { it.id }

        assertEquals(
            listOf("comida", "casa", "transporte", "ocio", "salud", "compras", "a", "b", "otros"),
            ids,
        )
    }

    @Test
    fun resolveCategory_known_unknown_null() {
        val categories = allCategories(listOf(mascotas))

        assertEquals(Category.OCIO, resolveCategory("ocio", categories))
        assertEquals(mascotas, resolveCategory("custom-1", categories))
        assertEquals(Category.OTROS, resolveCategory("borrada", categories))
        assertEquals(Category.OTROS, resolveCategory(null, categories))
    }

    @Test
    fun validateName_empty() {
        assertEquals(CategoryNameError.EMPTY, validateCategoryName("   ", Category.FIXED, editingId = null))
    }

    @Test
    fun validateName_tooLong() {
        assertEquals(CategoryNameError.TOO_LONG, validateCategoryName("a".repeat(31), Category.FIXED, null))
        assertNull(validateCategoryName("a".repeat(30), Category.FIXED, null))
    }

    @Test
    fun validateName_duplicates() {
        val categories = allCategories(listOf(mascotas))

        listOf("mascotas ", "MASCOTAS", "Máscotas", "comida", "Hogar").forEach { name ->
            assertEquals(name, CategoryNameError.DUPLICATE, validateCategoryName(name, categories, null))
        }
        assertNull(validateCategoryName("Regalos", categories, null))
    }

    @Test
    fun validateName_editingSelf_isValid() {
        val categories = allCategories(listOf(mascotas))

        assertNull(validateCategoryName("Mascotas", categories, editingId = "custom-1"))
    }

    @Test
    fun defaultColor_firstUnused() {
        assertEquals(CATEGORY_COLORS[0], defaultCategoryColor(emptyList()))
        assertEquals(CATEGORY_COLORS[1], defaultCategoryColor(listOf(mascotas)))
        val allUsed = CATEGORY_COLORS.mapIndexed { i, color -> custom("c$i", "C$i", i.toLong(), color) }
        assertEquals(CATEGORY_COLORS[0], defaultCategoryColor(allUsed))
    }
}
