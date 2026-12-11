package com.sergiocv.misgastos.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.CATEGORY_COLORS
import com.sergiocv.misgastos.model.CATEGORY_ICONS
import com.sergiocv.misgastos.model.CATEGORY_NAME_MAX
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.CategoryNameError

/** Tamaño de cada opción de icono y de color: 48 dp, el mínimo cómodo para el dedo. */
private val OptionSize = 48.dp

/**
 * Hoja inferior para crear o editar una categoría propia: nombre, icono y color.
 * [onSave] devuelve el error del nombre (la hoja sigue abierta y lo muestra) o null si se guardó.
 * "Borrar categoría" solo aparece al editar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySheet(
    editor: CategoryEditorState,
    onSave: (name: String, icon: String, colorArgb: Long) -> CategoryNameError?,
    onDelete: (Category) -> Unit,
    onDismiss: () -> Unit,
) {
    val category = editor.category
    // rememberSaveable: lo escrito y lo elegido sobreviven al giro de pantalla.
    var name by rememberSaveable { mutableStateOf(category?.label ?: "") }
    var icon by rememberSaveable { mutableStateOf(category?.icon ?: CATEGORY_ICONS.first()) }
    var color by rememberSaveable { mutableLongStateOf(category?.colorArgb ?: editor.defaultColor) }
    var error by rememberSaveable { mutableStateOf<CategoryNameError?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (category == null) R.string.category_new_title else R.string.category_edit_title),
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= CATEGORY_NAME_MAX) {
                        name = it
                        error = null
                    }
                },
                label = { Text(stringResource(R.string.category_name)) },
                isError = error != null,
                supportingText = { error?.let { Text(stringResource(it.textRes())) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.category_icon), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CATEGORY_ICONS.forEach { option ->
                    IconOption(icon = option, selected = option == icon, color = Color(color)) { icon = option }
                }
            }

            Text(stringResource(R.string.category_color), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CATEGORY_COLORS.forEachIndexed { index, option ->
                    ColorOption(
                        color = Color(option),
                        selected = option == color,
                        description = stringResource(R.string.category_color_option, index + 1),
                    ) { color = option }
                }
            }

            Button(
                onClick = { error = onSave(name, icon, color) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.category_save))
            }
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.category_cancel))
            }
            if (category != null) {
                TextButton(onClick = { onDelete(category) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.category_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Texto de cada error del nombre. */
private fun CategoryNameError.textRes(): Int = when (this) {
    CategoryNameError.EMPTY -> R.string.category_error_empty
    CategoryNameError.TOO_LONG -> R.string.category_error_too_long
    CategoryNameError.DUPLICATE -> R.string.category_error_duplicate
}

/**
 * Un icono elegible. El elegido va sobre un círculo del color de la categoría (así se ve cómo
 * quedará) y los demás sobre fondo neutro. selectable: TalkBack lo anuncia como seleccionado.
 */
@Composable
private fun IconOption(icon: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(OptionSize)
            .background(
                if (selected) color else MaterialTheme.colorScheme.surfaceVariant,
                RoundedCornerShape(12.dp),
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(icon, fontSize = 22.sp)
    }
}

/**
 * Un color elegible. El elegido lleva una ✓ blanca y un borde: no se distingue solo por el color.
 * [description] es lo que lee TalkBack ("Color 3"), porque el color en sí no se puede leer.
 */
@Composable
private fun ColorOption(color: Color, selected: Boolean, description: String, onClick: () -> Unit) {
    Box(
        // El orden importa: selectable va antes de los padding para que se pueda tocar en los
        // 48 dp enteros, no solo en el círculo pintado.
        modifier = Modifier
            .size(OptionSize)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(4.dp)
            .then(
                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
            )
            .padding(if (selected) 5.dp else 0.dp)
            .background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
    }
}
