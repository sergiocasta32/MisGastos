package com.sergiocv.misgastos.ui.gastos

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.MONTHS
import com.sergiocv.misgastos.model.YearLine
import com.sergiocv.misgastos.model.monthAccessibilityLabel
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.misGastosColors

/** Alto de la zona de dibujo del gráfico. */
private val ChartHeight = 110.dp

/** Duración de las animaciones del gráfico (subir al aparecer, ajustar un total, fundido). */
private const val CHART_ANIM_MS = 250

/** Cómo se dibuja cada línea: la del año visible y las dos comparadas (por orden de encendido). */
private enum class LineStyle { SOLID, DASHED, DOTTED }

/**
 * Gráfico de la vista Anual: la línea del año visible con su área y, superpuestas, las de los
 * años comparados. Encima, los chips para elegir qué años comparar. Pulsar la columna de un mes
 * llama a [onMonthClick] con ese mes (1–12) del año visible. Dibujado con Canvas, sin librerías.
 */
@Composable
fun YearChart(
    chart: YearChartState,
    onMonthClick: (Int) -> Unit,
    onToggleYear: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        // Con un solo año posible no hay nada que comparar: sin fila de chips.
        if (chart.availableYears.size > 1) {
            YearChips(chart, onToggleYear, Modifier.padding(bottom = 10.dp))
        }
        LineChart(chart, onMonthClick)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            MONTHS.forEach { name ->
                Text(
                    name.first().toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // Centrada bajo su columna; sin esto TalkBack leería también la inicial.
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics {},
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Estilo de la línea de un año comparado según su posición en el orden de encendido. */
private fun comparedStyle(slot: Int) = if (slot == 0) LineStyle.DASHED else LineStyle.DOTTED

@Composable
private fun lineColor(style: LineStyle): Color {
    val brand = misGastosColors()
    return when (style) {
        LineStyle.SOLID -> MaterialTheme.colorScheme.primary
        LineStyle.DASHED -> brand.compareLine1
        LineStyle.DOTTED -> brand.compareLine2
    }
}

/** Una línea ya lista para dibujar: valores 0–1 (null = sin dato), color, trazo y opacidad. */
private class DrawnLine(val fractions: List<Float?>, val color: Color, val style: LineStyle, val alpha: Float)

@Composable
private fun LineChart(chart: YearChartState, onMonthClick: (Int) -> Unit) {
    val inPreview = LocalInspectionMode.current
    // Escala común: el punto más alto de todas las líneas visibles llega arriba.
    val allLines = listOf(chart.visible) + chart.compared
    val max = allLines.flatMap { it.totals.filterNotNull() }.maxOrNull()?.coerceAtLeast(1L) ?: 1L

    // Al aparecer el gráfico, las líneas suben desde la base. AnimatedContent crea un gráfico
    // nuevo por periodo, así que cada año visible vuelve a empezar desde 0.
    val rise = remember { Animatable(if (inPreview) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(CHART_ANIM_MS)) }

    val visible = DrawnLine(
        fractions = animatedFractions(chart.visible, max),
        color = lineColor(LineStyle.SOLID),
        style = LineStyle.SOLID,
        alpha = 1f,
    )
    val compared = chart.compared.map { line ->
        // key: cada año comparado conserva SU estado de animación aunque cambie su posición.
        key(line.year) {
            val style = comparedStyle(chart.comparedYears.indexOf(line.year).coerceAtLeast(0))
            // Una línea recién encendida aparece con un fundido.
            val fade = remember { Animatable(if (inPreview) 1f else 0f) }
            LaunchedEffect(Unit) { fade.animateTo(1f, tween(CHART_ANIM_MS)) }
            DrawnLine(animatedFractions(line, max), lineColor(style), style, fade.value)
        }
    }
    val pointFill = misGastosColors().card

    Box(
        Modifier
            .fillMaxWidth()
            .height(ChartHeight),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val geometry = ChartGeometry(size.width, size.height, rise.value, padTop = 6.dp.toPx(), padBottom = 4.dp.toPx())
            // Primero las comparadas y encima la del año visible.
            compared.forEach { drawComparedLine(it, geometry) }
            drawVisibleLine(visible, geometry, pointFill)
        }
        // Columnas pulsables a todo el alto: más fácil de acertar que un punto de 5 dp.
        Row(Modifier.matchParentSize()) {
            repeat(12) { index ->
                val label = monthAccessibilityLabel(index, allLines)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(role = Role.Button) { onMonthClick(index + 1) }
                        .semantics { contentDescription = label },
                )
            }
        }
    }
}

/**
 * Valores 0–1 de cada mes respecto a [max], animados: si cambia un total (o la escala), el punto
 * se desliza a su sitio. Siempre 12 llamadas en el mismo orden: Compose identifica cada animación
 * por su posición. Los meses sin dato siguen siendo null (no se animan ni se dibujan).
 */
@Composable
private fun animatedFractions(line: YearLine, max: Long): List<Float?> =
    line.totals.mapIndexed { index, cents ->
        val target = (cents ?: 0L).toFloat() / max
        val animated = animateFloatAsState(target, tween(CHART_ANIM_MS), label = "month-$index").value
        if (cents == null) null else animated
    }

/** Dónde cae cada mes (x) y cada valor (y) dentro del Canvas. */
private class ChartGeometry(width: Float, height: Float, private val rise: Float, padTop: Float, padBottom: Float) {
    private val columnWidth = width / 12
    val base = height - padBottom
    private val plotHeight = base - padTop

    /** Centro de la columna del mes: coincide con la zona pulsable y con la inicial de debajo. */
    fun x(month: Int) = columnWidth * (month + 0.5f)

    /** Al aparecer (rise < 1) los puntos están más cerca de la base. */
    fun y(fraction: Float) = base - fraction * plotHeight * rise
}

/** Puntos de la línea hasta el primer mes sin dato (en el año en curso, los futuros van al final). */
private fun DrawnLine.points(geometry: ChartGeometry): List<Offset> =
    fractions.takeWhile { it != null }.mapIndexed { month, fraction -> Offset(geometry.x(month), geometry.y(fraction!!)) }

private fun DrawScope.drawVisibleLine(line: DrawnLine, geometry: ChartGeometry, pointFill: Color) {
    val points = line.points(geometry)
    if (points.isEmpty()) return
    // Área: la línea y, por debajo, cerrada contra la base; degradado del verde hacia transparente.
    val area = Path().apply {
        moveTo(points.first().x, geometry.base)
        points.forEach { lineTo(it.x, it.y) }
        lineTo(points.last().x, geometry.base)
        close()
    }
    drawPath(
        area,
        Brush.verticalGradient(
            listOf(line.color.copy(alpha = 0.32f), line.color.copy(alpha = 0f)),
            startY = points.minOf { it.y },
            endY = geometry.base,
        ),
    )
    drawPath(
        linePath(points),
        line.color,
        style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    points.forEach { point ->
        drawCircle(pointFill, radius = 2.8.dp.toPx(), center = point)
        drawCircle(line.color, radius = 2.8.dp.toPx(), center = point, style = Stroke(width = 1.8.dp.toPx()))
    }
}

private fun DrawScope.drawComparedLine(line: DrawnLine, geometry: ChartGeometry) {
    val points = line.points(geometry)
    if (points.size < 2) return
    drawPath(
        linePath(points),
        line.color,
        alpha = line.alpha,
        style = Stroke(
            width = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = dashEffect(line.style),
        ),
    )
}

private fun linePath(points: List<Offset>) = Path().apply {
    moveTo(points.first().x, points.first().y)
    points.drop(1).forEach { lineTo(it.x, it.y) }
}

/** Discontinua (5 de trazo, 4 de hueco) o de puntos (casi 0 de trazo + punta redonda = un punto). */
private fun DrawScope.dashEffect(style: LineStyle): PathEffect? = when (style) {
    LineStyle.SOLID -> null
    LineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
    LineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(0.1f, 3.5.dp.toPx()))
}

/** Fila de chips con los años; cada uno enciende o apaga su línea. */
@Composable
private fun YearChips(chart: YearChartState, onToggleYear: (Int) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        chart.availableYears.forEach { year ->
            val style = when (year) {
                chart.visible.year -> LineStyle.SOLID
                in chart.comparedYears -> comparedStyle(chart.comparedYears.indexOf(year))
                else -> null
            }
            YearChip(
                year = year,
                style = style,
                // El año visible siempre está encendido: su chip no se puede apagar.
                enabled = year != chart.visible.year,
                onToggle = { onToggleYear(year) },
            )
        }
    }
}

