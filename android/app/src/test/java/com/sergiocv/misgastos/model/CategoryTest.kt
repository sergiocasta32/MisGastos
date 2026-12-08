package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryTest {

    @Test
    fun fromId_knownId_returnsCategory() {
        assertEquals(Category.CASA, Category.fromId("casa"))
        assertEquals(Category.COMIDA, Category.fromId("comida"))
    }

    @Test
    fun fromId_unknownId_returnsOtros() {
        assertEquals(Category.OTROS, Category.fromId("xyz"))
    }

    @Test
    fun fromId_null_returnsOtros() {
        assertEquals(Category.OTROS, Category.fromId(null))
    }
}
