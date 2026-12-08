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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.Comparison
import com.sergiocv.misgastos.model.Trend
import com.sergiocv.misgastos.model.formatCents
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.TrendUpDark
import com.sergiocv.misgastos.ui.theme.TrendUpLight

/**
 * Tarjeta de color primario con el total del periodo ("TOTAL · DICIEMBRE", importe, nº de
 * movimientos) y, si hay [comparison], la píldora con la variación frente al periodo anterior.
 */
@Composable
fun TotalCard(
    caption: String,
    totalCents: Long,
    countLabel: String,
    comparison: Comparison?,
    modifier: Modifier = Modifier,
) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Text(
            caption.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = onPrimary.copy(alpha = 0.85f),
        )
        Text(
            formatCents(totalCents),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            color = onPrimary,
        )
        Text(
            countLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = onPrimary.copy(alpha = 0.9f),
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
    }
}

private const val PILL_ENTER_MS = 250
private const val PILL_EXIT_MS = 150

/**
 * La tarjeta es verde: un ▼ verde encima no se leería. Por eso el texto va sobre una
 * píldora del color de fondo (surface), donde rojo, verde y gris tienen contraste ≥ 4,5.
 */
@Composable
private fun ComparisonPill(comparison: Comparison, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // MaterialTheme no dice si el tema es oscuro; un fondo con poca luminancia lo es.
    val dark = colors.surface.luminance() < 0.5f
    val textColor = when (comparison.trend) {
        Trend.UP -> if (dark) TrendUpDark else TrendUpLight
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
