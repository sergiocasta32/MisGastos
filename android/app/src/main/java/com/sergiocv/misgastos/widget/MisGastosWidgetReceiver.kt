package com.sergiocv.misgastos.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.sergiocv.misgastos.MisGastosApplication

/**
 * El "buzón" del widget que Android conoce (registrado en el manifest): recibe del sistema los
 * avisos de añadir, actualizar cada 30 min o quitar el widget.
 */
class MisGastosWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MisGastosWidget()

    /**
     * Al añadirlo y cada 30 min: Glance lo repinta con lo guardado (super) y además se vuelve a
     * leer el mes, que es lo que recoge los cambios hechos desde la web y el cambio de mes.
     */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        (context.applicationContext as MisGastosApplication).container.widgetUpdater.requestUpdate()
    }
}
