package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GastoTest {

    private val day = LocalDate.of(2026, 12, 5)

    // ---------- buildGastoInput ----------

    @Test
    fun build_validTexts_returnsInput() {
        val expected = GastoInput("Cena", 3450, Category.OCIO.id, day)
        assertEquals(expected, buildGastoInput("  Cena  ", "34,50", Category.OCIO.id, day))
    }

    @Test
    fun build_blankConcept_becomesGasto() {
        assertEquals("Gasto", buildGastoInput("   ", "1", Category.OCIO.id, day)!!.concept)
    }

    @Test
    fun build_longConcept_isCutToMax() {
        val input = buildGastoInput("x".repeat(150), "1", Category.OCIO.id, day)!!
        assertEquals(CONCEPT_MAX, input.concept.length)
    }

    @Test
    fun build_invalidAmount_isNull() {
        assertNull(buildGastoInput("Cena", "0", Category.OCIO.id, day))
        assertNull(buildGastoInput("Cena", "abc", Category.OCIO.id, day))
    }

    // ---------- isValidGasto ----------

    @Test
    fun valid_normalGasto() {
        assertTrue(isValidGasto(GastoInput("Cena", 100, Category.OCIO.id, day)))
    }

    @Test
    fun invalid_emptyConcept() {
        assertFalse(isValidGasto(GastoInput("", 100, Category.OCIO.id, day)))
    }

    @Test
    fun invalid_conceptTooLong() {
        assertFalse(isValidGasto(GastoInput("x".repeat(CONCEPT_MAX + 1), 100, Category.OCIO.id, day)))
    }

    @Test
    fun invalid_amountOutOfRange() {
        assertFalse(isValidGasto(GastoInput("Cena", 0, Category.OCIO.id, day)))
        assertFalse(isValidGasto(GastoInput("Cena", MAX_CENTS + 1, Category.OCIO.id, day)))
    }

    // ---------- toInput ----------

    @Test
    fun toInput_keepsEditableFields() {
        val gasto = Gasto("g1", "Cena", 2350, Category.OCIO.id, day, createdMs = 99, pending = true)
        assertEquals(GastoInput("Cena", 2350, Category.OCIO.id, day), gasto.toInput())
    }
}
