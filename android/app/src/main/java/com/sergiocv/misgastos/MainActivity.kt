package com.sergiocv.misgastos

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sergiocv.misgastos.model.isDark
import com.sergiocv.misgastos.ui.MisGastosApp
import com.sergiocv.misgastos.ui.theme.MisGastosTheme
import com.sergiocv.misgastos.ui.theme.ThemeViewModel

class MainActivity : ComponentActivity() {

    /**
     * Hay que abrir "Nuevo gasto" (atajo del icono o "+" del widget). Estado de Compose: al cambiar,
     * la pantalla se entera. La pantalla lo pone a false al atenderlo: así se atiende una sola vez.
     */
    private var addGastoPending by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleAddGastoIntent(intent, restoring = savedInstanceState != null)
        publishAddGastoShortcut(applicationContext)
        enableEdgeToEdge()
        setContent {
            val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.Factory)
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = themeMode.isDark(systemDark)

            // Iconos de la barra de estado SIEMPRE claros: en las dos pantallas (login y principal)
            // va detrás el degradado verde de la cabecera, en tema claro y en oscuro.
            // La barra de navegación sí sigue el tema de la APP, no el del móvil (si no, con ◐ en
            // oscuro y el móvil en claro, sus iconos serían negros sobre fondo negro).
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme },
                )
                onDispose {}
            }

            MisGastosTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MisGastosApp(
                        onToggleTheme = { themeViewModel.toggle(systemDark) },
                        addGastoPending = addGastoPending,
                        onAddGastoHandled = { addGastoPending = false },
                    )
                }
            }
        }
    }

    /**
     * Con la app ya abierta (launchMode singleTop en el manifest), el "+" del widget llega aquí en
     * vez de crear otra pantalla encima.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAddGastoIntent(intent, restoring = false)
    }

    /** Si [intent] pide "Nuevo gasto", lo deja pendiente para la pantalla y avisa a Android del uso. */
    private fun handleAddGastoIntent(intent: Intent, restoring: Boolean) {
        if (!isAddGastoRequest(intent.action, intent.flags, restoring)) return
        addGastoPending = true
        reportAddGastoShortcutUsed(applicationContext)
    }

    private companion object {
        // Los mismos velos de la barra de navegación que usa enableEdgeToEdge() por defecto.
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
