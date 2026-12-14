package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.call.CallAssistantManager
import com.example.data.model.CallExchange
import com.example.data.model.CallStatus
import com.example.data.model.CompanionSettings
import com.example.data.model.RealCallPhase
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberContainer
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CallReceiverScreen(
    settings: CompanionSettings,
    callAssistantManager: CallAssistantManager,
    realCallPhase: RealCallPhase,
    realIncomingCaller: String,
    hasPhoneStatePermission: Boolean,
    hasAnswerCallsPermission: Boolean,
    hasCallScreeningRole: Boolean,
    callStatus: CallStatus,
    callerName: String,
    exchanges: List<CallExchange>,
    isProcessing: Boolean,
    onRefreshCapabilities: () -> Unit,
    onUpdateSettings: ((CompanionSettings) -> CompanionSettings) -> Unit,
    onAcceptRealCall: () -> Unit,
    onEndRealCall: () -> Unit,
    onSpeakGreetingOnRealCall: () -> Unit,
    onStartSimulation: (String) -> Unit,
    onAnswerCall: () -> Unit,
    onSubmitQuestion: (String) -> Unit,
    onEndCall: () -> Unit,
    onResetSimulation: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var callerNameInput by remember { mutableStateOf("রফিক ভাই") }
    var callerQuestionInput by remember { mutableStateOf("") }

    val phonePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshCapabilities()
    }

    val screeningRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshCapabilities()
    }

    LaunchedEffect(Unit) {
        onRefreshCapabilities()
    }

    Scaffold(
        containerColor = EmeraldDeepBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("স্মার্ট কল অ্যাসিস্ট্যান্ট") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("call_receiver_back")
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
                .padding(16.dp)
                .then(
                    if (callStatus == CallStatus.IDLE || callStatus == CallStatus.RINGING) {
                        Modifier.verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Real Incoming Call Card
            if (realCallPhase != RealCallPhase.IDLE) {
                Surface(
                    color = if (realCallPhase == RealCallPhase.RINGING) AmberContainer else EmeraldSurfaceHigh,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.5.dp,
                            if (realCallPhase == RealCallPhase.RINGING) AmberBorder else EmeraldPrimary,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (realCallPhase == RealCallPhase.RINGING) {
                                "📞 আসল ইনকামিং কল আসছে: $realIncomingCaller"
                            } else {
                                "🟢 সক্রিয় কল চলছে: $realIncomingCaller"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (realCallPhase == RealCallPhase.RINGING) AmberGold else EmeraldBright
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (realCallPhase == RealCallPhase.RINGING) {
                                Button(
                                    onClick = onAcceptRealCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("real_call_accept_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("টুনি রিসিভ করুক")
                                }
                            } else {
                                Button(
                                    onClick = onSpeakGreetingOnRealCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("real_call_speak_button")
                                ) {
                                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("স্পিকারে কথা বলুন")
                                }
                            }
                            Button(
                                onClick = onEndRealCall,
                                colors = ButtonDefaults.buttonColors(containerColor = RoseSurface, contentColor = RoseAlert),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("real_call_end_button")
                            ) {
                                Icon(Icons.Rounded.CallEnd, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("কল কাটুন")
                            }
                        }
                    }
                }
            }

            // Real Call Setup & Permissions Card (collapsed during active simulator chat to give LazyColumn full space)
            if (callStatus == CallStatus.IDLE) {
                Surface(
                    color = EmeraldSurface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, EmeraldCardBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = EmeraldBright)
                            Text(
                                text = "রিয়েল সিম-কল অটো রিসিভ সেটআপ",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldBright
                            )
                        }

                        Text(
                            text = "অনুমতি দিলে আসল ফোন কল এলে টুনি কলার শনাক্ত করে রিসিভ করবে এবং স্পিকার অন করে বাংলায় কথা বলে জানাবে। (অ্যান্ড্রয়েড নিরাপত্তা ব্যবস্থায় কল রিসিভের পর স্পিকারের মাধ্যমেই মাইকে আওয়াজ যায়।)",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldSoftText
                        )

                        val permissionsReady = hasPhoneStatePermission && hasAnswerCallsPermission
                        Button(
                            onClick = {
                                phonePermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_PHONE_STATE,
                                        Manifest.permission.ANSWER_PHONE_CALLS
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (permissionsReady) EmeraldSurfaceHigh else EmeraldPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("grant_call_permissions_button")
                        ) {
                            Icon(
                                imageVector = if (permissionsReady) Icons.Rounded.CheckCircle else Icons.Rounded.Call,
                                contentDescription = null,
                                tint = if (permissionsReady) EmeraldBright else MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (permissionsReady) "১. কল রিসিভ অনুমতি সক্রিয় আছে" else "১. ফোন ও কল রিসিভ অনুমতি দিন"
                            )
                        }

                        if (callAssistantManager.isCallScreeningRoleSupported()) {
                            OutlinedButton(
                                onClick = {
                                    callAssistantManager.createCallScreeningRoleIntent()?.let { intent ->
                                        screeningRoleLauncher.launch(intent)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("grant_call_screening_role_button")
                            ) {
                                Icon(
                                    imageVector = if (hasCallScreeningRole) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (hasCallScreeningRole) EmeraldBright else AmberGold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (hasCallScreeningRole) "২. কল স্ক্রিনিং ও কলার আইডি সক্রিয়" else "২. টুনিকে কল স্ক্রিনিং রোল দিন"
                                )
                            }
                        }

                        HorizontalDivider(color = EmeraldCardBorder)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("অটো কল রিসিভ (২.৫ সেকেন্ড পর)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "ফোন বাজলে টুনি নিজেই কল ধরে নেবে",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSoftText
                                )
                            }
                            Switch(
                                checked = settings.autoAnswerCalls,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(autoAnswerCalls = enabled) }
                                },
                                modifier = Modifier.testTag("auto_answer_calls_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("রিসিভ করে স্পিকারে বাংলায় কথা বলা", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "কল ধরার সাথে সাথে স্পিকার অন করে অভিবাদন জানাবে",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSoftText
                                )
                            }
                            Switch(
                                checked = settings.autoAnswerSpeakerGreeting,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings { it.copy(autoAnswerSpeakerGreeting = enabled) }
                                },
                                modifier = Modifier.testTag("auto_speaker_greeting_switch")
                            )
                        }
                    }
                }
            }

            when (callStatus) {
                CallStatus.IDLE -> {
                    Text(
                        text = "কথোপকথন টেস্ট ও সিমুলেটর",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberGold
                    )
                    OutlinedTextField(
                        value = callerNameInput,
                        onValueChange = { callerNameInput = it },
                        label = { Text("কলারের নাম লিখুন") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_caller_name_input")
                    )
                    Button(
                        onClick = { onStartSimulation(callerNameInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("call_start_ringing_button")
                    ) {
                        Icon(Icons.Rounded.PhoneInTalk, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("ইনকামিং কল সিমুলেট করুন")
                    }
                }

                CallStatus.RINGING -> {
                    Surface(
                        color = EmeraldSurfaceHigh,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, AmberGold.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneInTalk,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(48.dp)
                            )
                            Text("ইনকামিং কল আসছে...", style = MaterialTheme.typography.titleMedium, color = AmberGold)
                            Text(callerName, style = MaterialTheme.typography.headlineMedium)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = onEndCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoseSurface, contentColor = RoseAlert),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("call_reject_button")
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("কাটুন")
                                }
                                Button(
                                    onClick = onAnswerCall,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .testTag("call_answer_tuni_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("টুনি ধরুক")
                                }
                            }
                        }
                    }
                }

                CallStatus.CONNECTED, CallStatus.ENDED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (callStatus == CallStatus.CONNECTED) "কল চলছে: $callerName" else "কল শেষ হয়েছে: $callerName",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (callStatus == CallStatus.CONNECTED) EmeraldBright else AmberGold
                        )
                        if (callStatus == CallStatus.CONNECTED) {
                            OutlinedButton(
                                onClick = onEndCall,
                                modifier = Modifier.testTag("call_end_button")
                            ) {
                                Text("কল শেষ করুন")
                            }
                        } else {
                            Button(
                                onClick = onResetSimulation,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier.testTag("call_reset_button")
                            ) {
                                Text("আবার পরীক্ষা করুন")
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(exchanges) { item ->
                            val isTuni = item.sender == "tuni"
                            Surface(
                                color = if (isTuni) EmeraldSurfaceHigh else EmeraldSurface,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, EmeraldCardBorder, RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (isTuni) "টুনি" else callerName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isTuni) EmeraldBright else AmberGold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(item.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    if (callStatus == CallStatus.CONNECTED) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onSubmitQuestion("তানভীরের বাড়ির ঠিকানা কোথায়?") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("বাড়ির ঠিকানা জিজ্ঞাসা", style = MaterialTheme.typography.labelSmall)
                            }
                            FilledTonalButton(
                                onClick = { onSubmitQuestion("তানভীর কখন ফ্রি হবেন?") },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("কখন ফ্রি হবেন?", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = callerQuestionInput,
                                onValueChange = { callerQuestionInput = it },
                                placeholder = { Text("কলারের প্রশ্ন লিখুন...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("call_question_input")
                            )
                            Button(
                                onClick = {
                                    if (callerQuestionInput.isNotBlank()) {
                                        onSubmitQuestion(callerQuestionInput)
                                        callerQuestionInput = ""
                                    }
                                },
                                enabled = !isProcessing && callerQuestionInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("call_send_question_button"),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "প্রশ্ন পাঠান")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
