package com.amtel.autorecharge.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.amtel.autorecharge.presentation.navigation.AppNavHost
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CasriDataAmtelTheme {
                AppNavHost()
            }
        }
    }
}
