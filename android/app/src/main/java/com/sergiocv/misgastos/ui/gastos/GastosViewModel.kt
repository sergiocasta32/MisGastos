package com.sergiocv.misgastos.ui.gastos

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.data.AuthRepository
import com.sergiocv.misgastos.data.GastosRepository
import com.sergiocv.misgastos.model.Period
import com.sergiocv.misgastos.model.ViewMode
import com.sergiocv.misgastos.model.summarize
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
import java.time.LocalDate

/** Pantalla principal: periodo visible y gastos de ese periodo en tiempo real. */
class GastosViewModel(
    private val gastos: GastosRepository,
    auth: AuthRepository,
) : ViewModel() {

    /**
     * Qué periodo se ve. Se guarda la vista y un mes de referencia (día 1) por separado,
     * como `cur` en la web: así, al pasar de Anual a Mensual se vuelve al mes en el que estabas.
     */
    private data class Selection(val mode: ViewMode, val month: LocalDate) {
        val period: Period get() = Period.of(mode, month)
    }

    private val selection = MutableStateFlow(Selection(ViewMode.MONTH, LocalDate.now().withDayOfMonth(1)))

    private val messageChannel = Channel<String>(Channel.BUFFERED)

    /** Avisos de una sola vez para el Snackbar (no forman parte del estado). */
    val messages: Flow<String> = messageChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<GastosUiState> =
        combine(
            auth.currentUser.map { it?.uid }.distinctUntilChanged(),
            selection.map { it.period }.distinctUntilChanged(),
        ) { uid, period -> uid to period }
            // Cada vez que cambia el usuario o el periodo, cancela la escucha anterior y empieza otra.
            .flatMapLatest { (uid, period) -> watchPeriod(uid, period) }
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

    private fun watchPeriod(uid: String?, period: Period): Flow<GastosUiState> {
        if (uid == null) return flowOf(emptyState(period, loading = false))
        return gastos.watch(uid, period)
            .map { GastosUiState(period, summarize(it), loading = false) }
            // Al empezar, lista vacía y "Cargando…": nunca se queda a la vista el periodo anterior.
            .onStart { emit(emptyState(period, loading = true)) }
            .catch { error ->
                Log.w(TAG, "Listening to expenses failed", error)
                messageChannel.trySend("No se pudieron cargar los gastos")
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
                GastosViewModel(container.gastosRepository, container.authRepository)
            }
        }
    }
}
