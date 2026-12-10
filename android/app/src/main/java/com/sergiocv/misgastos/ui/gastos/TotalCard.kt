package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.Comparison
import com.sergiocv.misgastos.model.Trend
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.misGastosColors
import com.sergiocv.misgastos.ui.theme.totalBrush

/** Cuánto sube la tarjeta flotante sobre el borde de abajo del bloque del total. */
val FloatingCardOverlap = 34.dp

/**
 * Bloque del total del rediseño B: continúa el degradado de la cabecera fija (empieza en su tono
 * intermedio, ver totalBrush) a todo el ancho y acaba con las esquinas de abajo redondeadas.
 * Contiene "TOTAL · DICIEMBRE", el importe, el nº de movimientos, si hay [comparison], la
 * píldora y, en la vista Mensual, el bloque del presupuesto ([budget]). Abajo deja SIEMPRE el hueco donde monta la tarjeta flotante: si dependiera de si hay
 * tarjeta, el bloque cambiaría de alto al llegar los datos y la pantalla daría un salto.
 */
@Composable
fun TotalCard(
    caption: String,
    totalCents: Long,
    countLabel: String,
    comparison: Comparison?,
    modifier: Modifier = Modifier,
    budget: BudgetUiState = BudgetUiState.Hidden,
    onBudgetClick: () -> Unit = {},
) {
    // Blanco fijo, no onPrimary: en tema oscuro onPrimary es verde muy oscuro y sobre el
    // degradado oscuro no se leería. Blanco sobre el degradado: ≥ 4,5:1 (ver Color.kt).
    val textColor = Color.White
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                misGastosColors().totalBrush(),
                RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
            )
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = FloatingCardOverlap + 14.dp),
    ) {
        Text(
            caption.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor.copy(alpha = 0.85f),
        )
        Text(
            formatCents(totalCents),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
        )
        Text(
            countLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor.copy(alpha = 0.9f),
        )
        // La comparación llega un instante después que el total (depende de otra escucha).
        // La clave es "hay o no hay": aparecer y desaparecer se animan (fundido y la tarjeta
        // crece o encoge suave); si solo cambia el porcentaje, se actualiza sin animación.
        // Como en GastosScreen, cada contenido recibe SU valor: la píldora que se va sigue
        // teniendo su texto mientras se desvanece.
        AnimatedContent(
            targetState = comparison,
            contentKey = { it != null },
            transitionSpec = {
                fadeIn(tween(PILL_ENTER_MS)) togetherWith fadeOut(tween(PILL_EXIT_MS)) using
                    SizeTransform { _, _ -> tween(PILL_ENTER_MS) }
            },
            label = "comparison",
        ) { shown ->
            if (shown != null) ComparisonPill(shown, Modifier.padding(top = 10.dp))
        }
        // El presupuesto también llega por su cuenta: la misma animación que la píldora. La clave
        // es el TIPO (oculto, enlace o bloque): si solo cambian los importes, no hay transición.
        AnimatedContent(
            targetState = budget,
            contentKey = { it::class },
            transitionSpec = {
                fadeIn(tween(PILL_ENTER_MS)) togetherWith fadeOut(tween(PILL_EXIT_MS)) using
                    SizeTransform { _, _ -> tween(PILL_ENTER_MS) }
            },
            label = "budget",
        ) { shown ->
            BudgetSummary(shown, onBudgetClick, Modifier.padding(top = 6.dp))
        }
    }
}

private const val PILL_ENTER_MS = 250
private const val PILL_EXIT_MS = 150

/**
 * El bloque es verde: un ▼ verde encima no se leería. Por eso el texto va sobre una
 * píldora del color de fondo (surface), donde rojo, verde y gris tienen contraste ≥ 4,5.
 */
@Composable
private fun ComparisonPill(comparison: Comparison, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val textColor = when (comparison.trend) {
        Trend.UP -> misGastosColors().trendUp
        Trend.DOWN -> colors.primary
        Trend.SAME -> colors.onSurfaceVariant
    }
    Text(
        comparison.text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
        modifier = modifier
            .background(colors.surface, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Preview
@Composable
private fun TotalCardPreview() {
    MisGastosTheme {
        TotalCard(
            caption = "Total · Diciembre",
            totalCents = 111519,
            countLabel = "8 movimientos",
            comparison = Comparison("▼ 18 % · noviembre: 1.360,00 €", Trend.DOWN),
        )
    }
}

@Preview
@Composable
private fun TotalCardUpPreview() {
    MisGastosTheme {
        TotalCard(
            caption = "Total · 2026",
            totalCents = 1250000,
            countLabel = "143 movimientos",
            comparison = Comparison("▲ 12 % · 2025: 11.160,71 €", Trend.UP),
        )
    }
}
