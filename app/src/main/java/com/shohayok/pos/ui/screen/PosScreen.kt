package com.shohayok.pos.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shohayok.pos.viewmodel.PosViewModel
import com.shohayok.pos.voice.VoiceRecognizer
import com.shohayok.pos.voice.VoiceResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(viewModel: PosViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var liveText by remember { mutableStateOf("") }
    var accumulatedText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isContinuousMode by remember { mutableStateOf(false) }

    var listenJob by remember { mutableStateOf<Job?>(null) }
    var silenceJob by remember { mutableStateOf<Job?>(null) }

    val voiceRecognizer = remember { VoiceRecognizer(context) }

    lateinit var processFinalText: () -> Unit
    lateinit var stopListening: () -> Unit
    lateinit var startListening: (Boolean) -> Unit
    lateinit var resetSilenceTimer: () -> Unit
    lateinit var keepSingleMicAlive: () -> Unit

    processFinalText = {
        val textToProcess = if (liveText.isNotEmpty() && !accumulatedText.contains(liveText)) {
            "$accumulatedText $liveText".trim()
        } else {
            accumulatedText.trim()
        }
        if (textToProcess.isNotBlank()) {
            viewModel.processVoiceCommand(textToProcess)
            accumulatedText = ""
            liveText = ""
        }
    }

    stopListening = {
        listenJob?.cancel()
        silenceJob?.cancel()
        isListening = false
        isContinuousMode = false
        processFinalText()
    }

    resetSilenceTimer = {
        if (isContinuousMode) {
            silenceJob?.cancel()
            silenceJob = scope.launch {
                delay(3000L) // ৩ সেকেন্ড চুপ থাকলে কথা শেষ ধরে নিবে
                if (accumulatedText.isNotEmpty() || liveText.isNotEmpty()) {
                    processFinalText()
                    startListening(true)
                }
            }
        }
    }

    keepSingleMicAlive = {
        if (isListening && !isContinuousMode) {
            scope.launch {
                delay(1000L) // সিঙ্গেল মোডে মাইক নিজে থেকে বন্ধ হলে আবার চালু করবে
                if (isListening && !isContinuousMode) {
                    startListening(false)
                }
            }
        }
    }

    startListening = { continuous ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            isListening = true
            isContinuousMode = continuous
            if (accumulatedText.isEmpty() && liveText.isEmpty()) liveText = "শুনছি..."

            listenJob?.cancel()
            silenceJob?.cancel()

            listenJob = scope.launch {
                voiceRecognizer.recognize().collect { result ->
                    when (result) {
                        is VoiceResult.Ready -> {
                            if (accumulatedText.isEmpty() && liveText.isEmpty()) liveText = "শুনছি..."
                        }
                        is VoiceResult.Partial -> {
                            liveText = result.text
                            resetSilenceTimer()
                        }
                        is VoiceResult.Result -> {
                            if (result.text.isNotBlank()) {
                                accumulatedText = if (accumulatedText.isEmpty()) result.text else "$accumulatedText ${result.text}"
                                liveText = accumulatedText
                            }
                            resetSilenceTimer()
                            keepSingleMicAlive()
                        }
                        is VoiceResult.Error -> {
                            if (result.message.contains("বোঝা যায়নি") || result.message.contains("ব্যস্ত")) {
                                keepSingleMicAlive()
                            } else {
                                processFinalText()
                                liveText = result.message
                                stopListening()
                            }
                        }
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening(false)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("শহায়ক POS") }) }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            if (isListening && !isContinuousMode) stopListening() else startListening(false)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening && !isContinuousMode) Color.Red else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(if (isListening && !isContinuousMode) "⏹️ বাতিল" else "🎤 একক ভয়েস")
                }

                Button(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            if (isListening && isContinuousMode) stopListening() else startListening(true)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening && isContinuousMode) Color.Red else MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text(if (isListening && isContinuousMode) "⏹️ বন্ধ" else "🔄 কন্টিনিউয়াস")
                }
            }

            if (isListening && !isContinuousMode) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        processFinalText()
                        stopListening()
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Text("✅ কথা শেষ, কার্টে যোগ করুন", style = MaterialTheme.typography.titleMedium)
                }
            }

            if (liveText.isNotEmpty() || accumulatedText.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "শুনছি: ${if(accumulatedText.isNotEmpty()) accumulatedText else liveText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (uiState.lastMessage.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    uiState.lastMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Text("কার্ট", style = MaterialTheme.typography.titleMedium)

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(uiState.cartItems, key = { it.product.id }) { line ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${line.product.name} x${line.quantity}")
                        Text("৳${line.lineTotal}")
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("মোট:", style = MaterialTheme.typography.titleLarge)
                Text("৳${uiState.totalAmount}", style = MaterialTheme.typography.titleLarge)
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    viewModel.clearCart()
                    stopListening()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("✅ কুইক সেল সম্পন্ন করুন")
            }
        }
    }
}