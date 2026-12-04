package com.sergiocv.misgastos.ui.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.data.ThemeRepository
import com.sergiocv.misgastos.model.ThemeMode
import com.sergiocv.misgastos.model.toggled
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Tema de la app: lo lee de DataStore y lo cambia con el botón ◐. */
class ThemeViewModel(private val repository: ThemeRepository) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = repository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeMode.SYSTEM,
    )

    /** [systemDark]: si el móvil está ahora en modo oscuro (para saber qué se está viendo). */
    fun toggle(systemDark: Boolean) {
        viewModelScope.launch {
            repository.setThemeMode(themeMode.value.toggled(systemDark))
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MisGastosApplication).container
                ThemeViewModel(container.themeRepository)
            }
        }
    }
}
