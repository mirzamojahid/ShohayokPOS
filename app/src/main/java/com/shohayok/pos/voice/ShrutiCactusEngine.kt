package com.shohayok.pos.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class ShrutiCactusEngine(
    private val context: Context,
    @Suppress("unused") private val assetName: String = "shruti-bengali.cact",
    @Suppress("unused") private val speechThreshold: Int = 650,
    @Suppress("unused") private val silenceMs: Long = 500L,
    @Suppress("unused") private val maxChunkSeconds: Int = 5
) : OfflineSttEngine {

    companion object {
        private const val TAG = "ShrutiCactusEngine"
        private const val RESTART_DELAY_MS = 450L
        // ৫ → ৮ সেকেন্ড: কন্টিনিউয়াসে কম সেগমেন্ট-স্প্লিট
        private const val SILENCE_LENGTH_MS = 8000L
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val closed = AtomicBoolean(false)

    @Suppress("unused")
    suspend fun prepareModelFile(): File? = null

    override fun streamRecognize(): Flow<OfflineSttEvent> = callbackFlow {
        closed.set(false)

        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            trySend(OfflineSttEvent.Error("মাইক্রোফোন অনুমতি দেওয়া হয়নি।"))
            close()
            return@callbackFlow
        }

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            trySend(OfflineSttEvent.Error("ভয়েস সার্ভিস পাওয়া যায়নি। ফোনের সেটিংসে Google অ্যাপ চালু করুন।"))
            close()
            return@callbackFlow
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_LENGTH_MS)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_LENGTH_MS)
        }

        fun scheduleRestart() {
            if (closed.get()) return
            mainHandler.postDelayed({
                if (closed.get()) return@postDelayed
                if (TtsSpeaker.globalSpeaking) {
                    scheduleRestart()
                    return@postDelayed
                }
                try {
                    speechRecognizer?.startListening(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "restartListening failed", e)
                }
            }, RESTART_DELAY_MS)
        }

        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!closed.get()) trySend(OfflineSttEvent.Ready)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                if (closed.get()) return
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    trySend(OfflineSttEvent.Error("মাইক্রোফোন অনুমতি দেওয়া হয়নি।"))
                    close()
                } else {
                    scheduleRestart()
                }
            }

            override fun onResults(results: Bundle?) {
                if (closed.get()) return
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty() && matches[0].isNotBlank()) {
                    trySend(OfflineSttEvent.FinalSegment(matches[0]))
                }
                scheduleRestart()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (closed.get()) return
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty() && matches[0].isNotBlank()) {
                    trySend(OfflineSttEvent.Partial(matches[0]))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        mainHandler.post {
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
                speechRecognizer?.setRecognitionListener(listener)
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                if (!closed.get()) {
                    trySend(OfflineSttEvent.Error("ভয়েস সার্ভিস চালু করা যায়নি: ${e.message}"))
                }
                close()
            }
        }

        awaitClose {
            closed.set(true)
            mainHandler.post {
                try {
                    speechRecognizer?.stopListening()
                    speechRecognizer?.destroy()
                } catch (_: Exception) {}
                speechRecognizer = null
            }
        }
    }

    override fun release() {
        closed.set(true)
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            } catch (_: Exception) {}
            speechRecognizer = null
        }
    }
}