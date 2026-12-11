package com.sergiocv.misgastos.ui.gastos

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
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

/** Alto del botón principal: el de un ExtendedFloatingActionButton de Material 3. */
val AddButtonHeight = 56.dp

private val AddShape = RoundedCornerShape(16.dp)

/** Curva con un pequeño rebote al final (la misma que la web): da el "pop" al aparecer. */
private val PopEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** Cuánto tarda en salir "Categoría" después de "Gasto". */
private const val STAGGER_MS = 60

/**
 * "+ Añadir" desplegable, como capa encima de toda la pantalla ([BoxScope] de quien lo pinta).
 * Al pulsarlo, el "+" gira hasta ser "×", el fondo se oscurece y suben, escalonados, "Gasto"
 * (grande, se usa más) y "Categoría" (pequeño). Tocar fuera, "×" o Atrás lo recoge.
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

    Column(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // De arriba abajo: Categoría (sale la segunda) y Gasto (la primera, la más cercana).
        AnimatedVisibility(visible = expanded, enter = popIn(STAGGER_MS), exit = popOut()) {
            MiniButton(
                icon = "🏷️",
                label = stringResource(R.string.add_category),
                height = 40.dp,
                background = SolidColor(misGastosColors().card),
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    onExpandedChange(false)
                    onAddCategory()
                },
            )
        }
        AnimatedVisibility(visible = expanded, enter = popIn(0), exit = popOut()) {
            MiniButton(
                icon = "€",
                label = stringResource(R.string.add_gasto),
                height = 48.dp,
                background = misGastosColors().fullBrush(),
                contentColor = Color.White,
                onClick = {
                    onExpandedChange(false)
                    onAddGasto()
                },
            )
        }
        MainButton(expanded = expanded, onClick = { onExpandedChange(!expanded) })
    }
}

/** Entrada: sube un poco, crece desde la derecha con rebote y aparece. */
private fun popIn(delayMs: Int): EnterTransition =
    fadeIn(tween(200, delayMillis = delayMs)) +
        scaleIn(
            animationSpec = tween(300, delayMillis = delayMs, easing = PopEasing),
            initialScale = 0.6f,
            transformOrigin = TransformOrigin(1f, 0.5f),
        ) +
        slideInVertically(tween(300, delayMillis = delayMs, easing = PopEasing)) { it / 3 }

/** Salida: rápida y sin rebote. */
private fun popOut(): ExitTransition =
    fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.6f, transformOrigin = TransformOrigin(1f, 0.5f))

@Composable
private fun MainButton(expanded: Boolean, onClick: () -> Unit) {
    // El "+" gira 135° (queda como "×") con un muelle que rebota un poco.
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 135f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "add-rotation",
    )
    val description = stringResource(if (expanded) R.string.add_close else R.string.gastos_add)
    val state = stringResource(if (expanded) R.string.add_expanded else R.string.add_collapsed)
    Row(
        modifier = Modifier
            .height(AddButtonHeight)
            // La sombra va en el mismo modificador que el degradado (igual que el botón de antes).
            .shadow(6.dp, AddShape)
            .clip(AddShape)
            .background(misGastosColors().fullBrush())
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                stateDescription = state
            }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("+", fontSize = 22.sp, color = Color.White, modifier = Modifier.rotate(rotation))
        Text(stringResource(R.string.gastos_add), color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Botón pequeño del menú. Se ve de [height] de alto, pero se puede tocar en 48 dp (el mínimo
 * cómodo para el dedo): el clic va en una caja de 48 dp y el efecto de pulsación (ripple) se
 * pinta solo en la parte visible, gracias a compartir el mismo [MutableInteractionSource].
 */
@Composable
private fun MiniButton(
    icon: String,
    label: String,
    height: Dp,
    background: Brush,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(height)
                .shadow(4.dp, AddShape)
                .clip(AddShape)
                .background(background)
                .indication(interaction, ripple())
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(icon, color = contentColor)
            Text(label, color = contentColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}
