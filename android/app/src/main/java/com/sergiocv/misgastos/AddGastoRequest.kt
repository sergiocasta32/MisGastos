package com.sergiocv.misgastos

import android.content.Intent

/**
 * Acción con la que el atajo del icono ("Añadir gasto") y el "+" del widget abren la app pidiendo
 * la hoja "Nuevo gasto". La misma cadena va en res/xml/shortcuts.xml.
 */
const val ACTION_ADD_GASTO = "com.sergiocv.misgastos.action.ADD_GASTO"

/**
 * ¿Este intent pide abrir "Nuevo gasto"? Solo la primera vez que llega de verdad:
 * - [restoring] (la Activity se recrea, p. ej. al girar el móvil, con el mismo intent) → no;
 * - abierto desde Recientes (FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY repite el intent original) → no.
 */
fun isAddGastoRequest(action: String?, flags: Int, restoring: Boolean): Boolean =
    action == ACTION_ADD_GASTO &&
        !restoring &&
        flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
