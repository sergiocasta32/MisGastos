package com.sergiocv.misgastos.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Sesión de Firebase Auth con la cuenta de Google del móvil (Credential Manager). */
class AuthRepository(
    private val auth: FirebaseAuth,
    private val webClientId: String,
) : UserSession {

    /**
     * Usuario actual, y cada cambio de sesión (entrar, salir, sesión caducada).
     * Firebase llama al listener nada más registrarlo, así que el primer valor llega enseguida.
     */
    val currentUser: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override val uid: Flow<String?> = currentUser.map { it?.uid }

    /** uid del usuario con sesión en este momento, o null si no hay sesión. */
    override val currentUid: String?
        get() = auth.currentUser?.uid

    /**
     * Muestra la ventana de Google para elegir cuenta y entra en Firebase con ella.
     * Necesita el Context de una Activity (la ventana se dibuja encima).
     * Lanza las excepciones de Credential Manager; quien llama decide qué mensaje mostrar.
     */
    suspend fun signIn(activityContext: Context) {
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        val credential = CredentialManager.create(activityContext)
            .getCredential(activityContext, request)
            .credential

        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL,
        ) { "Unexpected credential type: ${credential.type}" }

        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    /** Cierra la sesión de Firebase y olvida la cuenta elegida, para poder elegir otra. */
    suspend fun signOut(context: Context) {
        auth.signOut()
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    }
}
