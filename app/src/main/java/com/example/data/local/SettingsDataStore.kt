package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BubbleSize
import com.example.data.model.CompanionSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tuniDataStore: DataStore<Preferences> by preferencesDataStore(name = "tuni_settings_prefs")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val WAKE_WORD = stringPreferencesKey("wake_word")
        val ALWAYS_LISTENING = booleanPreferencesKey("always_listening")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_RATE = floatPreferencesKey("voice_rate")
        val VOICE_VOLUME = floatPreferencesKey("voice_volume")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val SOUND_EFFECTS = booleanPreferencesKey("sound_effects")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val FLOATING_MODE = booleanPreferencesKey("floating_mode")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val SECURITY_PASSWORD = stringPreferencesKey("security_password")
        val AUTO_ANSWER_CALLS = booleanPreferencesKey("auto_answer_calls")
        val AUTO_ANSWER_SPEAKER_GREETING = booleanPreferencesKey("auto_answer_speaker_greeting")
        val ALWAYS_ON_SERVICE = booleanPreferencesKey("always_on_service")
        val ANNOUNCE_NOTIFICATIONS = booleanPreferencesKey("announce_notifications")
        val USE_CLOUD_AI = booleanPreferencesKey("use_cloud_ai")
    }

    val settingsFlow: Flow<CompanionSettings> = context.tuniDataStore.data.map { prefs ->
        val sizeStr = prefs[Keys.BUBBLE_SIZE] ?: BubbleSize.MD.name
        val bubbleSize = runCatching { BubbleSize.valueOf(sizeStr) }.getOrDefault(BubbleSize.MD)
        CompanionSettings(
            wakeWord = prefs[Keys.WAKE_WORD] ?: "টুনি",
            alwaysListening = prefs[Keys.ALWAYS_LISTENING] ?: true,
            voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.35f,
            voiceRate = prefs[Keys.VOICE_RATE] ?: 0.98f,
            voiceVolume = prefs[Keys.VOICE_VOLUME] ?: 1.0f,
            bubbleSize = bubbleSize,
            soundEffects = prefs[Keys.SOUND_EFFECTS] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            autoSpeakResponse = prefs[Keys.AUTO_SPEAK] ?: true,
            floatingMode = prefs[Keys.FLOATING_MODE] ?: false,
            pinLockEnabled = prefs[Keys.PIN_LOCK_ENABLED] ?: false,
            securityPassword = prefs[Keys.SECURITY_PASSWORD] ?: "",
            autoAnswerCalls = prefs[Keys.AUTO_ANSWER_CALLS] ?: false,
            autoAnswerSpeakerGreeting = prefs[Keys.AUTO_ANSWER_SPEAKER_GREETING] ?: true,
            alwaysOnServiceEnabled = prefs[Keys.ALWAYS_ON_SERVICE] ?: false,
            announceNotifications = prefs[Keys.ANNOUNCE_NOTIFICATIONS] ?: true,
            useCloudAi = prefs[Keys.USE_CLOUD_AI] ?: true
        )
    }

    suspend fun updateSettings(transform: (CompanionSettings) -> CompanionSettings) {
        context.tuniDataStore.edit { prefs ->
            val currentSize = runCatching {
                BubbleSize.valueOf(prefs[Keys.BUBBLE_SIZE] ?: BubbleSize.MD.name)
            }.getOrDefault(BubbleSize.MD)

            val current = CompanionSettings(
                wakeWord = prefs[Keys.WAKE_WORD] ?: "টুনি",
                alwaysListening = prefs[Keys.ALWAYS_LISTENING] ?: true,
                voicePitch = prefs[Keys.VOICE_PITCH] ?: 1.35f,
                voiceRate = prefs[Keys.VOICE_RATE] ?: 0.98f,
                voiceVolume = prefs[Keys.VOICE_VOLUME] ?: 1.0f,
                bubbleSize = currentSize,
                soundEffects = prefs[Keys.SOUND_EFFECTS] ?: true,
                hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
                autoSpeakResponse = prefs[Keys.AUTO_SPEAK] ?: true,
                floatingMode = prefs[Keys.FLOATING_MODE] ?: false,
                pinLockEnabled = prefs[Keys.PIN_LOCK_ENABLED] ?: false,
                securityPassword = prefs[Keys.SECURITY_PASSWORD] ?: "",
                autoAnswerCalls = prefs[Keys.AUTO_ANSWER_CALLS] ?: false,
                autoAnswerSpeakerGreeting = prefs[Keys.AUTO_ANSWER_SPEAKER_GREETING] ?: true,
                alwaysOnServiceEnabled = prefs[Keys.ALWAYS_ON_SERVICE] ?: false,
                announceNotifications = prefs[Keys.ANNOUNCE_NOTIFICATIONS] ?: true,
                useCloudAi = prefs[Keys.USE_CLOUD_AI] ?: true
            )

            val updated = transform(current)
            prefs[Keys.WAKE_WORD] = updated.wakeWord
            prefs[Keys.ALWAYS_LISTENING] = updated.alwaysListening
            prefs[Keys.VOICE_PITCH] = updated.voicePitch
            prefs[Keys.VOICE_RATE] = updated.voiceRate
            prefs[Keys.VOICE_VOLUME] = updated.voiceVolume
            prefs[Keys.BUBBLE_SIZE] = updated.bubbleSize.name
            prefs[Keys.SOUND_EFFECTS] = updated.soundEffects
            prefs[Keys.HAPTIC_FEEDBACK] = updated.hapticFeedback
            prefs[Keys.AUTO_SPEAK] = updated.autoSpeakResponse
            prefs[Keys.FLOATING_MODE] = updated.floatingMode
            prefs[Keys.PIN_LOCK_ENABLED] = updated.pinLockEnabled
            prefs[Keys.SECURITY_PASSWORD] = updated.securityPassword
            prefs[Keys.AUTO_ANSWER_CALLS] = updated.autoAnswerCalls
            prefs[Keys.AUTO_ANSWER_SPEAKER_GREETING] = updated.autoAnswerSpeakerGreeting
            prefs[Keys.ALWAYS_ON_SERVICE] = updated.alwaysOnServiceEnabled
            prefs[Keys.ANNOUNCE_NOTIFICATIONS] = updated.announceNotifications
            prefs[Keys.USE_CLOUD_AI] = updated.useCloudAi
        }
    }

    suspend fun resetSettings() {
        context.tuniDataStore.edit { it.clear() }
    }
}
