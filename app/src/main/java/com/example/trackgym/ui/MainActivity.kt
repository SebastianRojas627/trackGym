package com.example.trackgym.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.trackgym.ui.navigation.TrackGymNavHost
import com.example.trackgym.ui.theme.TrackGymTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrackGymTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TrackGymNavHost()
                }
            }
        }
    }
}
