package com.sergiocv.misgastos

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * Acción con la que el atajo del icono ("Añadir gasto") y el "+" del widget abren la app pidiendo
 * la hoja "Nuevo gasto".
 */
const val ACTION_ADD_GASTO = "com.sergiocv.misgastos.action.ADD_GASTO"

/** Id del atajo "Añadir gasto" del icono. */
private const val ADD_GASTO_SHORTCUT_ID = "new_gasto"

/**
 * ¿Este intent pide abrir "Nuevo gasto"? Solo la primera vez que llega de verdad:
 * - [restoring] (la Activity se recrea, p. ej. al girar el móvil, con el mismo intent) → no;
 * - abierto desde Recientes (FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY repite el intent original) → no.
 */
fun isAddGastoRequest(action: String?, flags: Int, restoring: Boolean): Boolean =
    action == ACTION_ADD_GASTO &&
        !restoring &&
        flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

/**
 * Intent común del atajo y del "+" del widget. CLEAR_TOP + launchMode singleTop: con la app ya
 * abierta llega a onNewIntent de la pantalla que existe (sin cerrarla ni abrir otra encima), así que
 * una hoja a medio escribir no se pierde.
 */
fun addGastoIntent(context: Context): Intent =
    Intent(context, MainActivity::class.java)
        .setAction(ACTION_ADD_GASTO)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

/**
 * Registra (o renueva) el atajo "Añadir gasto" del icono. Es un atajo DINÁMICO a propósito: a los
 * estáticos (los de res/xml) Android les añade CLEAR_TASK, que cierra la app abierta y perdería la
 * hoja a medio escribir. Se llama al abrir la app, en primer plano (ahí Android no limita cuántas
 * veces se puede actualizar un atajo).
 */
fun publishAddGastoShortcut(context: Context) {
    val shortcut = ShortcutInfoCompat.Builder(context, ADD_GASTO_SHORTCUT_ID)
        .setShortLabel(context.getString(R.string.shortcut_add_gasto))
        .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_add))
        .setIntent(addGastoIntent(context))
        .build()
    ShortcutManagerCompat.setDynamicShortcuts(context, listOf(shortcut))
}

/** Le dice a Android que se ha usado "Añadir gasto": así aprende a sugerirlo (lo pide la guía). */
fun reportAddGastoShortcutUsed(context: Context) {
    ShortcutManagerCompat.reportShortcutUsed(context, ADD_GASTO_SHORTCUT_ID)
}
