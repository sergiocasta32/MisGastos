package com.sergiocv.misgastos.data

import kotlinx.coroutines.flow.Flow

/**
 * Lo único que la pantalla de gastos necesita saber de la sesión: el uid del usuario.
 * La implementa [AuthRepository]; en los tests, un doble falso.
 */
interface UserSession {

    /** uid actual y cada cambio (entrar, salir); null = sin sesión. */
    val uid: Flow<String?>

    /** uid en este momento, o null si no hay sesión. */
    val currentUid: String?
}
