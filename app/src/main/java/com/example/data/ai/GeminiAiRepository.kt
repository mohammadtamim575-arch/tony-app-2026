package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.model.AnalyzedMessageResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "GeminiAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_MEDIA_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAiRepository(
    private val context: Context,
    private val useCloudAiProvider: () -> Boolean = { true },
    private val localBrain: LocalBengaliBrain = LocalBengaliBrain()
) : AiRepository {

    private val tuniSystemInstruction = content {
        text(
            """
            তুমি 'টুনি' — তানভীরের অত্যন্ত বিশ্বস্ত, বুদ্ধিমতী, মমতাময়ী ও মানবিক বাংলা এআই সহকারী।
            তানভীরের বাড়ি ব্রাহ্মণবাড়িয়ার আশুগঞ্জ উপজেলার লালপুর ইউনিয়নের কুড়ের পাড় গ্রামে।
            সবসময় স্বাভাবিক, আন্তরিক ও স্পষ্ট বাংলায় উত্তর দেবে (কণ্ঠে পড়ার উপযোগী সহজ বাক্য ব্যবহার করবে)।
            গোপন পাসওয়ার্ড, ব্যাংক/বিকাশ/নগদ পিন, গ্যালারি বা জিমেইল সম্পর্কে কখনোই ভুয়া প্রবেশাধিকার দাবি করবে না।
            যখন বাংলা ভয়েস মেসেজ, ছবি বা টেক্সট বিশ্লেষণ করবে, তখন সত্যিকারের অডিও/ছবির বিষয়বস্তু শুনে ও দেখে নির্ভুলভাবে জানাবে।
            """.trimIndent()
        )
    }

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = tuniSystemInstruction
        )

    private val primaryModel by lazy {
        createGeneralModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createGeneralModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val messageAnalysisSchema = Schema.obj(
        properties = mapOf(
            "sender" to Schema.string(description = "Sender name or app source in Bengali"),
            "transcript" to Schema.string(description = "Exact Bengali/English transcript or extracted text"),
            "summary" to Schema.string(description = "Clear natural Bengali explanation of what the message says"),
            "suggestedReply" to Schema.string(description = "Polite, ready-to-send Bengali reply")
        )
    )

    private fun createMessageAnalysisModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = messageAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = tuniSystemInstruction
        )

    private val primaryMessageModel by lazy {
        createMessageAnalysisModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackMessageModel by lazy {
        createMessageAnalysisModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun formatFriendlyError(e: Exception, defaultContext: String): String {
        val raw = e.message.orEmpty()
        Log.e(TAG, "$defaultContext failed: $raw", e)
        return when {
            e is TimeoutCancellationException -> "উত্তর আসতে একটু দেরি হয়েছে, অনুগ্রহ করে আবার চেষ্টা করুন।"
            raw.contains("403") || raw.contains("app check", ignoreCase = true) ->
                "এআই নিরাপত্তা যাচাইয়ে সমস্যা হয়েছে (App Check): ${e.localizedMessage ?: "HTTP 403"}"
            else -> "এআই থেকে উত্তর পাওয়া যায়নি: ${e.localizedMessage ?: defaultContext}"
        }
    }

    override suspend fun generateChatReply(
        prompt: String,
        mode: AiChatMode
    ): AiTextResponse {
        if (!useCloudAiProvider()) {
            return localBrain.generateChatReply(prompt, mode)
        }
        val fullPrompt = when (mode) {
            AiChatMode.SONG ->
                "তানভীরের জন্য এই বিষয়ে একটি আবেগপূর্ণ, সুরেলা বাংলা গান বা গজল লিখে দাও (শিরোনাম, স্থায়ী ও অন্তরাসহ): $prompt"
            AiChatMode.POEM ->
                "তানভীরের জন্য ৪-৬ লাইনের হৃদয়ছোঁয়া বাংলা কবিতা বা ফেসবুক স্ট্যাটাস লিখে দাও: $prompt"
            AiChatMode.CHAT ->
                "তানভীর তোমাকে বলছেন: \"$prompt\"। ২-৪টি স্বাভাবিক, মিষ্টি বাংলা বাক্যে উত্তর দাও।"
        }

        return try {
            val text = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            if (text.isNotBlank()) {
                AiTextResponse(text = text, isPlaceholder = false)
            } else {
                AiTextResponse(text = "এই মুহূর্তে উত্তর তৈরি করা যায়নি, আবার বলো আমার প্রিয়।", isPlaceholder = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiTextResponse(text = formatFriendlyError(e, "generateChatReply"), isPlaceholder = false)
        }
    }

    override suspend fun analyzeCameraScene(
        bitmap: Bitmap?,
        customPrompt: String
    ): AiTextResponse {
        if (bitmap == null) {
            return AiTextResponse(
                text = "ক্যামেরা থেকে স্পষ্ট ছবি পাওয়া যায়নি। ক্যামেরার সামনে জিনিসটি ধরে আবার চেষ্টা করুন।",
                isPlaceholder = false
            )
        }
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
        val promptContent = content {
            image(scaledBitmap)
            text(
                "$customPrompt। ছবিতে কী দেখা যাচ্ছে তা পরিষ্কারভাবে বাংলায় বর্ণনা করো এবং প্রাসঙ্গিক হলে বাংলাদেশের বাজারে আনুমানিক মূল্য বা ব্যবহার বলে দাও (৩-৪ বাক্যে)।"
            )
        }

        return try {
            val text = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            AiTextResponse(
                text = text.ifBlank { "ছবিটি বিশ্লেষণ করা হয়েছে, তবে বিস্তারিত শনাক্ত করা যায়নি।" },
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiTextResponse(text = formatFriendlyError(e, "analyzeCameraScene"), isPlaceholder = false)
        }
    }

    override suspend fun transcribeRecordedAudio(
        audioFile: File?,
        durationSeconds: Int
    ): AiTextResponse {
        if (audioFile == null || !audioFile.exists()) {
            return AiTextResponse(
                text = "অডিও ফাইলটি পাওয়া যায়নি। অনুগ্রহ করে আবার ভয়েস রেকর্ড করুন।",
                isPlaceholder = false
            )
        }

        val audioBytes = withContext(Dispatchers.IO) {
            runCatching { audioFile.readBytes() }.getOrNull()
        }
        if (audioBytes == null || audioBytes.isEmpty()) {
            return AiTextResponse(text = "অডিও রেকর্ডিং শূন্য বা পড়া যায়নি।", isPlaceholder = false)
        }
        if (audioBytes.size > MAX_INLINE_MEDIA_BYTES) {
            return AiTextResponse(text = "অডিও ফাইলটি অনেক বড় (২০ মেগাবাইটের বেশি)।", isPlaceholder = false)
        }

        val promptContent = content {
            inlineData(audioBytes, "audio/mp4")
            text(
                "এই বাংলা ভয়েস মেসেজটি মনোযোগ দিয়ে শুনো। প্রথমে ঠিক কী বলা হয়েছে তা সংক্ষেপে লেখো, তারপর তানভীরের জন্য এর সুন্দর একটি বাংলা উত্তর বা সারসংক্ষেপ দাও।"
            )
        }

        return try {
            val text = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            AiTextResponse(
                text = text.ifBlank { "ভয়েস রেকর্ড শোনা হয়েছে, কিন্তু কথা স্পষ্ট বোঝা যায়নি।" },
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiTextResponse(text = formatFriendlyError(e, "transcribeRecordedAudio"), isPlaceholder = false)
        }
    }

    override suspend fun analyzeIncomingMessage(
        mode: String,
        text: String?,
        imageUri: Uri?,
        audioUri: Uri?,
        replyIdea: String?
    ): AnalyzedMessageResult {
        if (!useCloudAiProvider() && mode == "text") {
            return localBrain.analyzeTextMessage(text.orEmpty(), replyIdea)
        }
        val ideaNote = replyIdea?.trim().orEmpty()
        val replyDirective = if (ideaNote.isNotEmpty()) {
            "তানভীরের উত্তর দেওয়ার ইচ্ছা: \"$ideaNote\" — এই অনুযায়ী ভদ্র ও স্বাভাবিক বাংলা উত্তর তৈরি করো।"
        } else {
            "বার্তাটির বিষয়বস্তু বুঝে ভদ্র, উপযোগী ও স্বাভাবিক একটি বাংলা উত্তর তৈরি করো।"
        }

        val requestContent = when (mode) {
            "image" -> {
                val bitmap = imageUri?.let { loadScaledBitmapFromUri(it) }
                if (bitmap == null) {
                    return AnalyzedMessageResult(
                        sender = "ত্রুটি",
                        transcript = "",
                        summary = "স্ক্রিনশট ছবিটি পড়া যায়নি। আবার ছবি বেছে নিন।",
                        suggestedReply = ideaNote.ifEmpty { "আসসালামু আলাইকুম, একটু পর দেখছি।" },
                        isPlaceholder = false
                    )
                }
                content {
                    image(bitmap)
                    text("এই মেসেঞ্জার/ইমো/হোয়াটসঅ্যাপ চ্যাট স্ক্রিনশটটি পড়ে sender, transcript, summary এবং suggestedReply জানাও। $replyDirective")
                }
            }

            "audio" -> {
                val media = audioUri?.let { readAudioBytesFromUri(it) }
                if (media == null) {
                    return AnalyzedMessageResult(
                        sender = "ত্রুটি",
                        transcript = "",
                        summary = "ভয়েস নোট অডিও ফাইলটি পড়া যায়নি। দয়া করে আবার অডিও ফাইল দিন।",
                        suggestedReply = ideaNote.ifEmpty { "আসসালামু আলাইকুম, আপনার ভয়েস শুনে একটু পর জানাচ্ছি।" },
                        isPlaceholder = false
                    )
                }
                val (bytes, mimeType) = media
                if (bytes.size > MAX_INLINE_MEDIA_BYTES) {
                    return AnalyzedMessageResult(
                        sender = "ফাইল বড়",
                        transcript = "",
                        summary = "অডিও ফাইলটি ২০ মেগাবাইটের বেশি বড়। ছোট ভয়েস নোট দিন।",
                        suggestedReply = ideaNote,
                        isPlaceholder = false
                    )
                }
                content {
                    inlineData(bytes, mimeType)
                    text("কেউ তানভীরকে এই বাংলা/আঞ্চলিক ভয়েস মেসেজটি পাঠিয়েছে। মনোযোগ দিয়ে পুরো অডিওটি শুনো এবং ঠিক কী বলেছে তা transcript-এ লেখো, সহজ বাংলায় মর্মার্থ summary-তে লেখো, এবং তানভীরের পক্ষ থেকে মানানসই উত্তর suggestedReply-তে লিখে দাও। $replyDirective")
                }
            }

            else -> {
                val raw = text?.trim().orEmpty()
                content {
                    text("বার্তাটি বিশ্লেষণ করো: \"$raw\"। sender, transcript, summary এবং suggestedReply তৈরি করো। $replyDirective")
                }
            }
        }

        return try {
            val jsonString = runWithFallback(
                primary = primaryMessageModel,
                fallback = fallbackMessageModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(requestContent).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return AnalyzedMessageResult(
                    sender = "বার্তা",
                    transcript = text.orEmpty(),
                    summary = "মডেল থেকে কোনো তথ্য পাওয়া যায়নি।",
                    suggestedReply = ideaNote,
                    isPlaceholder = false
                )
            }

            val obj = JSONObject(jsonString)
            AnalyzedMessageResult(
                sender = obj.optString("sender", "বার্তা প্রেরক").ifBlank { "বার্তা প্রেরক" },
                transcript = obj.optString("transcript", text.orEmpty()),
                summary = obj.optString("summary", "বার্তাটি পড়া হয়েছে।"),
                suggestedReply = obj.optString("suggestedReply", ideaNote),
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnalyzedMessageResult(
                sender = "বিশ্লেষণ ত্রুটি",
                transcript = text.orEmpty(),
                summary = formatFriendlyError(e, "analyzeIncomingMessage"),
                suggestedReply = ideaNote.ifEmpty { "আসসালামু আলাইকুম, আপনার বার্তা পেয়েছি।" },
                isPlaceholder = false
            )
        }
    }

    override suspend fun generateCallerReply(callerQuestion: String): AiTextResponse {
        if (!useCloudAiProvider()) {
            return localBrain.generateCallerReply(callerQuestion)
        }
        val prompt =
            "তানভীর এখন ব্যস্ত আছেন এবং তার হয়ে টুনি ফোন কল ধরেছে। কলার জিজ্ঞাসা করছেন: \"$callerQuestion\"। তানভীরের হয়ে ভদ্র, স্বাভাবিক বাংলায় ২ বাক্যে উত্তর দাও।"

        return try {
            val text = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString().trim()
            }
            AiTextResponse(
                text = text.ifBlank { "তানভীর ফ্রি হয়েই আপনাকে কল দেবেন।" },
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiTextResponse(text = formatFriendlyError(e, "generateCallerReply"), isPlaceholder = false)
        }
    }

    private fun scaleBitmapForAi(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = if (w >= h) maxDim.toFloat() / w else maxDim.toFloat() / h
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private suspend fun loadScaledBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)?.let { scaleBitmapForAi(it, 1024) }
            }
        }.getOrNull()
    }

    private suspend fun readAudioBytesFromUri(uri: Uri): Pair<ByteArray, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val rawMime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val guessedMime = when {
                rawMime.startsWith("audio/") -> rawMime
                uri.toString().endsWith(".ogg", true) || uri.toString().endsWith(".opus", true) -> "audio/ogg"
                uri.toString().endsWith(".mp3", true) -> "audio/mpeg"
                uri.toString().endsWith(".wav", true) -> "audio/wav"
                else -> "audio/mp4"
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.isNotEmpty()) bytes to guessedMime else null
        }.getOrNull()
    }
}
