package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.DeviceActionController
import com.example.ui.TuniScreen
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceHigh

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UnifiedMenuSheet(
    floatingMode: Boolean,
    deviceActions: DeviceActionController,
    onDismiss: () -> Unit,
    onNavigateScreen: (TuniScreen) -> Unit,
    onOpenMessageReader: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenPlayStoreDialog: () -> Unit,
    onOpenSongStudioDialog: () -> Unit,
    onOpenPrivacyDialog: () -> Unit,
    onToggleFloatingMode: () -> Unit,
    onLockAppNow: () -> Unit,
    onRunQuickCommand: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = EmeraldSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "টুনির স্মার্ট মেনু",
                style = MaterialTheme.typography.titleLarge,
                color = EmeraldBright
            )

            Text(
                text = "তাৎক্ষণিক মোবাইল অ্যাকশন",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldSoftText
            )

            // Quick Actions Grid (2-column FlowRow)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                maxItemsInEachRow = 2,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Shop,
                    title = "প্লে স্টোর ডাউনলোড",
                    tint = EmeraldBright,
                    testTag = "menu_play_store_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenPlayStoreDialog
                )
                QuickActionTile(
                    icon = Icons.Rounded.MusicNote,
                    title = "গান লেখার স্টুডিও",
                    tint = AmberGold,
                    testTag = "menu_song_studio_tile",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenSongStudioDialog
                )
                QuickActionTile(
                    icon = Icons.Rounded.Public,
                    title = "ফেসবুকে পোস্ট",
                    tint = Color(0xFF60A5FA),
                    testTag = "menu_fb_post_tile",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onRunQuickCommand("ফেসবুকে সুন্দর একটা ভালোবাসার পোস্ট লিখে দাও")
                    }
                )
                QuickActionTile(
                    icon = Icons.Rounded.MusicNote,
                    title = "ইউটিউব গান",
                    tint = Color(0xFFF87171),
                    testTag = "menu_yt_song_tile",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        deviceActions.openYouTube("বাংলা রোমান্টিক গান")
                    }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Public,
                    title = "টেলিগ্রাম / ইমো",
                    tint = Color(0xFF38BDF8),
                    testTag = "menu_telegram_imo_tile",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        deviceActions.openTelegram()
                    }
                )
                QuickActionTile(
                    icon = Icons.Rounded.Call,
                    title = "আম্মুকে কল দিন",
                    tint = EmeraldBright,
                    testTag = "menu_call_ammu_tile",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onRunQuickCommand("আম্মুকে কল দাও")
                    }
                )
            }

            HorizontalDivider(color = EmeraldCardBorder)

            Text(
                text = "মূল ফিচার ও টুলস",
                style = MaterialTheme.typography.labelLarge,
                color = EmeraldSoftText
            )

            MenuRowItem(
                icon = Icons.Rounded.NotificationsActive,
                title = "মেসেঞ্জার, ইমু ও ২৪ ঘণ্টা নজরদারি",
                subtitle = "কে নক বা বাংলা ভয়েস দিয়েছে তা দেখুন ও ২৪ ঘণ্টা মাইক চালু রাখুন",
                tint = EmeraldBright,
                testTag = "menu_item_notifications",
                onClick = { onNavigateScreen(TuniScreen.NOTIFICATIONS) }
            )
            MenuRowItem(
                icon = Icons.Rounded.Visibility,
                title = "বার্তা, স্ক্রিনশট ও ভয়েস পড়া",
                subtitle = "ইমো, মেসেঞ্জার বা হোয়াটসঅ্যাপ বার্তা পড়ে উত্তর তৈরি করুন",
                tint = AmberGold,
                testTag = "menu_item_message_reader",
                onClick = onOpenMessageReader
            )
            MenuRowItem(
                icon = Icons.Rounded.CameraAlt,
                title = "টুনির চোখ (ক্যামেরা ভিশন)",
                subtitle = "পোশাক বা পণ্যের সামনে ধরলে নাম ও দাম বলবে",
                tint = EmeraldBright,
                testTag = "menu_item_camera",
                onClick = onOpenCamera
            )
            MenuRowItem(
                icon = Icons.Rounded.PhoneInTalk,
                title = "স্মার্ট কল অ্যাসিস্ট্যান্ট ও টেস্ট",
                subtitle = "আসল ইনকামিং কল রিসিভ, স্পিকারে কথা বলা ও টেস্ট করুন",
                tint = Color(0xFF38BDF8),
                testTag = "menu_item_call_receiver",
                onClick = { onNavigateScreen(TuniScreen.CALL_RECEIVER) }
            )
            MenuRowItem(
                icon = Icons.Rounded.Lock,
                title = "অ্যাপ লক করুন (ভল্ট)",
                subtitle = "পাসওয়ার্ড ছাড়া কেউ টুনি খুলতে পারবে না",
                tint = AmberGold,
                testTag = "menu_item_lock",
                onClick = onLockAppNow
            )
            MenuRowItem(
                icon = Icons.Rounded.Contacts,
                title = "ফোনবুক ও প্রিয় নম্বর",
                subtitle = "আম্মু, আব্বু ও বন্ধুদের নম্বর যোগ বা সম্পাদনা করুন",
                tint = EmeraldBright,
                testTag = "menu_item_contacts",
                onClick = { onNavigateScreen(TuniScreen.CONTACTS) }
            )

            // Floating Bubble Switch Row
            Surface(
                color = EmeraldSurfaceHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, EmeraldCardBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ভাসমান টুনি বাবল", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "অ্যাপের ভেতরে যেকোনো জায়গায় টুনির বাবল রাখুন",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSoftText
                        )
                    }
                    Switch(
                        checked = floatingMode,
                        onCheckedChange = { onToggleFloatingMode() },
                        modifier = Modifier.testTag("menu_floating_bubble_switch")
                    )
                }
            }

            MenuRowItem(
                icon = Icons.Rounded.History,
                title = "কথা ও নোটের ইতিহাস",
                subtitle = "পূর্বের সব কথোপকথন এবং সেভ করা নোট দেখুন",
                tint = EmeraldSoftText,
                testTag = "menu_item_history",
                onClick = { onNavigateScreen(TuniScreen.HISTORY) }
            )
            MenuRowItem(
                icon = Icons.Rounded.Settings,
                title = "সেটিংস ও কণ্ঠস্বর",
                subtitle = "ওয়েক ওয়ার্ড, কণ্ঠের সুর ও নিরাপত্তা পরিবর্তন করুন",
                tint = EmeraldSoftText,
                testTag = "menu_item_settings",
                onClick = { onNavigateScreen(TuniScreen.SETTINGS) }
            )
            MenuRowItem(
                icon = Icons.Rounded.Security,
                title = "গোপনীয়তা ও নিরাপত্তা সুরক্ষা",
                subtitle = "গ্যালারি, ব্যাংক ও জিমেইল ১০০% লকড গ্যারান্টি",
                tint = EmeraldBright,
                testTag = "menu_item_privacy",
                onClick = onOpenPrivacyDialog
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    tint: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = EmeraldSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, EmeraldCardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MenuRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.titleSmall) },
        supportingContent = {
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EmeraldSoftText)
        },
        leadingContent = {
            Icon(icon, contentDescription = null, tint = tint)
        },
        colors = ListItemDefaults.colors(containerColor = EmeraldSurfaceHigh),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, EmeraldCardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayStoreDownloaderDialog(
    onDismiss: () -> Unit,
    onSearchApp: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val presets = listOf("WhatsApp", "imo", "Telegram", "Facebook", "TikTok", "CapCut", "Free Fire")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldSurface,
        title = { Text("প্লে স্টোর অ্যাপ ডাউনলোডার") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "যেকোনো অ্যাপের নাম লিখুন বা নিচ থেকে বেছে নিন — সরাসরি Play Store খুলে যাবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSoftText
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("অ্যাপের নাম (যেমন: WhatsApp)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playstore_dialog_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { app ->
                        FilterChip(
                            selected = query.equals(app, ignoreCase = true),
                            onClick = { query = app },
                            label = { Text(app) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSearchApp(query.ifBlank { "WhatsApp" })
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("playstore_dialog_confirm")
            ) {
                Text("Play Store খুলুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongStudioDialog(
    onDismiss: () -> Unit,
    onComposeSong: (String) -> Unit
) {
    var topic by remember { mutableStateOf("") }
    val presets = listOf(
        "বৃষ্টির দিনে ভালোবাসার গান",
        "মায়ের জন্য আবেগী গান",
        "আল্লাহর প্রশংসায় ইসলামিক গজল",
        "বন্ধুত্ব নিয়ে মজার গান"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldSurface,
        title = { Text("টুনির গান লেখার স্টুডিও") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "কোন বিষয়ের ওপর গান বা গজল লিখতে চান তা লিখুন বা বেছে নিন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSoftText
                )
                OutlinedTextField(
                    value = topic,
                    onValueChange = { topic = it },
                    label = { Text("গানের বিষয় লিখুন") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("song_studio_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { p ->
                        FilledTonalButton(
                            onClick = { topic = p },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(p, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = topic.ifBlank { "ভালোবাসার বাংলা গান" }
                    onComposeSong("গান লেখো: $chosen")
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("song_studio_confirm")
            ) {
                Text("গান তৈরি করো")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@Composable
fun PrivacyGuaranteeDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = EmeraldSurface,
        icon = { Icon(Icons.Rounded.Security, contentDescription = null, tint = EmeraldBright) },
        title = { Text("কঠোর গোপনীয়তা ও নিরাপত্তা") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("১. টুনি আপনার ফোনের ছবির গ্যালারি, ভিডিও, জিমেইল, বিকাশ-নগদ-ব্যাংকিং এবং সিস্টেম সেটিংসে কখনোই প্রবেশ করে না।")
                Text("২. আপনার গোপন অ্যাপ লক পাসওয়ার্ড টুনি কখনোই মুখে উচ্চারণ করে বলে না।")
                Text("৩. ফটো বা ভয়েস নোট কেবল আপনি নিজে পিকার দিয়ে বেছে নিলেই বিশ্লেষণ করা হয়।")
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("বুঝেছি")
            }
        }
    )
}
