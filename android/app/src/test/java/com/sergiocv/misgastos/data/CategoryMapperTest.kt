package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryMapperTest {

    private val ok: Map<String, Any?> = mapOf("name" to "Mascotas", "icon" to "🐶", "color" to "#1f8a8a")

    private fun map(fields: Map<String, Any?>) = categoryFromFields("custom-1", fields, createdMs = 50L)

    @Test
    fun categoryFromFields_valid() {
        assertEquals(Category("custom-1", "Mascotas", 0xFF1F8A8A, "🐶", createdMs = 50L), map(ok))
    }

    @Test
    fun categoryFromFields_trimsName() {
        assertEquals("Mascotas", map(ok + ("name" to "  Mascotas "))!!.label)
    }

    @Test
    fun categoryFromFields_invalid_isNull() {
        assertNull(map(ok - "name"))
        assertNull(map(ok + ("name" to 7L)))
        assertNull(map(ok + ("name" to "   ")))
        assertNull(map(ok + ("name" to "a".repeat(31))))
        assertNull(map(ok - "icon"))
        assertNull(map(ok + ("icon" to "")))
    }

    @Test
    fun categoryFromFields_badColor_usesOtrosGray() {
        assertEquals(Category.OTROS.colorArgb, map(ok + ("color" to "rojo"))!!.colorArgb)
        assertEquals(Category.OTROS.colorArgb, map(ok - "color")!!.colorArgb)
    }

    @Test
    fun toFields_roundTrip() {
        assertEquals(
            mapOf("name" to "Regalos", "icon" to "🎁", "color" to "#c2477f"),
            CategoryInput("Regalos", "🎁", 0xFFC2477F).toFields(),
        )
    }
}
