package com.shohayok.pos.voice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * একক মোড: "কথা শেষ" চাপলে বলা কথা পাঠায়।
 * কন্টিনিউয়াস মোড: ৩ সেকেন্ড চুপ থাকলে নিজে থেকে পাঠিয়ে আবার শুনতে থাকে।
 */
class VoiceController(context: Context, private val scope: CoroutineScope) {
    private val recognizer = VoiceRecognizer(context)

    var onFinal: (String) -> Unit = {}

    var isListening by mutableStateOf(false); private set
    var continuous by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    var heard by mutableStateOf(""); private set   // এ পর্যন্ত শোনা কথা

    private var accumulated = ""
    private var partial = ""
    private var listenJob: Job? = null
    private var silenceJob: Job? = null

    fun start(cont: Boolean) {
        listenJob?.cancel()
        silenceJob?.cancel()
        accumulated = ""
        partial = ""
        heard = ""
        isListening = true
        continuous = cont
        status = "শুনছি..."
        listenJob = scope.launch {
            recognizer.recognize().collect { r ->
                when (r) {
                    is VoiceResult.Ready -> if (heard.isEmpty()) status = "শুনছি..."
                    is VoiceResult.Partial -> {
                        partial = r.text
                        heard = join(accumulated, partial)
                        armSilenceTimer()
                    }
                    is VoiceResult.Result -> {
                        if (r.text.isNotBlank()) accumulated = join(accumulated, r.text)
                        partial = ""
                        heard = accumulated
                        armSilenceTimer()
                    }
                    is VoiceResult.Error -> {
                        status = r.message
                        stop()
                    }
                }
            }
        }
    }

    /** বন্ধ করে বলা কথা পাঠায় */
    fun stop() {
        listenJob?.cancel()
        silenceJob?.cancel()
        isListening = false
        continuous = false
        flush()
    }

    /** পাঠানো ছাড়া বন্ধ (স্ক্রিন ছাড়ার সময়) */
    fun release() {
        listenJob?.cancel()
        silenceJob?.cancel()
        isListening = false
        continuous = false
    }

    private fun armSilenceTimer() {
        if (!continuous) return
        silenceJob?.cancel()
        silenceJob = scope.launch {
            delay(3000L)
            flush()
        }
    }

    private fun flush() {
        val text = join(accumulated, partial).trim()
        accumulated = ""
        partial = ""
        heard = ""
        if (text.isNotBlank()) onFinal(text)
    }

    private fun join(a: String, b: String): String = when {
        a.isBlank() -> b
        b.isBlank() -> a
        a.contains(b) -> a
        else -> "$a $b"
    }
}
