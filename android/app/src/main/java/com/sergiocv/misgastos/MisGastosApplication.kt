package com.sergiocv.misgastos

import android.app.Application
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Se crea antes que cualquier pantalla y vive mientras viva el proceso de la app.
 * Guarda el [AppContainer] para que todas las pantallas compartan las mismas dependencias.
 */
class MisGastosApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Al entrar o salir de sesión (y una vez al arrancar), el widget se repinta: nunca enseña
        // el total de la cuenta anterior.
        container.appScope.launch {
            container.authRepository.uid.distinctUntilChanged().collect {
                container.widgetUpdater.requestUpdate()
            }
        }
    }
}
