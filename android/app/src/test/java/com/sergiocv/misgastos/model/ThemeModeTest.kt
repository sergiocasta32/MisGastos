package com.sergiocv.misgastos.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun system_followsThePhone() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
    }

    @Test
    fun lightAndDark_ignoreThePhone() {
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
        assertTrue(ThemeMode.DARK.isDark(systemDark = false))
    }

    @Test
    fun toggled_fromSystem_isTheOppositeOfWhatIsShown() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.SYSTEM.toggled(systemDark = true))
        assertEquals(ThemeMode.DARK, ThemeMode.SYSTEM.toggled(systemDark = false))
    }

    @Test
    fun toggled_fromDark_isLight() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.DARK.toggled(systemDark = false))
    }

    @Test
    fun toggled_fromLight_isDark() {
        assertEquals(ThemeMode.DARK, ThemeMode.LIGHT.toggled(systemDark = true))
    }
}
