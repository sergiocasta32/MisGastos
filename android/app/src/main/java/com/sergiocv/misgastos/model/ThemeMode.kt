package com.sergiocv.misgastos.model

/** Tema elegido con el botón ◐. SYSTEM = seguir al móvil (hasta que se pulse el botón). */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** ¿Se ve en oscuro? [systemDark] es si el móvil está en modo oscuro. */
fun ThemeMode.isDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Tema tras pulsar ◐: lo contrario de lo que se ve ahora (como themeBtn en la web). */
fun ThemeMode.toggled(systemDark: Boolean): ThemeMode =
    if (isDark(systemDark)) ThemeMode.LIGHT else ThemeMode.DARK
