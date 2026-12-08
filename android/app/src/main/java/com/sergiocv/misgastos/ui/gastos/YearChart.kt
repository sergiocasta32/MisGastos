package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.MONTHS
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme

/** Alto de la zona de barras: la del mes de mayor gasto llega hasta arriba. */
private val ChartHeight = 96.dp

/** Un mes a 0 se ve como una raya, no desaparece. */
private val MinBarHeight = 3.dp

/** Lo que tarda una barra en crecer o ajustarse a su nueva altura. */
private const val BAR_GROW_MS = 250

/**
 * Gráfico de la vista Anual: 12 barras (enero → diciembre) proporcionales al mes de mayor
 * gasto, con la inicial del mes debajo. Pulsar una llama a [onMonthClick] con el mes (1–12).
 * Hecho con cajas, sin librerías de gráficos.
 */
@Composable
fun YearChart(
    totals: List<Long>,
    onMonthClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val max = totals.maxOrNull() ?: 0L
    val barColor = MaterialTheme.colorScheme.primary
    val inPreview = LocalInspectionMode.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        totals.forEachIndexed { index, cents ->
            // TalkBack lee "Marzo: 120,00 €, botón".
            val label = "${MONTHS[index]}: ${formatCents(cents)}"
            val fraction = if (max == 0L) 0f else cents.toFloat() / max
            // Empieza en 0: al aparecer el gráfico (entrar en Anual, cambiar de año) las barras
            // crecen desde la raya. Si luego cambia el total del mes, va suave a la nueva altura.
            // remember dentro del bucle es seguro: siempre son 12 barras en el mismo orden.
            // En la preview de Android Studio no corren efectos: ahí se parte ya de la altura final.
            val animated = remember { Animatable(if (inPreview) fraction else 0f) }
            LaunchedEffect(fraction) {
                animated.animateTo(fraction, tween(BAR_GROW_MS))
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Button) { onMonthClick(index + 1) }
                    .semantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .height(ChartHeight)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.7f)
                            .height((ChartHeight * animated.value).coerceAtLeast(MinBarHeight))
                            .background(barColor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                    )
                }
                Text(
                    MONTHS[index].first().toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Sin esto, TalkBack leería también la inicial ("M") tras la descripción.
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clearAndSetSemantics {},
                )
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun YearChartPreview() {
    MisGastosTheme {
        YearChart(
            totals = listOf(84000, 91000, 78000, 120000, 0, 65000, 99000, 45000, 0, 0, 0, 0),
            onMonthClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
