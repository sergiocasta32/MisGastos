package com.sergiocv.misgastos

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore

/**
 * Inyección de dependencias manual: el único sitio que crea los objetos "caros"
 * (Firebase, repositorios) y se los pasa a quien los necesite.
 * Cada tarea siguiente añade aquí su repositorio.
 */
class AppContainer {
    val auth: FirebaseAuth = Firebase.auth
    val firestore: FirebaseFirestore = Firebase.firestore
}
