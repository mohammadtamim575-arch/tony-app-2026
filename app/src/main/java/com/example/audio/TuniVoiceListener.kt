package com.example.audio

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
import androidx.core.content.ContextCompat

class TuniVoiceListener(
    private val context: Context,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onWakeWord()
        fun onTranscript(transcript: String, isFinal: Boolean)
        fun onListeningChange(isListening: Boolean)
        fun onError(message: String)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var isListening = false
    private var shouldKeepListening = false
    private var isPausedForSpeech = false
    private var isAwake = false
    private var wakeWord = "টুনি"
    private var pendingInterim = ""
    private var hasFinalInSession = false

    private val silenceResetRunnable = Runnable { isAwake = false }
    private val restartRunnable = Runnable {
        if (shouldKeepListening && !isPausedForSpeech && !isListening) {
            start(alwaysListen = true)
        }
    }

    fun setWakeWord(word: String) {
        wakeWord = word.lowercase().trim().ifEmpty { "টুনি" }
    }

    private fun wakeWordVariants(): List<String> = listOf(
        wakeWord, "টুনি", "টুনী", "তুনি", "তূনী", "টুনু",
        "tuni", "hey tuni", "হেই টুনি", "শুনছো", "ওগো টুনি"
    ).filter { it.isNotBlank() }

    fun isSpeechAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureRecognizer() {
        if (recognizer != null) return
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    hasFinalInSession = false
                    pendingInterim = ""
                    callbacks.onListeningChange(true)
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    isListening = false
                    callbacks.onListeningChange(false)
                }

                override fun onError(error: Int) {
                    isListening = false
                    callbacks.onListeningChange(false)

                    if (!isPausedForSpeech && pendingInterim.isNotBlank() && !hasFinalInSession) {
                        val flushed = pendingInterim
                        pendingInterim = ""
                        handleUtterance(flushed, isFinal = true)
                        return
                    }
                    pendingInterim = ""

                    when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            shouldKeepListening = false
                            callbacks.onError("মাইক্রোফোনের অনুমতি দিন")
                        }
                        SpeechRecognizer.ERROR_AUDIO -> {
                            shouldKeepListening = false
                            callbacks.onError("ফোনের মাইক্রোফোন পাওয়া যায়নি বা অন্য অ্যাপ ব্যবহার করছে")
                        }
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            if (shouldKeepListening && !isPausedForSpeech) {
                                scheduleRestart(500L)
                            }
                        }
                        else -> {
                            if (shouldKeepListening && !isPausedForSpeech) {
                                scheduleRestart(1200L)
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    callbacks.onListeningChange(false)
                    if (isPausedForSpeech) return

                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        hasFinalInSession = true
                        pendingInterim = ""
                        handleUtterance(best, isFinal = true)
                    }
                    if (shouldKeepListening && !isPausedForSpeech) {
                        scheduleRestart(550L)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (isPausedForSpeech) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val interim = matches?.firstOrNull()?.trim().orEmpty()
                    if (interim.isNotEmpty()) {
                        pendingInterim = interim
                        handleUtterance(interim, isFinal = false)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }

    private fun handleUtterance(rawText: String, isFinal: Boolean) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return
        val lower = trimmed.lowercase()
        val variants = wakeWordVariants()
        val containsWake = variants.any { lower.contains(it) }

        if (containsWake && !isAwake) {
            isAwake = true
            callbacks.onWakeWord()
            var cleaned = trimmed
            for (v in variants) {
                cleaned = cleaned.replace(v, "", ignoreCase = true)
            }
            cleaned = cleaned.trim()
            if (cleaned.length > 1 && isFinal) {
                callbacks.onTranscript(cleaned, true)
                resetSilenceTimer()
                return
            }
        }

        if (isFinal) {
            callbacks.onTranscript(trimmed, true)
            resetSilenceTimer()
        } else {
            callbacks.onTranscript(trimmed, false)
        }
    }

    private fun resetSilenceTimer() {
        mainHandler.removeCallbacks(silenceResetRunnable)
        mainHandler.postDelayed(silenceResetRunnable, 14_000L)
    }

    private fun scheduleRestart(delayMs: Long) {
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    fun start(alwaysListen: Boolean = false) {
        mainHandler.post {
            shouldKeepListening = alwaysListen
            isPausedForSpeech = false
            if (!hasRecordPermission()) {
                callbacks.onError("মাইক্রোফোনের অনুমতি দিন")
                return@post
            }
            if (!isSpeechAvailable()) {
                callbacks.onError("এই ডিভাইসে সরাসরি স্পিচ রিকগনিশন পাওয়া যায়নি। পাশের ভয়েস রেকর্ড বা লিখুন বোতাম ব্যবহার করুন।")
                return@post
            }
            ensureRecognizer()
            if (!isListening) {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                runCatching {
                    recognizer?.startListening(intent)
                }.onFailure {
                    callbacks.onError("ভয়েস ইনপুট চালু করা যায়নি। নিচের কিবোর্ড বোতামে লিখে কথা বলুন।")
                }
            }
        }
    }

    fun wakeUpManually(alwaysListen: Boolean = true) {
        isAwake = true
        isPausedForSpeech = false
        resetSilenceTimer()
        callbacks.onWakeWord()
        if (!isListening) {
            start(alwaysListen)
        } else {
            shouldKeepListening = alwaysListen
        }
    }

    fun pauseForSpeech() {
        mainHandler.post {
            isPausedForSpeech = true
            mainHandler.removeCallbacks(restartRunnable)
            if (isListening) {
                runCatching { recognizer?.stopListening() }
            }
        }
    }

    fun resumeAfterSpeech() {
        mainHandler.post {
            isPausedForSpeech = false
            if (shouldKeepListening && !isListening) {
                scheduleRestart(450L)
            }
        }
    }

    fun stop() {
        mainHandler.post {
            shouldKeepListening = false
            isPausedForSpeech = false
            isAwake = false
            mainHandler.removeCallbacks(silenceResetRunnable)
            mainHandler.removeCallbacks(restartRunnable)
            runCatching {
                recognizer?.stopListening()
                recognizer?.cancel()
            }
            isListening = false
            callbacks.onListeningChange(false)
        }
    }

    fun release() {
        stop()
        mainHandler.post {
            runCatching { recognizer?.destroy() }
            recognizer = null
        }
    }
}
