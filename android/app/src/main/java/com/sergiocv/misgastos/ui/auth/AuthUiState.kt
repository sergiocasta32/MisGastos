package com.sergiocv.misgastos.ui.auth

import androidx.annotation.StringRes

/** Qué pantalla toca según la sesión. */
sealed interface AuthUiState {
    /** Aún no sabemos si hay sesión (el primer instante al abrir la app). */
    data object Loading : AuthUiState

    /** Sin sesión: pantalla de login, con un mensaje de error si el último intento falló. */
    data class SignedOut(@StringRes val error: Int? = null) : AuthUiState

    data class SignedIn(val uid: String, val email: String) : AuthUiState
}
