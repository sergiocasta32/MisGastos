package com.sergiocv.misgastos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sergiocv.misgastos.ui.auth.AuthUiState
import com.sergiocv.misgastos.ui.auth.AuthViewModel
import com.sergiocv.misgastos.ui.auth.LoginScreen

/** Raíz de la app: decide qué pantalla se ve según la sesión. */
@Composable
fun MisGastosApp(authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory)) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    // Dentro de setContent, LocalContext es la Activity: la ventana de Google la necesita.
    val context = LocalContext.current

    when (val state = authState) {
        AuthUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is AuthUiState.SignedOut -> LoginScreen(
            error = state.error,
            onSignIn = { authViewModel.signIn(context) },
        )
        is AuthUiState.SignedIn -> SignedInPlaceholder(
            email = state.email,
            onSignOut = { authViewModel.signOut(context) },
        )
    }
}

/** Provisional: la sustituye la pantalla principal en la Tarea 6. */
@Composable
private fun SignedInPlaceholder(email: String, onSignOut: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Sesión iniciada como", style = MaterialTheme.typography.bodyMedium)
        Text(email, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = onSignOut) { Text("Cerrar sesión") }
    }
}
