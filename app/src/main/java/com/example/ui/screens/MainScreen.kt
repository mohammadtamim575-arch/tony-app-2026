package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.ActionPayload
import com.example.data.model.ActionType
import com.example.data.model.AssistantState
import com.example.data.model.RealCallPhase
import com.example.domain.DeviceActionController
import com.example.ui.TuniUiState
import com.example.ui.components.AiNoticeBanner
import com.example.ui.components.TuniAvatar
import com.example.ui.components.VoiceWaveform
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanThinking
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldCardBorder
import com.example.ui.theme.EmeraldDeepBg
import com.example.ui.theme.EmeraldGlass
import com.example.ui.theme.EmeraldMutedText
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.EmeraldSoftText
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldSurfaceHigh
import com.example.ui.theme.EmeraldVoid
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSurface

@Composable
fun MainScreen(
    uiState: TuniUiState,
    onAutoStartListening: () -> Unit,
    onToggleMic: () -> Unit,
    onStopSpeech: () -> Unit,
    onTogglePause: () -> Unit,
    onLockClick: () -> Unit,
    onMenuClick: () -> Unit,
    onCancelTimer: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onExecuteAction: (ActionPayload) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showKeyboardInput by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleMic()
        }
    }

    fun requestMicAndToggle() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onToggleMic()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Automatically start hands-free listening if permission is already granted
    LaunchedEffect(uiState.isAppLocked) {
        if (!uiState.isAppLocked) {
            onAutoStartListening()
        }
    }

    LaunchedEffect(uiState.statusNotice) {
        val notice = uiState.statusNotice
        if (!notice.isNullOrBlank()) {
            snackbarHostState.showSnackbar(notice)
            onDismissNotice()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(EmeraldDeepBg),
        containerColor = EmeraldDeepBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            PureVoiceTopBar(
                pinEnabled = uiState.settings.pinLockEnabled,
                isAlwaysOnRunning = uiState.isAlwaysOnRunning,
                useCloudAi = uiState.settings.useCloudAi,
                onLockClick = onLockClick,
                onMenuClick = onMenuClick
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(EmeraldVoid, EmeraldDeepBg, EmeraldSurface)
                    )
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            // Atmospheric Luxury Aurora Field
            AmbientAuroraBackdrop(assistantState = uiState.assistantState)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .widthIn(max = 580.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Show compact real incoming call bar ONLY when a real phone call is ringing or active
                if (uiState.realCallPhase != RealCallPhase.IDLE) {
                    Surface(
                        color = if (uiState.realCallPhase == RealCallPhase.RINGING) AmberContainer else EmeraldSurfaceHigh,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .border(
                                1.dp,
                                if (uiState.realCallPhase == RealCallPhase.RINGING) AmberBorder else EmeraldPrimary,
                                RoundedCornerShape(18.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (uiState.realCallPhase == RealCallPhase.RINGING) {
                                    "📞 কল আসছে: ${uiState.realIncomingCaller}"
                                } else {
                                    "🟢 কল চলছে: ${uiState.realIncomingCaller}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (uiState.realCallPhase == RealCallPhase.RINGING) AmberGold else EmeraldBright,
                                modifier = Modifier.weight(1f)
                            )
                            if (uiState.realCallPhase == RealCallPhase.RINGING) {
                                FilledTonalButton(
                                    onClick = { onSubmitTextCommand("ফোন ধরো") },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("টুনি ধরুক", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Only show countdown chip when a timer is actively running
                if (uiState.activeTimerSecondsLeft > 0) {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, AmberBorder, RoundedCornerShape(50))
                            .clickable(onClick = onCancelTimer)
                            .testTag("active_timer_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = "টাইমার: ${DeviceActionController.enToBnDigits(uiState.activeTimerSecondsLeft.toString())} সেকেন্ড",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberGold
                            )
                            Icon(Icons.Rounded.Close, contentDescription = "বাতিল", tint = AmberGold, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Subtle single pill ONLY when Messenger / Imo / WhatsApp knock has arrived
                val latestKnock = uiState.capturedNotifications.firstOrNull()
                if (latestKnock != null && uiState.realCallPhase == RealCallPhase.IDLE) {
                    Surface(
                        color = EmeraldGlass,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .border(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(AmberGold.copy(alpha = 0.65f), EmeraldPrimary.copy(alpha = 0.65f))
                                ),
                                RoundedCornerShape(50)
                            )
                            .clickable { onSubmitTextCommand("কে নক দিয়েছে") }
                            .testTag("latest_knock_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkChatUnread,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${latestKnock.appName}: ${latestKnock.sender}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldSoftText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Pure Centerpiece Stage: Luminous Tuni Aura + Waveform + Frosted Glass Live Dialogue
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    TuniAvatar(
                        state = uiState.assistantState,
                        onClick = {
                            if (uiState.assistantState == AssistantState.SPEAKING) {
                                onStopSpeech()
                            } else {
                                requestMicAndToggle()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    VoiceWaveform(
                        state = uiState.assistantState,
                        modifier = Modifier.padding(horizontal = 36.dp)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Frosted Glass Dialogue Capsule
                    Surface(
                        color = EmeraldGlass,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        EmeraldCardBorder,
                                        AmberGold.copy(alpha = 0.35f),
                                        EmeraldPrimary.copy(alpha = 0.4f)
                                    )
                                ),
                                shape = RoundedCornerShape(24.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (uiState.currentTranscript.isNotBlank()) {
                                Text(
                                    text = "“${uiState.currentTranscript}”",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = EmeraldMutedText.copy(alpha = 0.88f),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            Text(
                                text = uiState.lastResponseText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("tuni_live_response_text")
                            )
                        }
                    }

                    if (uiState.lastResponseIsAiPlaceholder) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AiNoticeBanner()
                    }

                    // Single subtle pill ONLY if an actionable link/app can be re-opened
                    val action = uiState.lastAction
                    if (action != null && (action.targetUrl != null || action.type == ActionType.CAMERA || action.type == ActionType.READER)) {
                        Spacer(modifier = Modifier.height(14.dp))
                        FilledTonalButton(
                            onClick = { onExecuteAction(action) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = EmeraldSurfaceHigh,
                                contentColor = EmeraldBright
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.dp, EmeraldCardBorder, RoundedCornerShape(50))
                                .testTag("execute_action_button")
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = action.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // Expandable Text Input (only shown if user taps Keyboard icon)
                AnimatedVisibility(visible = showKeyboardInput) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = typedText,
                            onValueChange = { typedText = it },
                            placeholder = {
                                Text(
                                    text = "এখানে লিখে বলুন... (যেমন: আম্মুকে কল দাও)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldPrimary,
                                unfocusedBorderColor = EmeraldCardBorder,
                                focusedContainerColor = EmeraldSurface,
                                unfocusedContainerColor = EmeraldSurface
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (typedText.isNotBlank()) {
                                        onSubmitTextCommand(typedText)
                                        typedText = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("command_text_input")
                        )

                        Button(
                            onClick = {
                                if (typedText.isNotBlank()) {
                                    onSubmitTextCommand(typedText)
                                    typedText = ""
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("send_text_command_button"),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "কমান্ড পাঠান"
                            )
                        }
                    }
                }

                // Minimalist Voice-First Dock: Keyboard | Glowing Voice Orb | Sleep/Mute
                VoiceFirstBottomDock(
                    assistantState = uiState.assistantState,
                    isMicActive = uiState.isMicActive,
                    isPaused = uiState.isPaused,
                    showKeyboard = showKeyboardInput,
                    onToggleKeyboard = { showKeyboardInput = !showKeyboardInput },
                    onOrbClick = {
                        if (uiState.assistantState == AssistantState.SPEAKING) {
                            onStopSpeech()
                        } else {
                            requestMicAndToggle()
                        }
                    },
                    onTogglePause = onTogglePause
                )

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun AmbientAuroraBackdrop(assistantState: AssistantState) {
    val auroraColor = when (assistantState) {
        AssistantState.SPEAKING -> AmberGold
        AssistantState.THINKING -> CyanThinking
        AssistantState.LISTENING -> EmeraldBright
        else -> EmeraldPrimary
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    auroraColor.copy(alpha = 0.16f),
                    EmeraldPrimary.copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.5f, size.height * 0.34f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.5f, size.height * 0.34f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AmberGold.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.85f, size.height * 0.82f),
                radius = size.width * 0.55f
            ),
            radius = size.width * 0.55f,
            center = Offset(size.width * 0.85f, size.height * 0.82f)
        )
    }
}

@Composable
private fun PureVoiceTopBar(
    pinEnabled: Boolean,
    isAlwaysOnRunning: Boolean,
    useCloudAi: Boolean,
    onLockClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val statusText = buildString {
        if (isAlwaysOnRunning) append("● ২৪ ঘণ্টা সক্রিয়") else append("কথা বলো, আমি শুনছি")
        append(if (useCloudAi) " • জেমিনি যুক্ত" else " • নিজস্ব ইঞ্জিন")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.tuni_avatar),
                contentDescription = "টুনি",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(listOf(EmeraldBright, AmberGold)),
                        shape = CircleShape
                    )
            )
            Column {
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAlwaysOnRunning) AmberGold else EmeraldMutedText
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onLockClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (pinEnabled) AmberContainer else EmeraldSurfaceHigh.copy(alpha = 0.78f))
                    .border(1.dp, if (pinEnabled) AmberBorder else EmeraldCardBorder, CircleShape)
                    .testTag("header_lock_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = stringResource(R.string.lock_button),
                    tint = if (pinEnabled) AmberGold else EmeraldSoftText
                )
            }

            IconButton(
                onClick = onMenuClick,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(EmeraldSurfaceHigh.copy(alpha = 0.78f))
                    .border(1.dp, EmeraldCardBorder, CircleShape)
                    .testTag("header_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.menu_button),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun VoiceFirstBottomDock(
    assistantState: AssistantState,
    isMicActive: Boolean,
    isPaused: Boolean,
    showKeyboard: Boolean,
    onToggleKeyboard: () -> Unit,
    onOrbClick: () -> Unit,
    onTogglePause: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "orb_pulse")
    val orbScale by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isMicActive || assistantState == AssistantState.SPEAKING) 1.09f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )

    val isSpeaking = assistantState == AssistantState.SPEAKING
    val orbBrush = when {
        isSpeaking -> Brush.radialGradient(listOf(RoseAlert.copy(alpha = 0.9f), RoseSurface))
        isMicActive -> Brush.radialGradient(listOf(EmeraldBright, EmeraldPrimary))
        else -> Brush.radialGradient(listOf(EmeraldPrimary, Color(0xFF065F46)))
    }
    val orbRingColor = when {
        isSpeaking -> RoseAlert
        isMicActive -> AmberGold
        else -> EmeraldBright
    }
    val orbIconColor = when {
        isSpeaking -> Color.White
        isMicActive -> EmeraldVoid
        else -> Color.White
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Subtle Keyboard toggle
        IconButton(
            onClick = onToggleKeyboard,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (showKeyboard) EmeraldPrimary.copy(alpha = 0.25f) else EmeraldSurfaceHigh.copy(alpha = 0.85f))
                .border(1.dp, EmeraldCardBorder, CircleShape)
                .testTag("keyboard_toggle_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Keyboard,
                contentDescription = stringResource(R.string.keyboard_btn),
                tint = if (showKeyboard) EmeraldBright else EmeraldSoftText
            )
        }

        // Center Luminous Gradient Voice Orb
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(92.dp)
                .scale(orbScale)
                .clip(CircleShape)
                .background(orbRingColor.copy(alpha = 0.20f))
                .padding(7.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(orbBrush)
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(orbRingColor.copy(alpha = 0.9f), AmberGold.copy(alpha = 0.65f))
                        ),
                        shape = CircleShape
                    )
                    .clickable(onClick = onOrbClick)
                    .testTag("primary_mic_button")
            ) {
                Icon(
                    imageVector = when {
                        isSpeaking -> Icons.Rounded.Stop
                        isMicActive -> Icons.Rounded.Mic
                        else -> Icons.Rounded.MicOff
                    },
                    contentDescription = stringResource(
                        when {
                            isSpeaking -> R.string.stop_speech_btn
                            isMicActive -> R.string.listening_label
                            else -> R.string.mic_btn
                        }
                    ),
                    tint = orbIconColor,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        // Subtle Sleep / Wake Toggle
        IconButton(
            onClick = onTogglePause,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (isPaused) AmberContainer else EmeraldSurfaceHigh.copy(alpha = 0.85f))
                .border(1.dp, if (isPaused) AmberBorder else EmeraldCardBorder, CircleShape)
                .testTag("header_pause_button")
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.NotificationsOff else Icons.Rounded.Mic,
                contentDescription = if (isPaused) stringResource(R.string.wake_tuni) else stringResource(R.string.listening_mute),
                tint = if (isPaused) AmberGold else EmeraldSoftText
            )
        }
    }
}
