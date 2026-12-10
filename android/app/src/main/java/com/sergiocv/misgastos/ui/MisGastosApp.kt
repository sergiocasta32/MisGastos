package com.sergiocv.misgastos.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sergiocv.misgastos.ui.auth.AuthUiState
import com.sergiocv.misgastos.ui.auth.AuthViewModel
import com.sergiocv.misgastos.ui.auth.LoginScreen
import com.sergiocv.misgastos.ui.gastos.GastosRoute

/**
 * Raíz de la app: decide qué pantalla se ve según la sesión.
 * [addGastoPending]: hay que abrir "Nuevo gasto" (atajo o widget); quien lo atiende llama a
 * [onAddGastoHandled]. Sin sesión se descarta: no se recuerda para después del login.
 */
@Composable
fun MisGastosApp(
    onToggleTheme: () -> Unit,
    addGastoPending: Boolean,
    onAddGastoHandled: () -> Unit,
    authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory),
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    // Dentro de setContent, LocalContext es la Activity: la ventana de Google la necesita.
    val context = LocalContext.current

    when (val state = authState) {
        AuthUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is AuthUiState.SignedOut -> {
            LaunchedEffect(addGastoPending) {
                if (addGastoPending) onAddGastoHandled()
            }
            LoginScreen(
                error = state.error,
                onSignIn = { authViewModel.signIn(context) },
            )
        }
        is AuthUiState.SignedIn -> GastosRoute(
            email = state.email,
            onToggleTheme = onToggleTheme,
            onSignOut = { authViewModel.signOut(context) },
            addGastoPending = addGastoPending,
            onAddGastoHandled = onAddGastoHandled,
        )
    }
}
