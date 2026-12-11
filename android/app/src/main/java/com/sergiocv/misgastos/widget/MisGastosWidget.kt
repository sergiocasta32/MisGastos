package com.sergiocv.misgastos.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sergiocv.misgastos.ACTION_ADD_GASTO
import com.sergiocv.misgastos.MainActivity
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.formatCents
import java.time.LocalDate

/**
 * Widget de la pantalla de inicio: "Mis Gastos · Diciembre", el total del mes y un "+".
 * Glance se escribe parecido a Compose, pero sus piezas son otras (androidx.glance.*): al final se
 * convierte en las vistas limitadas que permite un widget.
 *
 * Solo PINTA lo que [GlanceWidgetUpdater] dejó en su estado (lee Firebase y lo guarda ahí). Si aún
 * no hay nada guardado (recién puesto), enseña "—" con el mes de hoy hasta que llegue.
 */
class MisGastosWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val placeholder = WidgetData(widgetTitleMonth(LocalDate.now()), WidgetState.Unavailable)
        provideContent {
            // currentState: el estado guardado de ESTE widget. Al guardar uno nuevo y pedir
            // update(), Glance lo recarga y vuelve a pintar.
            val data = currentState<Preferences>().widgetData() ?: placeholder
            WidgetContent(data)
        }
    }
}

private val White = ColorProvider(Color.White)

@Composable
private fun WidgetContent(data: WidgetData) {
    val context = LocalContext.current
    val title = context.getString(R.string.widget_title, data.month)
    val amount = when (val state = data.state) {
        WidgetState.SignedOut -> context.getString(R.string.widget_sign_in)
        WidgetState.Unavailable -> context.getString(R.string.widget_unavailable)
        is WidgetState.Total -> formatCents(state.cents)
    }
    val addLabel = context.getString(R.string.shortcut_add_gasto)
    // Misma acción que el atajo del icono. CLEAR_TOP + singleTop: con la app abierta llega a
    // onNewIntent de la pantalla que ya existe, en vez de abrir otra encima.
    val addIntent = Intent(context, MainActivity::class.java)
        .setAction(ACTION_ADD_GASTO)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            // Tocar fuera del "+" abre la app en su pantalla principal.
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                title,
                style = TextStyle(color = White, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            Text(
                amount,
                style = TextStyle(color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
        }
        Box(
            modifier = GlanceModifier
                .size(44.dp)
                .background(ImageProvider(R.drawable.widget_add_background))
                .clickable(actionStartActivity(addIntent))
                .semantics { contentDescription = addLabel },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = TextStyle(color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold))
        }
    }
}
