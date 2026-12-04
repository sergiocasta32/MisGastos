package com.sergiocv.misgastos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.sergiocv.misgastos.ui.MisGastosApp
import com.sergiocv.misgastos.ui.theme.MisGastosTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MisGastosTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MisGastosApp()
                }
            }
        }
    }
}
