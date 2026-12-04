package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.model.CONCEPT_MAX
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.centsToInput
import com.sergiocv.misgastos.model.shortLabel
import com.sergiocv.misgastos.model.toUtcMillis
import com.sergiocv.misgastos.model.utcMillisToLocalDate
import java.time.LocalDate

/**
 * Hoja inferior para añadir o editar un gasto.
 * [onSave] devuelve false si el importe no es válido: entonces la hoja sigue abierta
 * y el campo se marca en rojo.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GastoSheet(
    editor: EditorState,
    onSave: (concept: String, amount: String, category: Category, date: LocalDate) -> Boolean,
    onDelete: (Gasto) -> Unit,
    onDismiss: () -> Unit,
) {
    val gasto = editor.gasto
    // rememberSaveable: los valores sobreviven al giro de pantalla mientras la hoja está abierta.
    var amount by rememberSaveable { mutableStateOf(gasto?.let { centsToInput(it.amountCents) } ?: "") }
    var concept by rememberSaveable { mutableStateOf(gasto?.concept ?: "") }
    var category by rememberSaveable { mutableStateOf(gasto?.category ?: Category.COMIDA) }
    var date by rememberSaveable { mutableStateOf(gasto?.date ?: LocalDate.now()) }
    var amountError by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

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
                if (gasto == null) "Nuevo gasto" else "Editar gasto",
                style = MaterialTheme.typography.titleLarge,
            )

            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    amountError = false
                },
                label = { Text("Importe (€)") },
                isError = amountError,
                supportingText = { if (amountError) Text("Importe no válido") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = concept,
                onValueChange = { if (it.length <= CONCEPT_MAX) concept = it },
                label = { Text("Concepto") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Campo de solo lectura: un toque encima abre el calendario.
            Box {
                OutlinedTextField(
                    value = "${date.shortLabel()} ${date.year}",
                    onValueChange = {},
                    label = { Text("Fecha") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .clickable { showDatePicker = true },
                )
            }

            Text("Categoría", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { option ->
                    FilterChip(
                        selected = option == category,
                        onClick = { category = option },
                        label = { Text("${option.icon} ${option.label}") },
                    )
                }
            }

            Button(
                onClick = { amountError = !onSave(concept, amount, category, date) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Guardar gasto")
            }

            if (gasto != null) {
                TextButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Borrar gasto", color = MaterialTheme.colorScheme.error)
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
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (confirmDelete && gasto != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Borrar «${gasto.concept}»?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(gasto)
                    },
                ) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            },
        )
    }
}
