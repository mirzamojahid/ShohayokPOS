package com.shohayok.pos.voice

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 100% Offline VoiceRecognizer — shruti-bengali.cact বা কাস্টম OfflineSttEngine চালায়।
 */
class VoiceRecognizer(
    private val context: Context,
    private val engineFactory: (Context) -> OfflineSttEngine = { ShrutiCactusEngine(it) }
) {
    private var activeEngine: OfflineSttEngine? = null

    fun recognize(): Flow<VoiceResult> {
        activeEngine?.release()
        val engine = engineFactory(context)
        activeEngine = engine

        return engine.streamRecognize().map { event ->
            when (event) {
                is OfflineSttEvent.Ready -> VoiceResult.Ready
                is OfflineSttEvent.Partial -> VoiceResult.Partial(event.text)
                is OfflineSttEvent.FinalSegment -> VoiceResult.Result(event.text)
                is OfflineSttEvent.Error -> VoiceResult.Error(event.message, event.isFatal)
            }
        }
    }

    fun release() {
        activeEngine?.release()
        activeEngine = null
    }
}

sealed class VoiceResult {
    data object Ready : VoiceResult()
    data class Partial(val text: String) : VoiceResult()
    data class Result(val text: String) : VoiceResult()
    data class Error(val message: String, val isFatal: Boolean = true) : VoiceResult()
}