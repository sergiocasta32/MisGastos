package com.sergiocv.misgastos.widget

/**
 * Pide al widget de la pantalla de inicio que vuelva a leer el total. El ViewModel depende de esta
 * interfaz y no de Glance ni de Context: en la app la implementa la versión con Glance; en los
 * tests, un doble falso que cuenta las peticiones.
 *
 * `fun interface`: una interfaz con un solo método, que se puede crear con una lambda
 * (`WidgetUpdater { }`).
 */
fun interface WidgetUpdater {
    fun requestUpdate()
}
