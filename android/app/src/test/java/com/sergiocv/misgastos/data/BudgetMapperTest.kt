package com.sergiocv.misgastos.data

import com.sergiocv.misgastos.model.MAX_CENTS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BudgetMapperTest {

    @Test
    fun budgetFromFields_valid() {
        assertEquals(80000L, budgetFromFields(mapOf("monthlyCents" to 80000L)))
    }

    @Test
    fun budgetFromFields_int_isAccepted() {
        assertEquals(80000L, budgetFromFields(mapOf("monthlyCents" to 80000)))
    }

    @Test
    fun budgetFromFields_missingDoc_isNull() {
        assertNull(budgetFromFields(null))
    }

    @Test
    fun budgetFromFields_invalid_isNull() {
        assertNull(budgetFromFields(mapOf("monthlyCents" to "800")))
        assertNull(budgetFromFields(mapOf("monthlyCents" to 0L)))
        assertNull(budgetFromFields(mapOf("monthlyCents" to -5L)))
        assertNull(budgetFromFields(mapOf("monthlyCents" to MAX_CENTS + 1)))
    }
}
