package com.sergiocv.misgastos.ui.gastos

import androidx.annotation.StringRes
import com.sergiocv.misgastos.model.Gasto

/**
 * Avisos de una sola vez que el ViewModel manda a la pantalla para el Snackbar.
 * Es una interfaz sellada: solo existen estos tipos, y un `when` sobre ella obliga a tratarlos
 * todos (si mañana se añade otro, el compilador avisa en cada sitio que falte).
 */
sealed interface GastosMessage {

    /** Un error: solo texto (id de strings.xml; el ViewModel no tiene Context para leerlo). */
    data class Error(@param:StringRes val textRes: Int) : GastosMessage

    /** Se acaba de borrar [gasto]: aviso "Gasto borrado" con la acción Deshacer. */
    data class Deleted(val gasto: Gasto) : GastosMessage
}
