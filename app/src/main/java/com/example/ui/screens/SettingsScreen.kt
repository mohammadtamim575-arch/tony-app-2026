package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.BubbleSize
import com.example.data.model.CompanionSettings
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldDeepBg
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceHigh
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: CompanionSettings,
    onUpdateSettings: ((CompanionSettings) -> CompanionSettings) -> Unit,
    onTestVoice: () -> Unit,
    onResetAllData: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var showResetConfirm by remember { mutableStateOf(false) }
    var passwordDraft by remember(settings.securityPassword) { mutableStateOf(settings.securityPassword) }

    Scaffold(
        containerColor = EmeraldDeepBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("সেটিংস ও কণ্ঠস্বর") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = EmeraldSurface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Wake word & Listening
            SettingsCard(title = "ভয়েস ও শ্রবণ নিয়ন্ত্রণ") {
                OutlinedTextField(
                    value = settings.wakeWord,
                    onValueChange = { word ->
                        onUpdateSettings { it.copy(wakeWord = word) }
                    },
                    label = { Text("ওয়েক ওয়ার্ড (যেই নামে ডাকবেন)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_wake_word_input")
                )

                SettingsToggleRow(
                    title = "সর্বদা শুনতে থাকুন (Always Listening)",
                    subtitle = "ডাকলেই টুনি সাড়া দেবে",
                    checked = settings.alwaysListening,
                    testTag = "settings_always_listening_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(alwaysListening = v) } }
                )

                SettingsToggleRow(
                    title = "স্বয়ংক্রিয়ভাবে কথা বলুন (Auto Speak)",
                    subtitle = "উত্তর মুখে পড়ে শোনাবে",
                    checked = settings.autoSpeakResponse,
                    testTag = "settings_auto_speak_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoSpeakResponse = v) } }
                )

                SettingsToggleRow(
                    title = "জেমিনি ক্লাউড এআই যুক্ত রাখুন",
                    subtitle = "বন্ধ করলে টুনি ১০০% নিজের অফলাইন বাংলা ইঞ্জিনে চলবে (শূন্য এআই খরচ); চালু করলে ভয়েস অডিও ও ক্যামেরা বিশ্লেষণ ফ্রি কোটায় করবে",
                    checked = settings.useCloudAi,
                    testTag = "settings_use_cloud_ai_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(useCloudAi = v) } }
                )
            }

            // Voice Pitch & Rate
            SettingsCard(title = "টুনির মিষ্টি কণ্ঠস্বর") {
                Text(
                    text = "কণ্ঠের তীক্ষ্ণতা (Pitch): ${String.format("%.2f", settings.voicePitch)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText
                )
                Slider(
                    value = settings.voicePitch,
                    onValueChange = { p -> onUpdateSettings { it.copy(voicePitch = p) } },
                    valueRange = 1.0f..1.7f,
                    modifier = Modifier.testTag("settings_pitch_slider")
                )

                Text(
                    text = "কথার গতি (Speed): ${String.format("%.2f", settings.voiceRate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText
                )
                Slider(
                    value = settings.voiceRate,
                    onValueChange = { r -> onUpdateSettings { it.copy(voiceRate = r) } },
                    valueRange = 0.75f..1.3f,
                    modifier = Modifier.testTag("settings_rate_slider")
                )

                Button(
                    onClick = onTestVoice,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_test_voice_button")
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("টুনির কণ্ঠ টেস্ট করুন")
                }
            }

            // Floating Bubble & Feedback
            SettingsCard(title = "ভাসমান বাবল ও অনুভূতি") {
                SettingsToggleRow(
                    title = "ভাসমান বাবল চালু করুন",
                    subtitle = "অ্যাপের ওপরে ভাসমান টুনি আইকন দেখাবে",
                    checked = settings.floatingMode,
                    testTag = "settings_floating_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(floatingMode = v) } }
                )

                Text(
                    text = "বাবলের আকার",
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldSoftText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleSize.entries.forEach { size ->
                        FilterChip(
                            selected = settings.bubbleSize == size,
                            onClick = { onUpdateSettings { it.copy(bubbleSize = size) } },
                            label = { Text(size.name) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SettingsToggleRow(
                    title = "সাউন্ড ইফেক্ট",
                    subtitle = "ওয়েক ও সাকসেস টোন বাজাবে",
                    checked = settings.soundEffects,
                    testTag = "settings_sound_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(soundEffects = v) } }
                )

                SettingsToggleRow(
                    title = "ভাইব্রেশন ফিডব্যাক",
                    subtitle = "ডাকে সাড়া দিলে হালকা ভাইব্রেট করবে",
                    checked = settings.hapticFeedback,
                    testTag = "settings_haptic_switch",
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hapticFeedback = v) } }
                )
            }

            // Security Lock Vault
            SettingsCard(title = "গোপন পাসওয়ার্ড ভল্ট") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = AmberGold)
                    Text(
                        text = "টুনি কখনো মুখে পাসওয়ার্ড বলে না।",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGold
                    )
                }

                SettingsToggleRow(
                    title = "অ্যাপ লক সক্রিয় রাখুন",
                    subtitle = "অ্যাপ খোলার সময় পাসওয়ার্ড চাইবে",
                    checked = settings.pinLockEnabled,
                    testTag = "settings_pin_lock_switch",
                    onCheckedChange = { enabled ->
                        if (enabled && passwordDraft.length < 4) {
                            // Keep draft editable so user saves >=4 chars
                            onUpdateSettings { it.copy(pinLockEnabled = false) }
                        } else {
                            onUpdateSettings {
                                it.copy(
                                    pinLockEnabled = enabled,
                                    securityPassword = passwordDraft.trim()
                                )
                            }
                        }
                    }
                )

                OutlinedTextField(
                    value = passwordDraft,
                    onValueChange = { passwordDraft = it },
                    label = { Text("গোপন পাসওয়ার্ড / পিন (কমপক্ষে ৪ অক্ষর)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_password_input")
                )

                Button(
                    onClick = {
                        if (passwordDraft.trim().length >= 4) {
                            onUpdateSettings {
                                it.copy(
                                    pinLockEnabled = true,
                                    securityPassword = passwordDraft.trim()
                                )
                            }
                        }
                    },
                    enabled = passwordDraft.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("settings_save_password_button")
                ) {
                    Text("নতুন পাসওয়ার্ড সংরক্ষণ করুন")
                }
            }

            // Reset Data
            OutlinedButton(
                onClick = { showResetConfirm = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseAlert),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_reset_all_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("সব ডেটা ও সেটিংস রিসেট করুন")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = EmeraldSurfaceHigh,
            title = { Text("সব ডেটা মুছে ফেলবেন?") },
            text = { Text("কথোপকথন, নোট, কাস্টম কন্টাক্ট ও পাসওয়ার্ড রিসেট হয়ে ডিফল্ট অবস্থায় ফিরে যাবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseSurface, contentColor = RoseAlert),
                    modifier = Modifier.testTag("settings_reset_confirm_button")
                ) {
                    Text("হ্যাঁ, রিসেট করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("বাতিল") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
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
            Text(title, style = MaterialTheme.typography.titleMedium, color = EmeraldBright)
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = EmeraldSoftText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
