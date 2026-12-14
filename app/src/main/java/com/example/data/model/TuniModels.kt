package com.example.data.model

import kotlinx.serialization.Serializable

enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    SLEEPING
}

enum class ActionType {
    CALL,
    WHATSAPP,
    SMS,
    YOUTUBE,
    MAPS,
    SEARCH,
    BATTERY,
    FLASHLIGHT,
    TIMER,
    JOKE,
    CALC,
    NOTE,
    SOCIAL,
    PLAYSTORE,
    SONG,
    CAMERA,
    READER,
    VOLUME,
    MEDIA,
    SETTINGS_PANEL,
    ALARM,
    NAVIGATION
}

@Serializable
data class ActionPayload(
    val type: ActionType,
    val label: String,
    val targetUrl: String? = null,
    val targetPackage: String? = null,
    val copyText: String? = null,
    val secondaryLabel: String? = null,
    val secondaryUrl: String? = null
)

data class Contact(
    val id: Long = 0L,
    val name: String,
    val relationship: String,
    val phone: String,
    val whatsapp: String,
    val avatarColorHex: Long
)

data class ChatMessage(
    val id: Long = 0L,
    val sender: String, // "user" or "tuni"
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionTaken: ActionPayload? = null,
    val isAiPlaceholder: Boolean = false
)

data class NoteItem(
    val id: Long = 0L,
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class BubbleSize(val labelBn: String, val sizeDp: Int) {
    SM("ছোট (Small)", 60),
    MD("মাঝারি (Medium)", 76),
    LG("বড় (Large)", 92)
}

data class CompanionSettings(
    val wakeWord: String = "টুনি",
    val alwaysListening: Boolean = true,
    val voicePitch: Float = 1.35f,
    val voiceRate: Float = 0.98f,
    val voiceVolume: Float = 1.0f,
    val bubbleSize: BubbleSize = BubbleSize.MD,
    val soundEffects: Boolean = true,
    val hapticFeedback: Boolean = true,
    val autoSpeakResponse: Boolean = true,
    val floatingMode: Boolean = false,
    val pinLockEnabled: Boolean = false,
    val securityPassword: String = "",
    val autoAnswerCalls: Boolean = false,
    val autoAnswerSpeakerGreeting: Boolean = true,
    val alwaysOnServiceEnabled: Boolean = false,
    val announceNotifications: Boolean = true,
    val useCloudAi: Boolean = true
)

sealed interface SharedMediaPayload {
    data class Text(val text: String) : SharedMediaPayload
    data class Image(val uriString: String) : SharedMediaPayload
    data class Audio(val uriString: String, val fileName: String? = null) : SharedMediaPayload
}

data class AnalyzedMessageResult(
    val sender: String,
    val transcript: String,
    val summary: String,
    val suggestedReply: String,
    val isPlaceholder: Boolean = false
)

data class CallExchange(
    val sender: String, // "tuni" or "caller"
    val text: String,
    val isPlaceholder: Boolean = false
)

enum class CallStatus {
    IDLE,
    RINGING,
    CONNECTED,
    ENDED
}

enum class RealCallPhase {
    IDLE,
    RINGING,
    OFFHOOK
}
