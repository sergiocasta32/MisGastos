package com.sergiocv.misgastos.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sergiocv.misgastos.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * Fichero de ajustes del dispositivo ("settings.preferences_pb").
 * Debe haber UNA sola instancia por fichero: por eso es una propiedad de nivel superior.
 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Guarda en el móvil el tema elegido con ◐ (no se sincroniza con la web ni con Firestore). */
class ThemeRepository(private val dataStore: DataStore<Preferences>) {

    /** Tema guardado; SYSTEM si nunca se ha pulsado ◐ o el fichero no se puede leer. */
    val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            val saved = prefs[THEME_MODE]
            ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.SYSTEM
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[THEME_MODE] = mode.name }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
