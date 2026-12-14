package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.CompanionSettings
import com.example.domain.DeviceActionController
import com.example.notifications.CapturedMessageNotification
import com.example.notifications.TuniNotificationListenerService
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldDeepBg
import com.example.ui.theme.EmeraldMutedText
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceHigh
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationInboxScreen(
    settings: CompanionSettings,
    isAlwaysOnRunning: Boolean,
    isNotificationAccessEnabled: Boolean,
    notifications: List<CapturedMessageNotification>,
    deviceActions: DeviceActionController,
    onRefreshWatchCapabilities: () -> Unit,
    onToggleAlwaysOnService: (Boolean) -> Unit,
    onUpdateSettings: ((CompanionSettings) -> CompanionSettings) -> Unit,
    onSpeakNotification: (CapturedMessageNotification) -> Unit,
    onReplyToNotification: (CapturedMessageNotification) -> Unit,
    onDirectReplyNotification: (CapturedMessageNotification, String) -> Unit,
    onClearNotifications: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var directReplyTarget by remember { mutableStateOf<CapturedMessageNotification?>(null) }
    var directReplyText by remember { mutableStateOf("") }
    val fgsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            onToggleAlwaysOnService(true)
        }
        onRefreshWatchCapabilities()
    }

    val notificationAccessLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshWatchCapabilities()
    }

    LaunchedEffect(Unit) {
        onRefreshWatchCapabilities()
    }

    fun enable24x7Watch(enable: Boolean) {
        if (!enable) {
            onToggleAlwaysOnService(false)
            return
        }
        val permsToAsk = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permsToAsk.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permsToAsk.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (permsToAsk.isEmpty()) {
            onToggleAlwaysOnService(true)
        } else {
            fgsPermLauncher.launch(permsToAsk.toTypedArray())
        }
    }

    Scaffold(
        containerColor = EmeraldDeepBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("মেসেঞ্জার, ইমু ও ২৪ ঘণ্টা নজরদারি") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("notifications_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                actions = {
                    if (notifications.isNotEmpty()) {
                        IconButton(
                            onClick = onClearNotifications,
                            modifier = Modifier.testTag("notifications_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "তালিকা পরিষ্কার করুন")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 14.dp)
        ) {
            // Setup & 24/7 Controls Card
            item {
                Surface(
                    color = EmeraldSurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldCardBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = EmeraldBright)
                            Text(
                                text = "২৪ ঘণ্টা স্মার্ট নজরদারি সেটআপ",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldBright
                            )
                        }

                        Text(
                            text = "নোটিফিকেশন অনুমতি দিলে মেসেঞ্জার, ইমো, হোয়াটসঅ্যাপ বা টেলিগ্রামে যে কেউ নক বা বাংলা ভয়েস মেসেজ পাঠালেই টুনি সাথে সাথে জানিয়ে দেবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSoftText
                        )

                        // Notification Listener Permission Button
                        Button(
                            onClick = {
                                notificationAccessLauncher.launch(
                                    TuniNotificationListenerService.createSettingsIntent()
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isNotificationAccessEnabled) EmeraldSurfaceHigh else EmeraldPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_notification_listener_button")
                        ) {
                            Icon(
                                imageVector = if (isNotificationAccessEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = if (isNotificationAccessEnabled) EmeraldBright else MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (isNotificationAccessEnabled) {
                                    "১. মেসেঞ্জার ও ইমু নোটিফিকেশন অ্যাক্সেস সক্রিয়"
                                } else {
                                    "১. মেসেঞ্জার ও ইমু নোটিফিকেশন অনুমতি দিন"
                                }
                            )
                        }

                        HorizontalDivider(color = EmeraldCardBorder)

                        // 24/7 Foreground Microphone Service Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = if (isAlwaysOnRunning) EmeraldBright else EmeraldSoftText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("২৪ ঘণ্টা ব্যাকগ্রাউন্ড মাইক্রোফোন", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    if (isAlwaysOnRunning) {
                                        "সক্রিয় আছে — স্ক্রিন বন্ধ থাকলেও টুনি প্রস্তুত থাকবে"
                                    } else {
                                        "চালু করলে সারাদিন-রাত নোটিফিকেশন বারে সক্রিয় থাকবে"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isAlwaysOnRunning) EmeraldBright else EmeraldSoftText
                                )
                            }
                            Switch(
                                checked = settings.alwaysOnServiceEnabled || isAlwaysOnRunning,
                                onCheckedChange = { enable24x7Watch(it) },
                                modifier = Modifier.testTag("always_on_24_7_switch")
                            )
                        }

                        // Announce knocks aloud toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("নক এলেই মুখে বলে জানাবে", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "কে মেসেজ বা ভয়েস পাঠিয়েছে টুনি পড়ে শোনাবে",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSoftText
                                )
                            }
                            Switch(
                                checked = settings.announceNotifications,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(announceNotifications = enabled) }
                                },
                                modifier = Modifier.testTag("announce_knocks_switch")
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "সাম্প্রতিক মেসেঞ্জার, ইমু ও হোয়াটসঅ্যাপ নক (${DeviceActionController.enToBnDigits(notifications.size.toString())})",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGold
                )
            }

            if (notifications.isEmpty()) {
                item {
                    Surface(
                        color = EmeraldSurface,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EmeraldCardBorder, RoundedCornerShape(18.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "এখনও কোনো নতুন মেসেঞ্জার বা ইমু নক পাওয়া যায়নি।",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "ওপরের ১ নম্বর বোতামে গিয়ে \"টুনি মেসেঞ্জার ও ইমু নক পাঠক\" চালু করে দিলে নতুন মেসেজ আসা মাত্র এখানে ও মুখে শোনা যাবে।",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldSoftText
                            )
                        }
                    }
                }
            } else {
                items(notifications, key = { it.id }) { item ->
                    NotificationKnockCard(
                        item = item,
                        onSpeak = { onSpeakNotification(item) },
                        onReply = {
                            if (item.canDirectReply && !item.isVoiceMessage) {
                                directReplyTarget = item
                                directReplyText = ""
                            } else {
                                onReplyToNotification(item)
                            }
                        },
                        onOpenApp = {
                            deviceActions.launchPackageOrUrl(item.packageName, "https://www.messenger.com")
                        }
                    )
                }
            }
        }
    }

    directReplyTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { directReplyTarget = null },
            containerColor = EmeraldSurface,
            title = { Text("${target.appName}-এ সরাসরি উত্তর") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.sender}: ${target.text}",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldSoftText
                    )
                    OutlinedTextField(
                        value = directReplyText,
                        onValueChange = { directReplyText = it },
                        label = { Text("উত্তর লিখুন (অ্যাপ না খুলেই চলে যাবে)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("direct_reply_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (directReplyText.isNotBlank()) {
                            onDirectReplyNotification(target, directReplyText)
                            directReplyTarget = null
                        }
                    },
                    enabled = directReplyText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("direct_reply_send_button")
                ) {
                    Text("সরাসরি পাঠান")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        directReplyTarget = null
                        onReplyToNotification(target)
                    }) {
                        Text("এআই উত্তর")
                    }
                    TextButton(onClick = { directReplyTarget = null }) {
                        Text("বাতিল")
                    }
                }
            }
        )
    }
}

@Composable
private fun NotificationKnockCard(
    item: CapturedMessageNotification,
    onSpeak: () -> Unit,
    onReply: () -> Unit,
    onOpenApp: () -> Unit
) {
    val timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(item.timestampMillis))

    Surface(
        color = EmeraldSurfaceHigh,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EmeraldCardBorder, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, AmberBorder, RoundedCornerShape(50))
                    ) {
                        Text(
                            text = item.appName,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (item.isVoiceMessage) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("ভয়েস মেসেজ", style = MaterialTheme.typography.labelSmall, color = EmeraldBright)
                        }
                    }
                }
                Text(timeText, style = MaterialTheme.typography.labelSmall, color = EmeraldMutedText)
            }

            Text(item.sender, style = MaterialTheme.typography.titleSmall, color = EmeraldBright)
            Text(item.text, style = MaterialTheme.typography.bodyMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onSpeak,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("শুনুন", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onReply,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            item.isVoiceMessage -> "ভয়েস দিন"
                            item.canDirectReply -> "সরাসরি উত্তর"
                            else -> "উত্তর লিখুন"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                OutlinedButton(
                    onClick = onOpenApp,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "অ্যাপ খুলুন", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
