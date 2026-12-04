package com.sergiocv.misgastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.sergiocv.misgastos.ui.theme.MisGastosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MisGastosTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Pantalla provisional: la sustituyen el login y la lista en las tareas 5 y 6.
                    Box(contentAlignment = Alignment.Center) {
                        Text("Mis Gastos", style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }
}
