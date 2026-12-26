package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.configureAppCheck
import com.example.ui.KabeeshApp
import com.example.ui.theme.KabeeshTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Install verification before an AI request can start.
        configureAppCheck(this)

        enableEdgeToEdge()

        setContent {
            KabeeshTheme {
                KabeeshApp()
            }
        }
    }
}
