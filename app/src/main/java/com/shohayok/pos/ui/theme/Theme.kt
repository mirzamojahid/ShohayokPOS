package com.shohayok.pos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** সহজ খাতার রঙ */
object Sk {
    val brand50 = Color(0xFFECFDF3)
    val brand100 = Color(0xFFD1FADF)
    val brand300 = Color(0xFF6CE9A6)
    val brand500 = Color(0xFF12B76A)
    val brand600 = Color(0xFF039855)
    val brand700 = Color(0xFF027A48)
    val brand900 = Color(0xFF054F31)
    val due50 = Color(0xFFFFF4ED)
    val due500 = Color(0xFFFB6514)
    val due600 = Color(0xFFEC4A0A)
    val ink50 = Color(0xFFF6F8F7)
    val ink100 = Color(0xFFEDF1EF)
    val ink200 = Color(0xFFDDE4E1)
    val ink300 = Color(0xFFC2CCC8)
    val ink400 = Color(0xFF8D9A95)
    val ink500 = Color(0xFF64706B)
    val ink600 = Color(0xFF4A5551)
    val ink700 = Color(0xFF38413E)
    val ink800 = Color(0xFF232A28)
    val ink900 = Color(0xFF131817)
    val whatsapp = Color(0xFF25D366)
    val imo = Color(0xFF0096FF)
    val messenger = Color(0xFF0084FF)
    val red = Color(0xFFD92D20)
}

private val LightColors = lightColorScheme(
    primary = Sk.brand600,
    onPrimary = Color.White,
    primaryContainer = Sk.brand100,
    onPrimaryContainer = Sk.brand900,
    secondary = Sk.ink600,
    background = Sk.ink50,
    surface = Color.White,
    onSurface = Sk.ink900,
    surfaceVariant = Sk.ink100,
    outline = Sk.ink200,
    error = Sk.red
)

@Composable
fun ShohayokPOSTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = LightColors, content = content)
}
