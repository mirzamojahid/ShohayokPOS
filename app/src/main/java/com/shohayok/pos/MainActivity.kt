package com.shohayok.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cactus.CactusContextInitializer
import com.shohayok.pos.ui.screen.AppRoot
import com.shohayok.pos.ui.theme.ShohayokPOSTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Cactus কনটেক্সট ইনিশিয়ালাইজ (setContent এর আগে)
        CactusContextInitializer.initialize(this)

        enableEdgeToEdge()
        setContent {
            ShohayokPOSTheme {
                AppRoot()
            }
        }
    }
}
