package com.sergiocv.misgastos.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sergiocv.misgastos.MisGastosApplication
import com.sergiocv.misgastos.R
import com.sergiocv.misgastos.data.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estado de la sesión para la UI. Nunca guarda un Context: solo lo recibe
 * en cada llamada y se lo pasa al repositorio.
 */
class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    /** Error del último intento de login, como id de texto de strings.xml (null = ninguno). */
    private val signInError = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<AuthUiState> =
        combine(repository.currentUser, signInError) { user, error ->
            if (user == null) {
                AuthUiState.SignedOut(error)
            } else {
                AuthUiState.SignedIn(uid = user.uid, email = user.email.orEmpty())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AuthUiState.Loading,
        )

    fun signIn(activityContext: Context) {
        signInError.value = null
        viewModelScope.launch {
            try {
                repository.signIn(activityContext)
            } catch (e: GetCredentialCancellationException) {
                // El usuario cerró la ventana de Google: no es un error.
            } catch (e: NoCredentialException) {
                signInError.value = R.string.error_no_google_account
            } catch (e: CancellationException) {
                throw e // La corrutina se canceló (p. ej. se cerró la pantalla): no tragárselo.
            } catch (e: Exception) {
                Log.w(TAG, "Sign-in failed", e)
                signInError.value = R.string.error_sign_in
            }
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            try {
                repository.signOut(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // La sesión de Firebase ya está cerrada; solo falló olvidar la cuenta elegida.
                Log.w(TAG, "Clearing credential state failed", e)
            }
        }
    }

    companion object {
        private const val TAG = "AuthViewModel"

        /** Cómo crear este ViewModel: saca el repositorio del AppContainer. */
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MisGastosApplication
                AuthViewModel(app.container.authRepository)
            }
        }
    }
}
