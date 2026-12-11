package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.GastoInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class GastoMapperTest {

    private val ok: Map<String, Any?> = mapOf(
        "concept" to "Cena",
        "amountCents" to 3450L,
        "category" to "ocio",
        "date" to "2026-12-08",
    )

    private fun map(fields: Map<String, Any?>) = gastoFromFields("a", fields, createdMs = 10L, pending = false)

    @Test
    fun validDocument_becomesGasto() {
        val expected = Gasto("a", "Cena", 3450L, Category.OCIO.id, LocalDate.of(2026, 12, 8), 10L, false)
        assertEquals(expected, map(ok))
    }

    @Test
    fun amountAsInt_isAccepted() {
        assertEquals(3450L, map(ok + ("amountCents" to 3450))!!.amountCents)
    }

    @Test
    fun customCategoryId_isKeptAsIs() {
        // Puede ser una categoría propia: se resuelve al pintar, no aquí.
        assertEquals("aB3dE5gH7jK9mN1pQ3sT", map(ok + ("category" to "aB3dE5gH7jK9mN1pQ3sT"))!!.categoryId)
    }

    @Test
    fun missingOrNonTextCategory_isOtros() {
        assertEquals("otros", map(ok - "category")!!.categoryId)
        assertEquals("otros", map(ok + ("category" to 7L))!!.categoryId)
    }

    @Test
    fun missingConcept_isNull() {
        assertNull(map(ok - "concept"))
    }

    @Test
    fun badDate_isNull() {
        assertNull(map(ok + ("date" to "08/12/2026")))
    }

    @Test
    fun amountAsText_isNull() {
        assertNull(map(ok + ("amountCents" to "3450")))
    }

    @Test
    fun amountOutOfRange_isNull() {
        assertNull(map(ok + ("amountCents" to 0L)))
    }

    @Test
    fun toFields_usesIdsAndIsoDate() {
        val input = GastoInput("Cena", 3450L, Category.OCIO.id, LocalDate.of(2026, 12, 8))
        val expected = mapOf(
            "concept" to "Cena",
            "amountCents" to 3450L,
            "category" to "ocio",
            "date" to "2026-12-08",
        )
        assertEquals(expected, input.toFields())
    }
}
