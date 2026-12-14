package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AnalyzedMessageResult
import com.example.data.model.SharedMediaPayload
import com.example.domain.DeviceActionController
import com.example.ui.components.AiNoticeBanner
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldDeepBg
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceHigh

@Composable
fun MessageReaderModal(
    sharedPayload: SharedMediaPayload?,
    isAnalyzing: Boolean,
    result: AnalyzedMessageResult?,
    deviceActions: DeviceActionController,
    onAnalyze: (mode: String, text: String?, imageUri: Uri?, audioUri: Uri?, replyIdea: String?) -> Unit,
    onClearResult: () -> Unit,
    onClearSharedPayload: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0=text, 1=image, 2=audio
    var pastedText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var selectedAudioLabel by remember { mutableStateOf<String?>(null) }
    var replyIdea by remember { mutableStateOf("") }
    var editableReply by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            onClearResult()
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedAudioUri = uri
            selectedAudioLabel = uri.lastPathSegment ?: "অডিও ভয়েস নোট"
            onClearResult()
        }
    }

    LaunchedEffect(sharedPayload) {
        when (sharedPayload) {
            is SharedMediaPayload.Text -> {
                selectedTab = 0
                pastedText = sharedPayload.text
                onClearSharedPayload()
            }
            is SharedMediaPayload.Image -> {
                selectedTab = 1
                selectedImageUri = Uri.parse(sharedPayload.uriString)
                onClearSharedPayload()
            }
            is SharedMediaPayload.Audio -> {
                selectedTab = 2
                selectedAudioUri = Uri.parse(sharedPayload.uriString)
                selectedAudioLabel = sharedPayload.fileName ?: "শেয়ার করা অডিও"
                onClearSharedPayload()
            }
            null -> Unit
        }
    }

    LaunchedEffect(result) {
        if (result != null) {
            editableReply = result.suggestedReply
        }
    }

    Scaffold(
        containerColor = EmeraldDeepBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = AmberGold
                    )
                    Column {
                        Text("বার্তা, স্ক্রিনশট ও ভয়েস পড়া", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "যেকোনো বার্তা সহজ বাংলায় পড়ে ও উত্তর লিখে দেব",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSoftText
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(EmeraldSurfaceHigh)
                        .testTag("message_reader_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন")
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = EmeraldSurface,
                contentColor = EmeraldBright
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("মেসেজ পেস্ট") },
                    modifier = Modifier.testTag("reader_tab_text")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("স্ক্রিনশট") },
                    modifier = Modifier.testTag("reader_tab_image")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("ভয়েস নোট") },
                    modifier = Modifier.testTag("reader_tab_audio")
                )
            }

            when (selectedTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (clip.isNotBlank()) pastedText = clip
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("paste_clipboard_button")
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ক্লিপবোর্ড থেকে পেস্ট")
                            }
                        }
                        OutlinedTextField(
                            value = pastedText,
                            onValueChange = { pastedText = it },
                            label = { Text("ইমো, মেসেঞ্জার বা হোয়াটসঅ্যাপ মেসেজ লিখুন/পেস্ট করুন") },
                            minLines = 4,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reader_text_input")
                        )
                    }
                }
                1 -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSurfaceHigh),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("pick_screenshot_button")
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = EmeraldBright)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("গ্যালারি থেকে স্ক্রিনশট বেছে নিন")
                        }

                        if (selectedImageUri != null) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "নির্বাচিত স্ক্রিনশট",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, EmeraldCardBorder, RoundedCornerShape(16.dp))
                            )
                        }
                    }
                }
                2 -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldSurfaceHigh),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("pick_audio_button")
                        ) {
                            Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = AmberGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ভয়েস নোট অডিও ফাইল দিন")
                        }

                        if (selectedAudioLabel != null) {
                            Surface(
                                color = EmeraldSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "নির্বাচিত ফাইল: $selectedAudioLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldSoftText,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = replyIdea,
                onValueChange = { replyIdea = it },
                label = { Text("উত্তর কী লিখবেন? (ঐচ্ছিক, যেমন: পরে কল দেব)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reader_reply_idea_input")
            )

            val canAnalyze = when (selectedTab) {
                0 -> pastedText.isNotBlank()
                1 -> selectedImageUri != null
                else -> selectedAudioUri != null
            }

            Button(
                onClick = {
                    when (selectedTab) {
                        0 -> onAnalyze("text", pastedText, null, null, replyIdea)
                        1 -> onAnalyze("image", null, selectedImageUri, null, replyIdea)
                        else -> onAnalyze("audio", null, null, selectedAudioUri, replyIdea)
                    }
                },
                enabled = canAnalyze && !isAnalyzing,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("reader_analyze_button")
            ) {
                if (isAnalyzing) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("টুনি পড়ে শোনাও ও উত্তর লেখো")
            }

            if (result != null) {
                Surface(
                    color = EmeraldSurface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldCardBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "প্রেরক: ${result.sender}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberGold
                        )
                        Text(
                            text = result.summary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (result.isPlaceholder) {
                            AiNoticeBanner()
                        }

                        OutlinedTextField(
                            value = editableReply,
                            onValueChange = { editableReply = it },
                            label = { Text("প্রস্তাবিত উত্তর (সম্পাদনাযোগ্য)") },
                            minLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reader_suggested_reply_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { deviceActions.copyToClipboard(editableReply) },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_copy_reply_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("কপি")
                            }
                            FilledTonalButton(
                                onClick = {
                                    deviceActions.sendWhatsApp(message = editableReply)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_send_whatsapp_button")
                            ) {
                                Text("WhatsApp")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    deviceActions.copyToClipboard(editableReply)
                                    deviceActions.openMessenger()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_send_messenger_button")
                            ) {
                                Text("Messenger")
                            }
                            OutlinedButton(
                                onClick = {
                                    deviceActions.copyToClipboard(editableReply)
                                    deviceActions.openImo()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_send_imo_button")
                            ) {
                                Text("Imo")
                            }
                            OutlinedButton(
                                onClick = {
                                    deviceActions.sendTelegram(editableReply)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("reader_send_telegram_button")
                            ) {
                                Text("Telegram")
                            }
                        }
                    }
                }
            }
        }
    }
}
