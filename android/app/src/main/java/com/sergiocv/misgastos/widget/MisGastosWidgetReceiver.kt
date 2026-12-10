package com.sergiocv.misgastos.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * El "buzón" del widget que Android conoce (registrado en el manifest): recibe del sistema los
 * avisos de añadir, actualizar cada 30 min o quitar el widget, y se los pasa a [MisGastosWidget].
 */
class MisGastosWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MisGastosWidget()
}
