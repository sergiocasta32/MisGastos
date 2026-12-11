package com.sergiocv.misgastos.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Lo que el widget guarda en su estado de Glance: lo que se lee se guarda ahí y el widget se pinta
 * SIEMPRE desde ahí, para que una actualización con el widget aún "despierto" no se pierda.
 */
class WidgetStoreTest {

    private fun roundTrip(data: WidgetData): WidgetData? {
        val prefs = mutablePreferencesOf()
        prefs.putWidgetData(data)
        return prefs.widgetData()
    }

    @Test
    fun widgetData_total_roundTrips() {
        val data = WidgetData(month = "Diciembre", state = WidgetState.Total(111519))
        assertEquals(data, roundTrip(data))
    }

    @Test
    fun widgetData_signedOut_roundTrips() {
        val data = WidgetData(month = "Diciembre", state = WidgetState.SignedOut)
        assertEquals(data, roundTrip(data))
    }

    @Test
    fun widgetData_unavailable_roundTrips() {
        val data = WidgetData(month = "Enero", state = WidgetState.Unavailable)
        assertEquals(data, roundTrip(data))
    }

    @Test
    fun widgetData_newerReplacesOlder() {
        // Cambio de cuenta: el total de la anterior no puede quedarse.
        val prefs = mutablePreferencesOf()
        prefs.putWidgetData(WidgetData("Diciembre", WidgetState.Total(5000)))

        prefs.putWidgetData(WidgetData("Diciembre", WidgetState.SignedOut))

        assertEquals(WidgetData("Diciembre", WidgetState.SignedOut), prefs.widgetData())
    }

    @Test
    fun widgetData_nothingStored_isNull() {
        assertNull(mutablePreferencesOf().widgetData())
    }
}
