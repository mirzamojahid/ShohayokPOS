package com.shohayok.pos.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.shohayok.pos.ui.theme.Sk
import com.shohayok.pos.viewmodel.AppViewModel
import com.shohayok.pos.voice.VoiceController
import kotlin.math.roundToInt

/**
 * সব স্ক্রিনের ওপর ভাসমান quick action bar।
 * - Vertical: 🎤 ভয়েস (উপরে) + 📷 স্ক্যান (নিচে)
 * - Drag করে ওপর-নিচ সরানো যায়; অবস্থান SharedPreferences-এ সেভ থাকে
 * - ভয়েস চাপলে continuous mode শুরু; আবার চাপলে বন্ধ
 * - VoiceResult → vm.handleVoiceText(text) → TTS সহ সব অ্যাকশন
 */
@Composable
fun FloatingQuickActions(
    vm: AppViewModel,
    onOpenScan: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = remember { VoiceController(context, scope) }
    val density = LocalDensity.current
    val config = LocalConfiguration.current

    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val buttonSizePx = with(density) { 56.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val marginPx = with(density) { 12.dp.toPx() }
    val totalHeightPx = buttonSizePx * 2 + gapPx

    val defaultY = (screenHeightPx - totalHeightPx - marginPx - with(density) { 80.dp.toPx() })
        .coerceAtLeast(marginPx)
    val minY = marginPx
    val maxY = (screenHeightPx - totalHeightPx - marginPx).coerceAtLeast(minY)
    val xPx = screenWidthPx - marginPx - buttonSizePx

    var yPx by remember {
        val saved = vm.floatingBarY
        val raw = if (saved > 0f) saved else defaultY
        mutableStateOf(raw.coerceIn(minY, maxY))
    }

    // Voice → VM
    LaunchedEffect(vm, voice) {
        voice.onFinal = { text -> vm.handleVoiceText(text) }
    }

    DisposableEffect(Unit) {
        onDispose { voice.release() }
    }

    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voice.start(true)
        else vm.toast("মাইক্রোফোনের অনুমতি দিন")
    }

    fun toggleVoice() {
        if (voice.isListening) {
            voice.stop()
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
                permission.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                voice.start(true)   // continuous mode
            }
        }
    }

    // Pulse animation while listening
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { vm.saveFloatingBarY(yPx) },
                    onDragCancel = { vm.saveFloatingBarY(yPx) }
                ) { change, drag ->
                    change.consume()
                    yPx = (yPx + drag.y).coerceIn(minY, maxY)
                }
            }
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 🎤 ভয়েস বাটন (উপরে)
            Box(
                Modifier
                    .size(56.dp)
                    .scale(if (voice.isListening) pulseScale else 1f)
                    .clip(CircleShape)
                    .background(if (voice.isListening) Sk.red else Sk.brand600)
                    .then(
                        if (voice.isListening)
                            Modifier.border(3.dp, Color.White, CircleShape)
                        else Modifier
                    )
                    .clickable { toggleVoice() },
                contentAlignment = Alignment.Center
            ) {
                Text(if (voice.isListening) "⏹" else "🎤", fontSize = 24.sp)
            }

            // 📷 স্ক্যান বাটন (নিচে)
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF3B82F6))
                    .clickable { onOpenScan() },
                contentAlignment = Alignment.Center
            ) {
                Text("📷", fontSize = 24.sp)
            }
        }
    }
}