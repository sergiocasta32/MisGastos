package com.sergiocv.misgastos

import android.app.Application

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
    }
}
