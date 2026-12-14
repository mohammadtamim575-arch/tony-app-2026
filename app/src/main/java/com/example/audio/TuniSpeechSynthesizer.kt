package com.example.audio

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.UUID

class TuniSpeechSynthesizer(context: Context) {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeSpeechId: String? = null
    private var currentCallbacks: Callbacks? = null

    interface Callbacks {
        fun onStart()
        fun onEnd()
        fun onError()
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                configureFemaleBengaliVoice()
            }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    mainHandler.post { currentCallbacks?.onStart() }
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    mainHandler.post { currentCallbacks?.onEnd() }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == activeSpeechId) {
                    mainHandler.post { currentCallbacks?.onError() }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == activeSpeechId) {
                    mainHandler.post { currentCallbacks?.onError() }
                }
            }
        })
    }

    private fun configureFemaleBengaliVoice() {
        val engine = tts ?: return
        val bdLocale = Locale("bn", "BD")
        val inLocale = Locale("bn", "IN")

        val langResult = engine.setLanguage(bdLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(inLocale)
        }

        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val selected = selectBestFemaleVoice(voices)
        if (selected != null) {
            runCatching { engine.voice = selected }
        }
    }

    private fun selectBestFemaleVoice(voices: Set<Voice>): Voice? {
        if (voices.isEmpty()) return null
        val isMale = { name: String ->
            val n = name.lowercase()
            n.contains("bam") || n.contains("male") || n.contains("man") ||
                n.contains("boy") || n.contains("pradip") || n.contains("hemant") ||
                n.contains("rishi")
        }
        val isBengali = { v: Voice ->
            v.locale.language.equals("bn", ignoreCase = true)
        }

        val explicitFemaleBn = voices.firstOrNull { v ->
            val n = v.name.lowercase()
            isBengali(v) && !isMale(n) && (
                n.contains("baf") || n.contains("female") || n.contains("woman") ||
                    n.contains("tanishaa") || n.contains("nabanita") ||
                    n.contains("#2") || n.contains("voice 2")
                )
        }
        if (explicitFemaleBn != null) return explicitFemaleBn

        val nonMaleBn = voices.filter { isBengali(it) && !isMale(it.name) }
        if (nonMaleBn.size > 1) return nonMaleBn[1]
        if (nonMaleBn.isNotEmpty()) return nonMaleBn[0]

        return voices.firstOrNull { v ->
            val n = v.name.lowercase()
            n.contains("female") || n.contains("swara") || n.contains("neerja") ||
                n.contains("aditi") || n.contains("kalpana") || n.contains("samantha")
        }
    }

    fun speak(
        rawText: String,
        pitch: Float = 1.35f,
        rate: Float = 0.98f,
        volume: Float = 1.0f,
        callbacks: Callbacks? = null
    ) {
        stop()
        val cleaned = cleanTextForSpeech(rawText)
        if (cleaned.isEmpty() || !isReady || tts == null) {
            mainHandler.post { callbacks?.onEnd() }
            return
        }

        currentCallbacks = callbacks
        val id = UUID.randomUUID().toString()
        activeSpeechId = id

        val engine = tts ?: return
        engine.setPitch(pitch.coerceIn(1.0f, 1.7f))
        engine.setSpeechRate(rate.coerceIn(0.75f, 1.3f))

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
        }
        val chunks = splitIntoChunks(cleaned, 320)
        chunks.forEachIndexed { idx, chunk ->
            val queueMode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utterId = if (idx == chunks.lastIndex) id else "${id}_$idx"
            engine.speak(chunk, queueMode, params, utterId)
        }
    }

    fun stop() {
        activeSpeechId = null
        currentCallbacks = null
        runCatching { tts?.stop() }
    }

    fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun cleanTextForSpeech(text: String): String {
        return text
            .replace(Regex("[*_#`~\\[\\]()]"), "")
            .replace(Regex("https?://\\S+"), "লিংক")
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitIntoChunks(text: String, maxLen: Int): List<String> {
        if (text.length <= maxLen) return listOf(text)
        val sentences = text.split(Regex("(?<=[।!?.\\n])\\s+")).filter { it.isNotBlank() }
        val result = mutableListOf<String>()
        var current = ""
        for (s in sentences) {
            val candidate = if (current.isEmpty()) s else "$current $s"
            if (candidate.length <= maxLen) {
                current = candidate
            } else {
                if (current.isNotEmpty()) result.add(current)
                current = s.take(maxLen)
            }
        }
        if (current.isNotEmpty()) result.add(current)
        return if (result.isEmpty()) listOf(text.take(maxLen)) else result
    }
}
