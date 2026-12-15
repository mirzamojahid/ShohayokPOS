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
 * একক মোড: ৩ সেকেন্ড চুপ থাকলে অটো-ফ্লাশ হয়ে পাঠায়।
 * কন্টিনিউয়াস মোড: একটানা কথা জমা হয়; শুধু "বন্ধ/stop()" চাপলে একবারে পুরোটা পাঠায়।
 */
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

    fun start(cont: Boolean) {
        listenJob?.cancel()
        silenceJob?.cancel()
        accumulated = ""
        partial = ""
        heard = ""
        isListening = true
        continuous = cont
        status = if (cont) "কন্টিনিউয়াস মোড — বলতে থাকুন, শেষে বন্ধ চাপুন"
        else "শুনছি..."

        listenJob = scope.launch {
            try {
                recognizer.recognize().collect { r ->
                    when (r) {
                        is VoiceResult.Ready -> if (heard.isEmpty()) status = "শুনছি..."
                        is VoiceResult.Partial -> {
                            partial = r.text.trim()
                            heard = mergeText(accumulated, partial)
                            if (partial.isNotBlank()) armSilenceTimer()
                        }
                        is VoiceResult.Result -> {
                            if (r.text.isNotBlank()) {
                                accumulated = mergeText(accumulated, r.text.trim())
                            }
                            partial = ""
                            heard = accumulated
                            if (accumulated.isNotBlank()) armSilenceTimer()
                        }
                        is VoiceResult.Error -> {
                            status = r.message
                            if (r.isFatal) stopWithoutSend()
                        }
                    }
                }
            } catch (_: Exception) {
                // flow cancel হলে কিছু করার দরকার নেই
            }
        }
    }

    /** বন্ধ করে বলা কথা পাঠায় (কন্টিনিউয়াস মোডে এটিই একমাত্র ফ্লাশ-ট্রিগার) */
    fun stop() {
        listenJob?.cancel()
        silenceJob?.cancel()
        isListening = false
        continuous = false
        flush()
        recognizer.release()
    }

    /** পাঠানো ছাড়া বন্ধ */
    fun release() {
        stopWithoutSend()
    }

    private fun stopWithoutSend() {
        listenJob?.cancel()
        silenceJob?.cancel()
        isListening = false
        continuous = false
        accumulated = ""
        partial = ""
        heard = ""
        recognizer.release()
    }

    /**
     * শুধু single মোডে ৩ সেকেন্ড নীরবতা ট্রিগার।
     * কন্টিনিউয়াস মোডে no-op — অটো-ফ্লাশ হবে না; "বন্ধ" চাপলে flush হয়।
     */
    private fun armSilenceTimer() {
        if (continuous) return
        silenceJob?.cancel()
        silenceJob = scope.launch {
            delay(3000L)
            if (isListening) flush()
        }
    }

    private fun flush() {
        val text = mergeText(accumulated, partial).trim()
        accumulated = ""
        partial = ""
        heard = ""
        if (text.isNotBlank()) onFinal(text)
    }

    /**
     * সেগমেন্ট জোড়া লাগায়।
     * - ওভারল্যাপ থাকলে ডুপ্লিকেট এড়ায়
     * - না থাকলে ", " (কমা-স্পেস) দিয়ে জুড়ে দেয় — যাতে পার্সার আলাদা ক্লজ ধরে
     */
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