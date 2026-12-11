package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.CONCEPT_MAX
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.centsToInput
import com.sergiocv.misgastos.model.resolveCategory
import com.sergiocv.misgastos.model.shortLabel
import com.sergiocv.misgastos.model.toUtcMillis
import com.sergiocv.misgastos.model.utcMillisToLocalDate
import java.time.LocalDate

/**
 * Hoja inferior para añadir o editar un gasto.
 * [onSave] devuelve false si el importe no es válido: entonces la hoja sigue abierta
 * y el campo se marca en rojo. [categories] es la lista vigente (fijas + propias).
 *
 * "➕ Nueva" ([onNewCategory]) abre la hoja de categoría encima. Cuando se guarda, llega su id en
 * [pickedCategoryId]: se deja elegida y se avisa con [onPickedCategoryConsumed] para no volver a
 * aplicarla. Con [canAddCategory] false (máximo alcanzado) el chip sale desactivado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GastoSheet(
    editor: EditorState,
    categories: List<Category>,
    canAddCategory: Boolean,
    pickedCategoryId: String?,
    onNewCategory: () -> Unit,
    onPickedCategoryConsumed: () -> Unit,
    onSave: (concept: String, amount: String, categoryId: String, date: LocalDate) -> Boolean,
    onDelete: (Gasto) -> Unit,
    onDismiss: () -> Unit,
) {
    val gasto = editor.gasto
    // rememberSaveable: los valores sobreviven al giro de pantalla mientras la hoja está abierta.
    var amount by rememberSaveable { mutableStateOf(gasto?.let { centsToInput(it.amountCents) } ?: "") }
    var concept by rememberSaveable { mutableStateOf(gasto?.concept ?: "") }
    // Se guarda el id (un String se guarda solo al girar). Si la categoría del gasto ya no
    // existe, sale elegida "Otros", que es como se ve el gasto.
    var categoryId by rememberSaveable {
        mutableStateOf(gasto?.let { resolveCategory(it.categoryId, categories).id } ?: Category.COMIDA.id)
    }
    var date by rememberSaveable { mutableStateOf(gasto?.date ?: LocalDate.now()) }
    var amountError by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    // La categoría recién creada con "➕ Nueva" queda elegida (una sola vez).
    LaunchedEffect(pickedCategoryId) {
        if (pickedCategoryId != null) {
            categoryId = pickedCategoryId
            onPickedCategoryConsumed()
        }
    }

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
                stringResource(if (gasto == null) R.string.sheet_new_title else R.string.sheet_edit_title),
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    amountError = false
                },
                label = { Text(stringResource(R.string.sheet_amount_label)) },
                isError = amountError,
                supportingText = { if (amountError) Text(stringResource(R.string.sheet_amount_invalid)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = concept,
                onValueChange = { if (it.length <= CONCEPT_MAX) concept = it },
                label = { Text(stringResource(R.string.sheet_concept_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Campo de solo lectura: un toque encima abre el calendario.
            Box {
                OutlinedTextField(
                    value = "${date.shortLabel()} ${date.year}",
                    onValueChange = {},
                    label = { Text(stringResource(R.string.sheet_date_label)) },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable { showDatePicker = true },
                )
            }

            Text(stringResource(R.string.sheet_category_label), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { option ->
                    FilterChip(
                        selected = option.id == categoryId,
                        onClick = { categoryId = option.id },
                        label = { Text("${option.icon} ${option.label}") },
                    )
                }
                // Último chip: crear una categoría sin salir del gasto. Al máximo, desactivado y
                // diciendo por qué.
                FilterChip(
                    selected = false,
                    onClick = onNewCategory,
                    enabled = canAddCategory,
                    label = {
                        Text(stringResource(if (canAddCategory) R.string.sheet_new_category else R.string.categories_limit))
                    },
                )
            }

            Button(
                onClick = { amountError = !onSave(concept, amount, categoryId, date) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.sheet_save))
            }

            if (gasto != null) {
                TextButton(
                    // Sin confirmación: se borra al momento y la pantalla ofrece "Deshacer".
                    onClick = { onDelete(gasto) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.sheet_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showDatePicker) {
        // El DatePicker trabaja con la medianoche UTC del día: por eso toUtcMillis/utcMillisToLocalDate.
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { date = utcMillisToLocalDate(it) }
                        showDatePicker = false
                    },
                ) { Text(stringResource(R.string.accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
