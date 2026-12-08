package com.sergiocv.misgastos.ui.gastos

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.data.GastosRepository
import com.sergiocv.misgastos.data.UserSession
import com.sergiocv.misgastos.model.Category
import com.sergiocv.misgastos.model.Gasto
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.buildGastoInput
import com.sergiocv.misgastos.model.summarize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/**
 * Pantalla principal: periodo visible y gastos de ese periodo en tiempo real.
 * Depende de interfaces ([GastosRepository], [UserSession]) y no de Firebase, para poder
 * testearlo en la JVM con dobles falsos. [clock] dice qué día es "hoy" (fijo en los tests).
 */
class GastosViewModel(
    private val gastos: GastosRepository,
    private val session: UserSession,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    /**
     * Qué periodo se ve. Se guarda la vista y un mes de referencia (día 1) por separado,
     * como `cur` en la web: así, al pasar de Anual a Mensual se vuelve al mes en el que estabas.
     */
    private data class Selection(val mode: ViewMode, val month: LocalDate) {
        val period: Period get() = Period.of(mode, month)
    }

    private val selection = MutableStateFlow(Selection(ViewMode.MONTH, LocalDate.now(clock).withDayOfMonth(1)))

    /** Hoja de añadir/editar abierta (null = cerrada). */
    private val editor = MutableStateFlow<EditorState?>(null)

    private val messageChannel = Channel<Int>(Channel.BUFFERED)

    /**
     * Avisos de una sola vez para el Snackbar (no forman parte del estado).
     * Son ids de strings.xml: el ViewModel no tiene Context para leer textos; la pantalla los resuelve.
     */
    val messages: Flow<Int> = messageChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<GastosUiState> =
        combine(
            session.uid.distinctUntilChanged(),
            selection.map { it.period }.distinctUntilChanged(),
        ) { uid, period -> uid to period }
            // Cada vez que cambia el usuario o el periodo, cancela la escucha anterior y empieza otra.
            .flatMapLatest { (uid, period) -> watchPeriod(uid, period) }
            .combine(editor) { state, editing -> state.copy(editing = editing) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyState(selection.value.period, loading = true),
            )

    fun setMode(mode: ViewMode) {
        selection.update { it.copy(mode = mode) }
    }

    /** -1 = periodo anterior (‹), 1 = siguiente (›). */
    fun shiftPeriod(step: Int) {
        selection.update {
            val month = when (it.mode) {
                ViewMode.MONTH -> it.month.plusMonths(step.toLong())
                ViewMode.YEAR -> it.month.plusYears(step.toLong())
            }
            it.copy(month = month)
        }
    }

    fun openNew() {
        editor.value = EditorState(gasto = null)
    }

    fun openEdit(gasto: Gasto) {
        editor.value = EditorState(gasto)
    }

    fun closeEditor() {
        editor.value = null
    }

    /**
     * Guarda el gasto de la hoja. Devuelve false (y no cierra la hoja) si el importe no es válido.
     * No espera al servidor: cierra la hoja al momento y, si luego el servidor lo rechaza,
     * avisa con un Snackbar. Salta al periodo de la fecha del gasto, como la web.
     */
    fun save(conceptText: String, amountText: String, category: Category, date: LocalDate): Boolean {
        val input = buildGastoInput(conceptText, amountText, category, date) ?: return false
        val uid = session.currentUid ?: return false
        val editing = editor.value?.gasto

        // Primero se cierra la hoja; la escritura sigue por su cuenta (sin conexión puede tardar).
        editor.value = null
        selection.update { it.copy(month = input.date.withDayOfMonth(1)) }

        viewModelScope.launch {
            try {
                if (editing == null) {
                    gastos.create(uid, input)
                } else {
                    gastos.update(uid, editing.id, input)
                }
            } catch (e: CancellationException) {
                throw e // La corrutina se canceló (se cerró la pantalla): no es un rechazo.
            } catch (e: Exception) {
                Log.w(TAG, "Saving expense failed", e)
                messageChannel.trySend(R.string.error_save_rejected)
            }
        }
        return true
    }

    /** Borra el gasto sin esperar al servidor y cierra la hoja. */
    fun delete(gasto: Gasto) {
        val uid = session.currentUid ?: return
        editor.value = null

        viewModelScope.launch {
            try {
                gastos.delete(uid, gasto.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Deleting expense failed", e)
                messageChannel.trySend(R.string.error_delete)
            }
        }
    }

    private fun watchPeriod(uid: String?, period: Period): Flow<GastosUiState> {
        if (uid == null) return flowOf(emptyState(period, loading = false))
        return gastos.watch(uid, period)
            .map { GastosUiState(period, summarize(it), loading = false) }
            // Al empezar, lista vacía y "Cargando…": nunca se queda a la vista el periodo anterior.
            .onStart { emit(emptyState(period, loading = true)) }
            .catch { error ->
                Log.w(TAG, "Listening to expenses failed", error)
                messageChannel.trySend(R.string.error_load)
                emit(emptyState(period, loading = false))
            }
    }

    private fun emptyState(period: Period, loading: Boolean) =
        GastosUiState(period, summarize(emptyList()), loading)

    companion object {
        private const val TAG = "GastosViewModel"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MisGastosApplication).container
                GastosViewModel(gastos = container.gastosRepository, session = container.authRepository)
            }
        }
    }
}
