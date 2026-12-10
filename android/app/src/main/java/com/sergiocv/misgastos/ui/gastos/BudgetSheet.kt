package com.sergiocv.misgastos.ui.gastos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.model.centsToInput

/**
 * Hoja inferior para poner, cambiar o quitar el presupuesto mensual.
 * [onSave] devuelve false si el importe no es válido: la hoja sigue abierta y el campo en rojo.
 * "Quitar presupuesto" solo aparece si ya hay uno.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetSheet(
    editor: BudgetEditorState,
    onSave: (amount: String) -> Boolean,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    // rememberSaveable: el texto sobrevive al giro de pantalla mientras la hoja está abierta.
    var amount by rememberSaveable { mutableStateOf(editor.currentCents?.let(::centsToInput) ?: "") }
    var amountError by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.budget_sheet_title), style = MaterialTheme.typography.titleLarge)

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

            Button(
                onClick = { amountError = !onSave(amount) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.budget_save))
            }

            if (editor.currentCents != null) {
                TextButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.budget_clear), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
