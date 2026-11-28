package com.hrrytest.hrry

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

class VoiceAndSoundManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking

    private val toneGen: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (_: Exception) {
        null
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
            if (isReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun speakQuestion(rawText: String) {
        if (!isReady) return
        val clean = rawText.replace(Regex("_+"), " dash ").trim()
        if (clean.isEmpty()) return

        val devanagariCount = clean.count { it in '\u0900'..'\u097F' }
        val latinCount = clean.count { it in 'A'..'Z' || it in 'a'..'z' }
        val targetLocale = if (devanagariCount > latinCount * 0.2) Locale("hi", "IN") else Locale("en", "IN")

        tts?.let { engine ->
            engine.language = targetLocale
            engine.setSpeechRate(0.95f)
            engine.setPitch(1.02f)

            val bestVoice = engine.voices
                ?.filter { it.locale.language == targetLocale.language }
                ?.sortedByDescending { v ->
                    (if (v.isNetworkConnectionRequired) 2 else 0) +
                        (if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) 2 else 0)
                }
                ?.firstOrNull()
            if (bestVoice != null) {
                engine.voice = bestVoice
            }

            engine.stop()
            val params = Bundle()
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "hrry_q_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun playCorrectSound() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 160)
        } catch (_: Exception) {
        }
    }

    fun playWrongSound() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_NACK, 220)
        } catch (_: Exception) {
        }
    }

    fun playCoinSound() {
        try {
            toneGen?.startTone(ToneGenerator.TONE_PROP_BEEP2, 240)
        } catch (_: Exception) {
        }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        toneGen?.release()
    }
}
