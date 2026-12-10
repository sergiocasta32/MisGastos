package com.sergiocv.misgastos.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.sergiocv.misgastos.ACTION_ADD_GASTO
import com.sergiocv.misgastos.MainActivity
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.formatCents
import java.time.LocalDate

/**
 * Widget de la pantalla de inicio: "Mis Gastos · Diciembre", el total del mes y un "+".
 * Glance se escribe parecido a Compose, pero sus piezas son otras (androidx.glance.*): al final se
 * convierte en las vistas limitadas que permite un widget.
 *
 * Cada actualización (al escribir desde la app, al cambiar de sesión, cada 30 min o al añadirlo)
 * llama a [provideGlance]: lee el mes UNA vez y pinta el resultado.
 */
class MisGastosWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Título y total salen del MISMO día: nunca el total de un mes con el nombre de otro.
        val today = LocalDate.now()
        val uid = Firebase.auth.currentUser?.uid
        val firestore = (context.applicationContext as MisGastosApplication).container.firestore
        val state = widgetState(uid, uid?.let { readMonth(firestore, it, today) })

        val title = context.getString(R.string.widget_title, widgetTitleMonth(today))
        val amount = when (state) {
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

        provideContent {
            WidgetContent(title = title, amount = amount, addLabel = addLabel, addIntent = addIntent)
        }
    }
}

private val White = ColorProvider(Color.White)

@Composable
private fun WidgetContent(title: String, amount: String, addLabel: String, addIntent: Intent) {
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
