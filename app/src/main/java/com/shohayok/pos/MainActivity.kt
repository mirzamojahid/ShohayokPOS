package com.shohayok.pos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cactus.CactusContextInitializer // 👈 ১. ইমপোর্ট যোগ করুন
import com.shohayok.pos.ui.screen.PosScreen
import com.shohayok.pos.ui.theme.ShohayokPOSTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 👇 ২. Cactus কনটেক্সট ইনিশিয়ালাইজ করুন (অবশ্যই `setContent` এর আগে)
        CactusContextInitializer.initialize(this)

        enableEdgeToEdge()
        setContent {
            ShohayokPOSTheme {
                PosScreen()
            }
        }
    }
}