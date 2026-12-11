package com.sergiocv.misgastos.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import com.google.firebase.firestore.FirebaseFirestore
import com.sergiocv.misgastos.data.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * [WidgetUpdater] de verdad. Cada petición:
 * 1. si no hay ningún widget puesto, no hace nada (ni lee Firebase);
 * 2. lee el mes de hoy UNA vez y calcula qué enseñar ([widgetState]);
 * 3. lo guarda en el estado de cada widget ([putWidgetData]) y le pide repintarse.
 * El widget pinta siempre desde ese estado: así también funciona si sigue "despierto" de antes
 * (ver WidgetStore.kt).
 *
 * Las peticiones van de una en una ([mutex]): si dos lecturas se solapasen (borrar y deshacer
 * seguidos), la más vieja podría terminar la última y dejar un total antiguo.
 * Todo va en [scope], que vive tanto como la app: termina aunque se cierre la pantalla.
 *
 * @param context el de la Application, nunca el de una Activity.
 */
class GlanceWidgetUpdater(
    private val context: Context,
    private val scope: CoroutineScope,
    private val firestore: FirebaseFirestore,
    private val session: UserSession,
) : WidgetUpdater {

    private val mutex = Mutex()

    override fun requestUpdate() {
        scope.launch {
            mutex.withLock {
                try {
                    refresh()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Updating the widget failed", e)
                }
            }
        }
    }

    private suspend fun refresh() {
        val ids = GlanceAppWidgetManager(context).getGlanceIds(MisGastosWidget::class.java)
        if (ids.isEmpty()) return
        // Título y total salen del MISMO día: nunca el total de un mes con el nombre de otro.
        val today = LocalDate.now()
        val uid = session.currentUid
        val data = WidgetData(
            month = widgetTitleMonth(today),
            state = widgetState(uid, uid?.let { readMonth(firestore, it, today) }),
        )
        val widget = MisGastosWidget()
        ids.forEach { id ->
            updateAppWidgetState(context, id) { prefs -> prefs.putWidgetData(data) }
            widget.update(context, id)
        }
    }

    private companion object {
        const val TAG = "GlanceWidgetUpdater"
    }
}
