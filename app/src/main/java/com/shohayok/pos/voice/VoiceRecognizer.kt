package com.shohayok.pos.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class VoiceRecognizer(private val context: Context) {

    fun recognize(): Flow<VoiceResult> = callbackFlow {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            trySend(VoiceResult.Error("গুগল ভয়েস সার্ভিস পাওয়া যায়নি। ফোনের সেটিংসে Google অ্যাপ চালু করুন।"))
            close()
            return@callbackFlow
        }

        val mainHandler = Handler(Looper.getMainLooper())
        var speechRecognizer: SpeechRecognizer? = null

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 5000L)
        }

        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { trySend(VoiceResult.Ready) }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                // কোনো এরর আসলেও যদি মাইক বন্ধ না করা হয়, তবে আবার শুনতে থাকবে
                mainHandler.postDelayed({ speechRecognizer?.startListening(intent) }, 500L)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    trySend(VoiceResult.Result(matches[0]))
                }
                // কথা বলা শেষ হলেও আবার চালু হবে (Mina Sesh na bola porjonto)
                mainHandler.postDelayed({ speechRecognizer?.startListening(intent) }, 500L)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    trySend(VoiceResult.Partial(matches[0]))
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        mainHandler.post {
            try {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer?.setRecognitionListener(listener)
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                trySend(VoiceResult.Error("সার্ভিস চালু করা যায়নি: ${e.message}"))
                close()
            }
        }

        awaitClose {
            mainHandler.post {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
        }
    }
}

sealed class VoiceResult {
    object Ready : VoiceResult()
    data class Partial(val text: String) : VoiceResult()
    data class Result(val text: String) : VoiceResult()
    data class Error(val message: String) : VoiceResult()
}