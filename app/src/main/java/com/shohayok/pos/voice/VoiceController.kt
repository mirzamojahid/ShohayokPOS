package com.shohayok.pos.voice

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class VoiceController(
    context: Context,
    private val scope: CoroutineScope,
    engineFactory: (Context) -> OfflineSttEngine = { ShrutiCactusEngine(it) }
) {
    private val recognizer = VoiceRecognizer(context, engineFactory)

    var onFinal: (String) -> Unit = {}

    var isListening by mutableStateOf(false); private set
    var continuous by mutableStateOf(false); private set
    var status by mutableStateOf(""); private set
    var heard by mutableStateOf(""); private set

    private var accumulated = ""
    private var partial = ""
    private var listenJob: Job? = null
    private var silenceJob: Job? = null
    private var stabilityJob: Job? = null

    private var lastPartialText = ""
    private var lastFinalizedText = ""
    private var lastFinalizedTime = 0L

    fun start(cont: Boolean) {
        listenJob?.cancel()
        silenceJob?.cancel()
        stabilityJob?.cancel()
        accumulated = ""
        partial = ""
        heard = ""
        lastPartialText = ""
        lastFinalizedText = ""
        lastFinalizedTime = 0L
        isListening = true
        continuous = cont
        status = if (cont) "শুনছি… थামলেই কার্টে যাবে" else "শুনছি…"

        listenJob = scope.launch {
            try {
                recognizer.recognize().collect { r ->
                    when (r) {
                        is VoiceResult.Ready -> if (heard.isEmpty()) status = "শুনছি…"

                        is VoiceResult.Partial -> {
                            val p = r.text.trim()
                            partial = p
                            heard = mergeText(accumulated, p)
                            if (p.isNotBlank()) {
                                if (continuous) {
                                    if (p != lastPartialText) {
                                        lastPartialText = p
                                        armStability(p)
                                    }
                                } else {
                                    armSilenceTimer()
                                }
                            }
                        }

                        is VoiceResult.Result -> {
                            stabilityJob?.cancel()
                            val seg = r.text.trim()
                            if (seg.isNotBlank()) {
                                if (continuous) {
                                    finalizeText(seg)
                                } else {
                                    accumulated = mergeText(accumulated, seg)
                                }
                            }
                            partial = ""
                            lastPartialText = ""
                            heard = accumulated
                            if (!continuous && accumulated.isNotBlank()) armSilenceTimer()
                        }

                        is VoiceResult.Error -> {
                            status = r.message
                            if (r.isFatal) stopWithoutSend()
                        }
                    }
                }
            } catch (_: Exception) {}
        }
    }

    /** Continuous-এ Partial ১.৫ সেকেন্ড অপরিবর্তিত থাকলে একে final ধরে পাঠিয়ে দিই */
    private fun armStability(text: String) {
        stabilityJob?.cancel()
        stabilityJob = scope.launch {
            delay(1500L)
            if (isListening && continuous && partial == text) {
                finalizeText(text)
                partial = ""
                lastPartialText = ""
                heard = accumulated
            }
        }
    }

    /** একই সেগমেন্ট ৩ সেকেন্ডের ভেতরে আবার এলে ignore (dedupe) */
    private fun finalizeText(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val now = System.currentTimeMillis()
        if (t == lastFinalizedText && now - lastFinalizedTime < 3000L) return
        lastFinalizedText = t
        lastFinalizedTime = now
        onFinal(t)
        accumulated = mergeText(accumulated, t)
    }

    fun stop() {
        val wasContinuous = continuous
        listenJob?.cancel()
        silenceJob?.cancel()
        stabilityJob?.cancel()
        isListening = false
        continuous = false

        if (wasContinuous) {
            // Continuous: Result-গুলো আগেই পাঠানো হয়েছে; শুধু অবশিষ্ট partial পাঠাই
            val remaining = partial.trim()
            partial = ""
            accumulated = ""
            heard = ""
            if (remaining.isNotBlank()) finalizeText(remaining)
        } else {
            // Single: একবারে সব পাঠাই
            val remaining = partial.trim()
            partial = ""
            val text = mergeText(accumulated, remaining)
            accumulated = ""
            heard = ""
            if (text.isNotBlank()) onFinal(text)
        }
        recognizer.release()
    }

    fun release() {
        stopWithoutSend()
    }

    private fun stopWithoutSend() {
        listenJob?.cancel()
        silenceJob?.cancel()
        stabilityJob?.cancel()
        isListening = false
        continuous = false
        accumulated = ""
        partial = ""
        heard = ""
        lastPartialText = ""
        recognizer.release()
    }

    private fun armSilenceTimer() {
        if (continuous) return
        silenceJob?.cancel()
        silenceJob = scope.launch {
            delay(2500L)
            if (isListening && !continuous) {
                val text = mergeText(accumulated, partial).trim()
                accumulated = ""
                partial = ""
                heard = ""
                if (text.isNotBlank()) onFinal(text)
            }
        }
    }

    private fun mergeText(a: String, b: String): String {
        val left = a.trim()
        val right = b.trim()
        if (left.isEmpty()) return right
        if (right.isEmpty()) return left
        if (left.endsWith(right)) return left
        if (right.startsWith(left)) return right

        val leftWords = left.split(Regex("\\s+"))
        val rightWords = right.split(Regex("\\s+"))
        val maxOverlap = minOf(leftWords.size, rightWords.size, 4)
        for (k in maxOverlap downTo 1) {
            if (leftWords.takeLast(k) == rightWords.take(k)) {
                return (leftWords + rightWords.drop(k)).joinToString(" ")
            }
        }
        return "$left, $right"
    }
}