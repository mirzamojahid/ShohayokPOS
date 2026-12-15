package com.shohayok.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.cactus.CactusContextInitializer
import com.shohayok.pos.ui.screen.AppRoot
import com.shohayok.pos.ui.theme.ShohayokPOSTheme
import com.shohayok.pos.voice.ShrutiCactusEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            ShohayokPOSTheme {
                AppRoot()
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                CactusContextInitializer.initialize(applicationContext)
                // Optional: warm up or copy shruti-bengali.cact off the main thread
                ShrutiCactusEngine(applicationContext).prepareModelFile()
            } catch (_: Exception) {
            }
        }
    }
}