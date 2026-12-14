package com.example.data.ai

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.model.AnalyzedMessageResult
import kotlinx.coroutines.delay
import java.io.File

enum class AiChatMode {
    CHAT,
    SONG,
    POEM
}

data class AiTextResponse(
    val text: String,
    val isPlaceholder: Boolean = false
)

interface AiRepository {
    suspend fun generateChatReply(
        prompt: String,
        mode: AiChatMode = AiChatMode.CHAT
    ): AiTextResponse

    suspend fun analyzeCameraScene(
        bitmap: Bitmap?,
        customPrompt: String
    ): AiTextResponse

    suspend fun transcribeRecordedAudio(
        audioFile: File?,
        durationSeconds: Int
    ): AiTextResponse

    suspend fun analyzeIncomingMessage(
        mode: String, // "text", "image", "audio"
        text: String?,
        imageUri: Uri?,
        audioUri: Uri?,
        replyIdea: String?
    ): AnalyzedMessageResult

    suspend fun generateCallerReply(callerQuestion: String): AiTextResponse
}

class PlaceholderAiRepository : AiRepository {

    override suspend fun generateChatReply(
        prompt: String,
        mode: AiChatMode
    ): AiTextResponse {
        delay(350)
        val text = when (mode) {
            AiChatMode.SONG -> "নমুনা গান: মেঘনার পাড়ে রোদের হাসি, তোমায় প্রিয় ভালোবাসি।"
            AiChatMode.POEM -> "নীল আকাশের মেঘের দেশে, মন হারিয়ে যায় নিমেষে।"
            AiChatMode.CHAT -> "আমার প্রিয় তানভীর, ইন্টারনেট বা এআই সংযোগ পরীক্ষা করে আবার বলো!"
        }
        return AiTextResponse(text = text, isPlaceholder = true)
    }

    override suspend fun analyzeCameraScene(bitmap: Bitmap?, customPrompt: String): AiTextResponse {
        delay(350)
        return AiTextResponse(
            text = "ক্যামেরার ছবি বিশ্লেষণের জন্য ইন্টারনেট ও জেমিনি সংযোগ প্রয়োজন।",
            isPlaceholder = true
        )
    }

    override suspend fun transcribeRecordedAudio(audioFile: File?, durationSeconds: Int): AiTextResponse {
        delay(350)
        return AiTextResponse(
            text = "${durationSeconds} সেকেন্ডের অডিও রেকর্ড হয়েছে, কিন্তু এআই সংযোগ পাওয়া যায়নি।",
            isPlaceholder = true
        )
    }

    override suspend fun analyzeIncomingMessage(
        mode: String,
        text: String?,
        imageUri: Uri?,
        audioUri: Uri?,
        replyIdea: String?
    ): AnalyzedMessageResult {
        delay(350)
        val idea = replyIdea?.trim().orEmpty().ifEmpty { "আসসালামু আলাইকুম, আপনার বার্তা পেয়েছি।" }
        return AnalyzedMessageResult(
            sender = "বার্তা",
            transcript = text.orEmpty(),
            summary = "এই মুহূর্তে বার্তাটি বিশ্লেষণ করা যায়নি।",
            suggestedReply = idea,
            isPlaceholder = true
        )
    }

    override suspend fun generateCallerReply(callerQuestion: String): AiTextResponse {
        delay(350)
        return AiTextResponse(
            text = "আপনার কথা \"$callerQuestion\" তানভীরকে জানিয়ে দেব। ধন্যবাদ!",
            isPlaceholder = true
        )
    }
}
