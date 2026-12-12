package com.sergiocv.misgastos.ui.gastos

import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionTest {

    @Test
    fun toggle_addsAndRemoves() {
        assertEquals(setOf("a"), toggleSelection(emptySet(), "a"))
        assertEquals(emptySet<String>(), toggleSelection(setOf("a"), "a"))
    }

    @Test
    fun selectAll_marksAllVisible() {
        assertEquals(setOf("a", "b", "c"), selectAllOrNone(setOf("a"), listOf("a", "b", "c")))
    }

    @Test
    fun selectAll_whenAllMarked_clears() {
        assertEquals(emptySet<String>(), selectAllOrNone(setOf("a", "b"), listOf("a", "b")))
    }

    @Test
    fun selectAll_ignoresHiddenMarked() {
        assertEquals(setOf("a", "b"), selectAllOrNone(setOf("a", "x"), listOf("a", "b")))
    }

    @Test
    fun prune_keepsOnlyVisible() {
        assertEquals(setOf("a"), pruneSelection(setOf("a", "x"), listOf("a", "b")))
    }
}
