package com.shohayok.pos.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * বাংলা TTS স্পিকার। speechRecognizer যেন TTS-এর নিজের কথা না ধরে,
 * সেজন্য companion.globalSpeaking ফ্ল্যাগ ব্যবহার করা হয়।
 */
class TtsSpeaker(context: Context) {

    companion object {
        @Volatile
        var globalSpeaking: Boolean = false
    }

    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private var pending: String? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val res = engine.setLanguage(Locale("bn", "BD"))
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val res2 = engine.setLanguage(Locale("bn", "IN"))
                        if (res2 == TextToSpeech.LANG_MISSING_DATA || res2 == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale.getDefault())
                        }
                    }
                    engine.setSpeechRate(1.0f)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) { globalSpeaking = true }
                        override fun onDone(utteranceId: String?) { globalSpeaking = false }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { globalSpeaking = false }
                        override fun onError(utteranceId: String?, errorCode: Int) { globalSpeaking = false }
                        override fun onStop(utteranceId: String?, interrupted: Boolean) { globalSpeaking = false }
                    })
                    ready = true
                    pending?.let { p -> pending = null; speak(p) }
                } else {
                    Log.w("TtsSpeaker", "TTS init failed: $status")
                }
            }
        } catch (e: Exception) {
            Log.e("TtsSpeaker", "TTS creation failed", e)
        }
    }

    fun speak(text: String) {
        val msg = text.trim()
        if (msg.isEmpty()) return
        if (!ready) { pending = msg; return }
        try {
            tts?.stop()
            tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "pos-tts-${System.currentTimeMillis()}")
        } catch (e: Exception) {
            Log.w("TtsSpeaker", "speak failed", e)
            globalSpeaking = false
        }
    }

    fun shutdown() {
        globalSpeaking = false
        try { tts?.stop() } catch (_: Exception) {}
        try { tts?.shutdown() } catch (_: Exception) {}
        tts = null
        ready = false
    }
}