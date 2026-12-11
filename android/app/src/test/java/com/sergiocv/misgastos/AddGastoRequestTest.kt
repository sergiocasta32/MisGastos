package com.sergiocv.misgastos

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddGastoRequestTest {

    @Test
    fun addRequest_fromLauncher_isAccepted() {
        assertTrue(isAddGastoRequest(ACTION_ADD_GASTO, flags = 0, restoring = false))
    }

    @Test
    fun addRequest_otherAction_isIgnored() {
        assertFalse(isAddGastoRequest(Intent.ACTION_MAIN, flags = 0, restoring = false))
        assertFalse(isAddGastoRequest(null, flags = 0, restoring = false))
    }

    @Test
    fun addRequest_restoring_isIgnored() {
        // Al girar el móvil la Activity se recrea con el mismo intent: no se vuelve a abrir la hoja.
        assertFalse(isAddGastoRequest(ACTION_ADD_GASTO, flags = 0, restoring = true))
    }

    @Test
    fun addRequest_fromHistory_isIgnored() {
        // Abrir la app desde Recientes repite el intent original del atajo.
        val flags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY or Intent.FLAG_ACTIVITY_NEW_TASK
        assertFalse(isAddGastoRequest(ACTION_ADD_GASTO, flags = flags, restoring = false))
    }
}