/** Chip de un año. Encendido ([style] no null): fondo tintado y muestra del trazo de su línea. */
@Composable
private fun YearChip(year: Int, style: LineStyle?, enabled: Boolean, onToggle: () -> Unit) {
    val on = style != null
    val color = if (style != null) lineColor(style) else MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .then(
                if (on) {
                    Modifier.background(color.copy(alpha = misGastosColors().chipTintAlpha))
                } else {
                    Modifier.border(1.5.dp, color, CircleShape)
                },
            )
            // Conmutador: TalkBack lo anuncia como casilla marcada o sin marcar.
            .toggleable(value = on, enabled = enabled, role = Role.Checkbox) { onToggle() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (style != null) {
            // Leyenda: un trozo del trazo de su línea (continuo, discontinuo o de puntos).
            Canvas(Modifier.size(width = 14.dp, height = 3.dp)) {
                drawLine(
                    color,
                    start = Offset(0f, size.height / 2),
                    end = Offset(size.width, size.height / 2),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dashEffect(style),
                )
            }
            Box(Modifier.size(5.dp))
        }
        Text(
            year.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun YearChartPreview() {
    MisGastosTheme {
        YearChart(
            chart = YearChartState(
                // Año en curso cortado en marzo; 2025 y 2024 completos.
                visible = YearLine(2026, listOf<Long?>(84200, 91000, 78000) + List<Long?>(9) { null }),
                compared = listOf(
                    YearLine(2025, listOf(79000L, 82000, 90000, 98000, 70000, 85000, 130000, 60000, 80000, 88000, 110000, 125000)),
                    YearLine(2024, listOf(70000L, 76000, 82000, 90000, 64000, 80000, 115000, 58000, 76000, 82000, 102000, 118000)),
                ),
                availableYears = listOf(2026, 2025, 2024, 2023),
                comparedYears = listOf(2025, 2024),
            ),
            onMonthClick = {},
            onToggleYear = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
