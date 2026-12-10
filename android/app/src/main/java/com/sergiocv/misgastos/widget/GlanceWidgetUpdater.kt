package com.sergiocv.misgastos.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * [WidgetUpdater] de verdad: vuelve a pintar todos los widgets puestos (si no hay ninguno, no hace
 * nada). Va en [scope], que vive tanto como la app: la actualización termina aunque se cierre la
 * pantalla que la pidió.
 *
 * @param context el de la Application, nunca el de una Activity.
 */
class GlanceWidgetUpdater(
    private val context: Context,
    private val scope: CoroutineScope,
) : WidgetUpdater {

    override fun requestUpdate() {
        scope.launch {
            try {
                MisGastosWidget().updateAll(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Updating the widget failed", e)
            }
        }
    }

    private companion object {
        const val TAG = "GlanceWidgetUpdater"
    }
}
