package com.sergiocv.misgastos.ui.gastos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.ui.theme.fullBrush
import com.sergiocv.misgastos.ui.theme.misGastosColors
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Tamaño del botón "+" (redondo). */
val AddButtonSize = 60.dp

/** Margen del "+" con los bordes de la pantalla (el de un botón flotante de Material). */
private val AddButtonMargin = 16.dp

/** Distancia del centro del "+" al centro de cada botón desplegado. */
private val OrbitRadius = 105.dp

/** Curva con un pequeño rebote al final (la misma que la web): el botón se pasa un poco y vuelve. */
private val PopEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** Cuánto tarda en salir "Categoría" después de "Gasto". */
private const val STAGGER_MS = 70

/**
 * "+" desplegable en órbita, como capa encima de toda la pantalla ([BoxScope] de quien lo pinta).
 * Al pulsarlo, el "+" gira hasta ser "×", el fondo se oscurece y salen dos botones redondos
 * girando alrededor del "+" (en sentido contrario a las agujas del reloj) hasta su sitio:
 * "Gasto" arriba (grande, se usa más) y "Categoría" a su izquierda (pequeño). Tocar fuera, "×" o
 * Atrás lo recoge.
 *
 * Va fuera del Scaffold a propósito: el oscurecido tiene que tapar toda la pantalla MENOS este
 * botón, y el hueco floatingActionButton del Scaffold no puede dibujar a pantalla completa.
 */
@Composable
fun BoxScope.AddMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onAddGasto: () -> Unit,
    onAddCategory: () -> Unit,
) {
    BackHandler(enabled = expanded) { onExpandedChange(false) }

    // Fondo oscurecido: aparece y desaparece con fundido; tocarlo recoge el menú.
    AnimatedVisibility(visible = expanded, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                // Sin efecto de pulsación: es fondo, no un botón.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    onExpandedChange(false)
                },
        )
    }

    // Capa del tamaño de la pantalla (sin la barra de navegación) donde se colocan los botones
    // desplegados alrededor del centro del "+".
    Box(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        OrbitItem(
            expanded = expanded,
            angleDegrees = -108f,
            delayMs = 0,
            icon = "€",
            label = stringResource(R.string.add_gasto),
            circleSize = 56.dp,
            background = misGastosColors().fullBrush(),
            iconColor = Color.White,
            onClick = {
                onExpandedChange(false)
                onAddGasto()
            },
        )
        OrbitItem(
            expanded = expanded,
            angleDegrees = -162f,
            delayMs = STAGGER_MS,
            icon = "🏷️",
            label = stringResource(R.string.add_category),
            circleSize = 46.dp,
            background = SolidColor(misGastosColors().card),
            iconColor = MaterialTheme.colorScheme.onSurface,
            onClick = {
                onExpandedChange(false)
                onAddCategory()
            },
        )
        MainButton(
            expanded = expanded,
            onClick = { onExpandedChange(!expanded) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(AddButtonMargin),
        )
    }
}

/**
 * Un botón desplegado. `progress` va de 0 (dentro del "+", apuntando a la derecha) a 1 (en su
 * sitio): en cada fotograma, el ángulo y la distancia salen de él, así que el botón recorre un
 * arco alrededor del "+" mientras se aleja. Con la curva de rebote, `progress` pasa un poco de 1
 * y el botón se pasa de su sitio y vuelve.
 */
@Composable
private fun BoxScope.OrbitItem(
    expanded: Boolean,
    angleDegrees: Float,
    delayMs: Int,
    icon: String,
    label: String,
    circleSize: Dp,
    background: Brush,
    iconColor: Color,
    onClick: () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = if (expanded) tween(500, delayMillis = delayMs, easing = PopEasing) else tween(200),
        label = "orbit-$label",
    )
    // Recogido del todo: ni se pinta ni se puede tocar.
    if (progress == 0f && !expanded) return

    Column(
        modifier = Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                // Centro del "+" dentro de esta capa (abajo a la derecha, con su margen).
                val half = (AddButtonSize / 2 + AddButtonMargin).toPx()
                val centerX = constraints.maxWidth - half
                val centerY = constraints.maxHeight - half
                // Ángulo de 0° (a la derecha) hasta el suyo; distancia de 0 al radio.
                val angle = Math.toRadians((angleDegrees * progress).toDouble())
                val radius = OrbitRadius.toPx() * progress
                val x = centerX + radius * cos(angle)
                val y = centerY + radius * sin(angle)
                // Se coloca con el CENTRO DEL CÍRCULO (no del conjunto con la etiqueta) en ese punto.
                val circleHalf = (circleSize / 2).toPx()
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place((x - placeable.width / 2f).roundToInt(), (y - circleHalf).roundToInt())
                }
            }
            .alpha(progress.coerceIn(0f, 1f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .size(circleSize)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            Text(icon, color = iconColor, fontSize = if (circleSize > 50.dp) 22.sp else 18.sp)
        }
        Text(
            label,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun MainButton(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // El "+" gira 135° (queda como "×") con un muelle que rebota un poco.
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 135f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "add-rotation",
    )
    val description = stringResource(if (expanded) R.string.add_close else R.string.gastos_add)
    val state = stringResource(if (expanded) R.string.add_expanded else R.string.add_collapsed)
    Box(
        modifier = modifier
            .size(AddButtonSize)
            // La sombra va en el mismo modificador que el degradado (igual que el botón de antes).
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(misGastosColors().fullBrush())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                stateDescription = state
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("+", fontSize = 32.sp, color = Color.White, modifier = Modifier.rotate(rotation))
    }
}
