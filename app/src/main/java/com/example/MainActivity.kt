package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.service.configureAppCheck
import com.example.ui.YesminApp
import com.example.ui.theme.YesminAiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge and render YESMIN AI
        enableEdgeToEdge()
        setContent {
            YesminAiTheme {
                YesminApp()
            }
        }
    }
}
