package com.example.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

data class CapturedMessageNotification(
    val id: String,
    val appName: String,
    val packageName: String,
    val sender: String,
    val text: String,
    val isVoiceMessage: Boolean,
    val timestampMillis: Long,
    val canDirectReply: Boolean = false
)

private data class NotificationReplyTarget(
    val id: String,
    val appName: String,
    val sender: String,
    val actionIntent: PendingIntent,
    val remoteInputs: Array<RemoteInput>
)

object MessageNotificationBus {
    private val _notifications = MutableStateFlow<List<CapturedMessageNotification>>(emptyList())
    val notifications: StateFlow<List<CapturedMessageNotification>> = _notifications.asStateFlow()

    private val _incomingEvents = MutableSharedFlow<CapturedMessageNotification>(extraBufferCapacity = 16)
    val incomingEvents: SharedFlow<CapturedMessageNotification> = _incomingEvents.asSharedFlow()

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val replyTargets = ConcurrentHashMap<String, NotificationReplyTarget>()

    fun setServiceConnected(connected: Boolean) {
        _isServiceConnected.value = connected
    }

    internal fun postNotification(
        item: CapturedMessageNotification,
        replyIntent: PendingIntent?,
        remoteInputs: Array<RemoteInput>?
    ) {
        val now = System.currentTimeMillis()
        val current = _notifications.value
        val isDuplicate = current.any {
            it.packageName == item.packageName &&
                it.sender == item.sender &&
                it.text == item.text &&
                (now - it.timestampMillis) < 15_000L
        }

        if (replyIntent != null && !remoteInputs.isNullOrEmpty()) {
            replyTargets[item.id] = NotificationReplyTarget(
                id = item.id,
                appName = item.appName,
                sender = item.sender,
                actionIntent = replyIntent,
                remoteInputs = remoteInputs
            )
            if (replyTargets.size > 40) {
                val activeIds = current.map { it.id }.toSet()
                replyTargets.keys.filter { it !in activeIds && it != item.id }.forEach {
                    replyTargets.remove(it)
                }
            }
        }

        if (isDuplicate) return

        _notifications.update { list ->
            (listOf(item) + list).take(40)
        }
        _incomingEvents.tryEmit(item)
    }

    fun sendDirectReply(
        context: Context,
        replyText: String,
        notificationId: String? = null,
        preferredAppKeyword: String? = null
    ): Pair<Boolean, String> {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) {
            return false to "উত্তর হিসেবে কী পাঠাতে চান তা বলুন বা লিখুন।"
        }

        val currentList = _notifications.value
        val targetItem = when {
            notificationId != null -> currentList.firstOrNull { it.id == notificationId && replyTargets.containsKey(it.id) }
            !preferredAppKeyword.isNullOrBlank() -> currentList.firstOrNull {
                replyTargets.containsKey(it.id) &&
                    (it.appName.contains(preferredAppKeyword, ignoreCase = true) ||
                        it.sender.contains(preferredAppKeyword, ignoreCase = true))
            } ?: currentList.firstOrNull { replyTargets.containsKey(it.id) }
            else -> currentList.firstOrNull { replyTargets.containsKey(it.id) }
        }

        val target = targetItem?.let { replyTargets[it.id] }
            ?: return false to "সাম্প্রতিক কোনো মেসেঞ্জার বা হোয়াটসঅ্যাপ নোটিফিকেশনে সরাসরি রিপ্লাই অপশন পাওয়া যায়নি।"

        return try {
            val localIntent = Intent()
            val resultsBundle = Bundle()
            for (input in target.remoteInputs) {
                resultsBundle.putCharSequence(input.resultKey, cleanReply)
            }
            RemoteInput.addResultsToIntent(target.remoteInputs, localIntent, resultsBundle)
            target.actionIntent.send(context, 0, localIntent)
            true to "${target.appName}-এ ${target.sender}-কে সরাসরি উত্তর পাঠানো হয়েছে: \"$cleanReply\""
        } catch (_: Exception) {
            false to "${target.appName}-এ সরাসরি উত্তর পাঠানো যায়নি (সম্ভবত নোটিফিকেশনটির মেয়াদ শেষ হয়েছে)।"
        }
    }

    fun clearAll() {
        _notifications.value = emptyList()
        replyTargets.clear()
    }
}

class TuniNotificationListenerService : NotificationListenerService() {

    private val allowedPackages = mapOf(
        "com.facebook.orca" to "Messenger",
        "com.imo.android.imoim" to "Imo",
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram",
        "com.facebook.katana" to "Facebook",
        "com.facebook.lite" to "Facebook Lite"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        MessageNotificationBus.setServiceConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        MessageNotificationBus.setServiceConnected(false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val appName = allowedPackages[pkg] ?: return
        val notification = sbn.notification ?: return

        // Ignore silent group summary shells unless they hold actual text
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val rawTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val rawBig = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val rawText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val body = rawBig.ifBlank { rawText }

        if (rawTitle.isBlank() && body.isBlank()) return
        // Filter generic OS noise strings
        val lowerBody = body.lowercase()
        if (lowerBody.contains("checking for new messages") || lowerBody.contains("chat heads active")) return

        val isVoice = lowerBody.contains("voice") ||
            lowerBody.contains("audio") ||
            lowerBody.contains("ভয়েস") ||
            lowerBody.contains("ভয়েস") ||
            lowerBody.contains("অডিও")

        val replyAction = notification.actions?.firstOrNull { action ->
            action.actionIntent != null && !action.remoteInputs.isNullOrEmpty()
        }

        val item = CapturedMessageNotification(
            id = "${sbn.key}_${sbn.postTime}",
            appName = appName,
            packageName = pkg,
            sender = rawTitle.ifBlank { appName },
            text = body.ifBlank { "নতুন বার্তা এসেছে" },
            isVoiceMessage = isVoice,
            timestampMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
            canDirectReply = replyAction != null
        )
        MessageNotificationBus.postNotification(
            item = item,
            replyIntent = replyAction?.actionIntent,
            remoteInputs = replyAction?.remoteInputs
        )
    }

    companion object {
        fun isNotificationAccessEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(context, TuniNotificationListenerService::class.java).flattenToString()
            return flat.split(":").any {
                it.equals(expected, ignoreCase = true) || it.contains(context.packageName)
            }
        }

        fun createSettingsIntent(): Intent =
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
