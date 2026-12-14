package com.campayo.infiltrado

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.campayo.infiltrado.ui.GameRoute
import com.campayo.infiltrado.ui.theme.InfiltradoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InfiltradoTheme {
                GameRoute()
            }
        }
    }
}
