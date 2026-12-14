package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEffects
import com.example.audio.TuniSpeechSynthesizer
import com.example.audio.TuniVoiceListener
import com.example.call.CallAssistantBus
import com.example.call.CallAssistantManager
import com.example.data.ai.AiRepository
import com.example.data.ai.AiTextResponse
import com.example.data.ai.GeminiAiRepository
import com.example.data.local.SettingsDataStore
import com.example.data.local.TuniDatabase
import com.example.data.model.ActionPayload
import com.example.data.model.ActionType
import com.example.data.model.AnalyzedMessageResult
import com.example.data.model.AssistantState
import com.example.data.model.CallExchange
import com.example.data.model.CallStatus
import com.example.data.model.ChatMessage
import com.example.data.model.CompanionSettings
import com.example.data.model.Contact
import com.example.data.model.NoteItem
import com.example.data.model.RealCallPhase
import com.example.data.model.SharedMediaPayload
import com.example.data.repository.TuniRepository
import com.example.domain.BengaliNlpEngine
import com.example.domain.DeviceActionController
import com.example.notifications.CapturedMessageNotification
import com.example.notifications.MessageNotificationBus
import com.example.notifications.TuniNotificationListenerService
import com.example.service.TuniAlwaysOnBus
import com.example.service.TuniAlwaysOnService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class TuniScreen {
    MAIN,
    CONTACTS,
    HISTORY,
    SETTINGS,
    CALL_RECEIVER,
    NOTIFICATIONS
}

data class TuniUiState(
    val assistantState: AssistantState = AssistantState.IDLE,
    val settings: CompanionSettings = CompanionSettings(),
    val contacts: List<Contact> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val currentTranscript: String = "",
    val lastResponseText: String = "আসসালামু আলাইকুম আমার প্রিয় তানভীর! আমি তোমার টুনি। বলো, তোমার জন্য কী করব?",
    val lastResponseIsAiPlaceholder: Boolean = false,
    val lastAction: ActionPayload? = null,
    val isMicActive: Boolean = false,
    val isPaused: Boolean = false,
    val isRecordingAudio: Boolean = false,
    val recordingSeconds: Int = 0,
    val isTranscribingAudio: Boolean = false,
    val isAppLocked: Boolean = false,
    val showPinSetupModal: Boolean = false,
    val pinErrorMessage: String? = null,
    val sharedMediaPayload: SharedMediaPayload? = null,
    val statusNotice: String? = null,
    val currentScreen: TuniScreen = TuniScreen.MAIN,
    val showMenuSheet: Boolean = false,
    val showCameraModal: Boolean = false,
    val showMessageReaderModal: Boolean = false,
    val showPlayStoreDialog: Boolean = false,
    val showSongStudioDialog: Boolean = false,
    val showPrivacyDialog: Boolean = false,
    val cameraResult: AiTextResponse? = null,
    val isCameraAnalyzing: Boolean = false,
    val messageReaderResult: AnalyzedMessageResult? = null,
    val isMessageAnalyzing: Boolean = false,
    val callStatus: CallStatus = CallStatus.IDLE,
    val callExchanges: List<CallExchange> = emptyList(),
    val callerName: String = "অচেনা কলার",
    val isCallProcessing: Boolean = false,
    // Live device telemetry & controls
    val isTorchOn: Boolean = false,
    val batteryLevel: Int = 100,
    val isBatteryCharging: Boolean = false,
    val mediaVolumePercent: Int = 60,
    val activeTimerSecondsLeft: Int = 0,
    val activeTimerLabel: String = "",
    // Real Incoming Call Assistant State
    val realCallPhase: RealCallPhase = RealCallPhase.IDLE,
    val realIncomingCaller: String = "",
    val hasPhoneStatePermission: Boolean = false,
    val hasAnswerCallsPermission: Boolean = false,
    val hasCallScreeningRole: Boolean = false,
    // 24/7 Watch & Messenger/Imo Notification State
    val isAlwaysOnRunning: Boolean = false,
    val isNotificationAccessEnabled: Boolean = false,
    val capturedNotifications: List<CapturedMessageNotification> = emptyList()
)

class TuniViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = TuniRepository(
        dao = TuniDatabase.getInstance(appContext).tuniDao(),
        settingsStore = SettingsDataStore(appContext)
    )
    val deviceActions = DeviceActionController(appContext)
    val callAssistantManager = CallAssistantManager(appContext)
    private val aiRepository: AiRepository = GeminiAiRepository(
        context = appContext,
        useCloudAiProvider = { _uiState.value.settings.useCloudAi }
    )
    private val nlpEngine = BengaliNlpEngine(deviceActions, aiRepository)
    private val speechSynthesizer = TuniSpeechSynthesizer(appContext)

    private val _uiState = MutableStateFlow(TuniUiState())
    val uiState: StateFlow<TuniUiState> = _uiState.asStateFlow()

    private val voiceListener: TuniVoiceListener
    private var mediaRecorder: MediaRecorder? = null
    private var recordedAudioFile: File? = null
    private var recordingTimerJob: Job? = null
    private var reminderJob: Job? = null
    private var autoAnswerJob: Job? = null
    private var pendingSpeakerGreetingOnOffhook = false
    private var speakerActivatedByTuni = false
    private var initialLockEvaluated = false

    private val callListener = object : CallAssistantManager.Listener {
        override fun onCallPhaseChanged(phase: RealCallPhase, incomingNumber: String) {
            handleRealCallPhase(phase, incomingNumber)
        }
    }

    init {
        voiceListener = TuniVoiceListener(
            context = appContext,
            callbacks = object : TuniVoiceListener.Callbacks {
                override fun onWakeWord() {
                    val s = _uiState.value.settings
                    if (s.soundEffects) AudioEffects.playWakeChime()
                    if (s.hapticFeedback) deviceActions.vibrateShort()
                    _uiState.update {
                        it.copy(
                            isPaused = false,
                            assistantState = AssistantState.LISTENING,
                            statusNotice = null
                        )
                    }
                }

                override fun onTranscript(transcript: String, isFinal: Boolean) {
                    _uiState.update { it.copy(currentTranscript = transcript) }
                    if (isFinal) {
                        handleUserCommand(transcript)
                    }
                }

                override fun onListeningChange(isListening: Boolean) {
                    _uiState.update { state ->
                        val nextState = when {
                            state.assistantState == AssistantState.SPEAKING -> AssistantState.SPEAKING
                            state.assistantState == AssistantState.THINKING -> AssistantState.THINKING
                            state.isPaused -> AssistantState.SLEEPING
                            isListening -> AssistantState.LISTENING
                            else -> AssistantState.IDLE
                        }
                        state.copy(isMicActive = isListening, assistantState = nextState)
                    }
                }

                override fun onError(message: String) {
                    _uiState.update { it.copy(statusNotice = message, isMicActive = false) }
                }
            }
        )

        refreshDeviceTelemetry()
        refreshCallCapabilities()
        refreshWatchCapabilities()

        viewModelScope.launch {
            MessageNotificationBus.notifications.collectLatest { list ->
                _uiState.update { it.copy(capturedNotifications = list) }
            }
        }

        viewModelScope.launch {
            TuniAlwaysOnBus.isRunning.collectLatest { running ->
                _uiState.update { it.copy(isAlwaysOnRunning = running) }
            }
        }

        viewModelScope.launch {
            TuniAlwaysOnBus.stopRequested.collect {
                repository.updateSettings { it.copy(alwaysOnServiceEnabled = false) }
            }
        }

        viewModelScope.launch {
            MessageNotificationBus.incomingEvents.collect { item ->
                val current = _uiState.value
                if (!current.settings.announceNotifications || current.isAppLocked || current.realCallPhase != RealCallPhase.IDLE) {
                    return@collect
                }
                val announcement = if (item.isVoiceMessage) {
                    "${item.appName}-এ ${item.sender} একটি বাংলা ভয়েস মেসেজ পাঠিয়েছেন। শুনতে ও উত্তর দিতে নোটিফিকেশন ইনবক্স বা বার্তা পাঠক খুলুন।"
                } else {
                    "${item.appName}-এ ${item.sender} নক দিয়েছেন: ${item.text}"
                }
                _uiState.update {
                    it.copy(
                        lastResponseText = announcement,
                        statusNotice = "${item.appName}: ${item.sender}"
                    )
                }
                if (current.settings.autoSpeakResponse) {
                    speakText(announcement)
                }
            }
        }

        viewModelScope.launch {
            CallAssistantBus.screenedNumber.collectLatest { number ->
                if (number.isNotBlank()) {
                    _uiState.update { it.copy(realIncomingCaller = resolveCallerLabel(number)) }
                }
            }
        }

        viewModelScope.launch {
            repository.ensureSeeded()
            val firstSettings = repository.settingsFlow.first()
            if (!initialLockEvaluated) {
                initialLockEvaluated = true
                if (firstSettings.pinLockEnabled && firstSettings.securityPassword.isNotEmpty()) {
                    _uiState.update { it.copy(isAppLocked = true) }
                }
            }
        }

        viewModelScope.launch {
            repository.settingsFlow.collectLatest { settings ->
                voiceListener.setWakeWord(settings.wakeWord)
                _uiState.update { it.copy(settings = settings) }
            }
        }

        viewModelScope.launch {
            repository.contactsFlow.collectLatest { contacts ->
                _uiState.update { it.copy(contacts = contacts) }
            }
        }

        viewModelScope.launch {
            repository.messagesFlow.collectLatest { messages ->
                _uiState.update { it.copy(messages = messages) }
            }
        }

        viewModelScope.launch {
            repository.notesFlow.collectLatest { notes ->
                _uiState.update { it.copy(notes = notes) }
            }
        }
    }

    fun refreshDeviceTelemetry() {
        val battery = deviceActions.getBatteryInfo()
        val vol = deviceActions.getMediaVolumePercent()
        _uiState.update {
            it.copy(
                batteryLevel = battery?.level ?: it.batteryLevel,
                isBatteryCharging = battery?.isCharging ?: it.isBatteryCharging,
                mediaVolumePercent = vol
            )
        }
    }

    fun refreshCallCapabilities() {
        val phonePerm = callAssistantManager.hasPhoneStatePermission()
        val answerPerm = callAssistantManager.hasAnswerCallsPermission()
        val screeningRole = callAssistantManager.isCallScreeningRoleHeld()
        if (phonePerm) {
            callAssistantManager.register(callListener)
        }
        _uiState.update {
            it.copy(
                hasPhoneStatePermission = phonePerm,
                hasAnswerCallsPermission = answerPerm,
                hasCallScreeningRole = screeningRole
            )
        }
    }

    fun refreshWatchCapabilities() {
        val notifEnabled = TuniNotificationListenerService.isNotificationAccessEnabled(appContext)
        _uiState.update {
            it.copy(
                isNotificationAccessEnabled = notifEnabled,
                isAlwaysOnRunning = TuniAlwaysOnBus.isRunning.value
            )
        }
    }

    fun toggleAlwaysOnService(enable: Boolean) {
        if (enable) {
            val hasMic = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic) {
                _uiState.update {
                    it.copy(statusNotice = "২৪ ঘণ্টা নজরদারি চালু করতে মাইক্রোফোন অনুমতি প্রয়োজন")
                }
                return
            }
            val started = runCatching {
                TuniAlwaysOnService.start(appContext)
                true
            }.getOrDefault(false)
            if (started) {
                updateSettings { it.copy(alwaysOnServiceEnabled = true, alwaysListening = true) }
                _uiState.update {
                    it.copy(
                        isPaused = false,
                        statusNotice = "২৪ ঘণ্টা ব্যাকগ্রাউন্ড মাইক্রোফোন ও নজরদারি চালু হয়েছে"
                    )
                }
                autoStartHandsFreeIfPermitted()
            } else {
                _uiState.update {
                    it.copy(statusNotice = "ব্যাকগ্রাউন্ড সার্ভিস চালু করা যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।")
                }
            }
        } else {
            TuniAlwaysOnService.stop(appContext)
            updateSettings { it.copy(alwaysOnServiceEnabled = false) }
            _uiState.update {
                it.copy(
                    isAlwaysOnRunning = false,
                    statusNotice = "২৪ ঘণ্টা ব্যাকগ্রাউন্ড নজরদারি বন্ধ করা হয়েছে"
                )
            }
        }
    }

    fun clearCapturedNotifications() {
        MessageNotificationBus.clearAll()
    }

    fun speakCapturedNotification(item: CapturedMessageNotification) {
        val text = if (item.isVoiceMessage) {
            "${item.appName}-এ ${item.sender} একটি ভয়েস মেসেজ পাঠিয়েছেন। মেসেজটি পড়ে উত্তর পেতে ভয়েস দিন বোতামে চাপ দিন।"
        } else {
            "${item.appName}-এ ${item.sender} লিখেছেন: ${item.text}"
        }
        _uiState.update { it.copy(lastResponseText = text) }
        speakText(text)
    }

    fun openReplyForNotification(item: CapturedMessageNotification) {
        _uiState.update {
            it.copy(
                sharedMediaPayload = SharedMediaPayload.Text("${item.appName} (${item.sender}): ${item.text}"),
                showMessageReaderModal = true,
                currentScreen = TuniScreen.MAIN
            )
        }
    }

    fun sendDirectReplyToNotification(
        replyText: String,
        notificationId: String? = null,
        preferredApp: String? = null
    ): String {
        val (success, statusMsg) = MessageNotificationBus.sendDirectReply(
            context = appContext,
            replyText = replyText,
            notificationId = notificationId,
            preferredAppKeyword = preferredApp
        )
        _uiState.update {
            it.copy(
                statusNotice = statusMsg,
                lastResponseText = statusMsg
            )
        }
        if (success && _uiState.value.settings.autoSpeakResponse) {
            speakText(statusMsg)
        }
        return statusMsg
    }

    private fun resolveCallerLabel(rawNumber: String): String {
        val cleanDigits = rawNumber.replace(Regex("[^0-9]"), "")
        if (cleanDigits.length >= 6) {
            val tail = cleanDigits.takeLast(8)
            val matched = _uiState.value.contacts.firstOrNull { c ->
                val cDigits = c.phone.replace(Regex("[^0-9]"), "")
                cDigits.length >= 6 && cDigits.endsWith(tail)
            }
            if (matched != null) return "${matched.name} ($rawNumber)"
        }
        return rawNumber.ifBlank { "অচেনা কলার" }
    }

    private fun handleRealCallPhase(phase: RealCallPhase, incomingNumber: String) {
        val callerLabel = resolveCallerLabel(incomingNumber)
        when (phase) {
            RealCallPhase.RINGING -> {
                voiceListener.pauseForSpeech()
                _uiState.update {
                    it.copy(
                        realCallPhase = RealCallPhase.RINGING,
                        realIncomingCaller = callerLabel
                    )
                }
                if (_uiState.value.settings.autoAnswerCalls && callAssistantManager.hasAnswerCallsPermission()) {
                    autoAnswerJob?.cancel()
                    autoAnswerJob = viewModelScope.launch {
                        delay(2500L)
                        if (_uiState.value.realCallPhase == RealCallPhase.RINGING) {
                            acceptRealIncomingCall()
                        }
                    }
                }
            }

            RealCallPhase.OFFHOOK -> {
                autoAnswerJob?.cancel()
                voiceListener.pauseForSpeech()
                _uiState.update { it.copy(realCallPhase = RealCallPhase.OFFHOOK) }
                if (pendingSpeakerGreetingOnOffhook) {
                    pendingSpeakerGreetingOnOffhook = false
                    if (_uiState.value.settings.autoAnswerSpeakerGreeting) {
                        viewModelScope.launch {
                            speakerActivatedByTuni = true
                            callAssistantManager.setSpeakerphone(true)
                            delay(800L)
                            if (_uiState.value.realCallPhase == RealCallPhase.OFFHOOK) {
                                speakText("আসসালামু আলাইকুম, আমি টুনি বলছি। আমার প্রিয় তানভীর এখন একটু ব্যস্ত আছেন। আপনার জরুরি কোনো কথা থাকলে বলুন, আমি জানিয়ে দেব।")
                            }
                        }
                    }
                }
            }

            RealCallPhase.IDLE -> {
                autoAnswerJob?.cancel()
                pendingSpeakerGreetingOnOffhook = false
                if (speakerActivatedByTuni) {
                    speakerActivatedByTuni = false
                    callAssistantManager.setSpeakerphone(false)
                }
                _uiState.update {
                    it.copy(
                        realCallPhase = RealCallPhase.IDLE,
                        realIncomingCaller = ""
                    )
                }
                if (_uiState.value.settings.alwaysListening && !_uiState.value.isPaused && voiceListener.hasRecordPermission()) {
                    voiceListener.resumeAfterSpeech()
                }
            }
        }
    }

    fun acceptRealIncomingCall() {
        pendingSpeakerGreetingOnOffhook = true
        val ok = callAssistantManager.acceptIncomingCall()
        _uiState.update {
            it.copy(
                statusNotice = if (ok) {
                    "রিয়েল ইনকামিং কল রিসিভ করা হয়েছে"
                } else {
                    "কল ধরতে কল অ্যাসিস্ট্যান্ট থেকে অনুমোদন দিন"
                }
            )
        }
    }

    fun endRealCall() {
        autoAnswerJob?.cancel()
        pendingSpeakerGreetingOnOffhook = false
        callAssistantManager.endIncomingOrActiveCall()
    }

    fun speakGreetingOnRealCall() {
        speakerActivatedByTuni = true
        callAssistantManager.setSpeakerphone(true)
        speakText("আসসালামু আলাইকুম, আমি টুনি বলছি। আমার প্রিয় তানভীর এখন একটু ব্যস্ত আছেন। বলুন, আমি আপনার কী বার্তা পৌঁছে দেব?")
    }

    fun clearStatusNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun setScreen(screen: TuniScreen) {
        refreshDeviceTelemetry()
        _uiState.update { it.copy(currentScreen = screen, showMenuSheet = false) }
    }

    fun setMenuSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showMenuSheet = visible) }
    }

    fun setCameraModalVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showCameraModal = visible,
                showMenuSheet = false,
                cameraResult = if (visible) it.cameraResult else null
            )
        }
    }

    fun setMessageReaderVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                showMessageReaderModal = visible,
                showMenuSheet = false,
                messageReaderResult = if (visible) it.messageReaderResult else null
            )
        }
    }

    fun setPlayStoreDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showPlayStoreDialog = visible, showMenuSheet = false) }
    }

    fun setSongStudioDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSongStudioDialog = visible, showMenuSheet = false) }
    }

    fun setPrivacyDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showPrivacyDialog = visible, showMenuSheet = false) }
    }

    fun handleIncomingShare(payload: SharedMediaPayload) {
        _uiState.update {
            it.copy(
                sharedMediaPayload = payload,
                showMessageReaderModal = true,
                currentScreen = TuniScreen.MAIN
            )
        }
    }

    fun clearSharedMediaPayload() {
        _uiState.update { it.copy(sharedMediaPayload = null) }
    }

    fun startVoiceListening() {
        val state = _uiState.value
        if (state.isAppLocked) return
        if (state.isRecordingAudio) stopAudioRecordingAndTranscribe()
        _uiState.update { it.copy(isPaused = false, statusNotice = null) }
        voiceListener.wakeUpManually(alwaysListen = state.settings.alwaysListening)
    }

    fun autoStartHandsFreeIfPermitted() {
        val state = _uiState.value
        if (state.isAppLocked || state.isPaused || state.isMicActive || state.isRecordingAudio) return
        if (!state.settings.alwaysListening) return
        if (voiceListener.hasRecordPermission() && voiceListener.isSpeechAvailable()) {
            voiceListener.start(alwaysListen = true)
        }
    }

    fun stopVoiceListening() {
        voiceListener.stop()
        _uiState.update {
            it.copy(
                isMicActive = false,
                assistantState = if (it.isPaused) AssistantState.SLEEPING else AssistantState.IDLE
            )
        }
    }

    fun toggleMic() {
        if (_uiState.value.isMicActive) {
            stopVoiceListening()
        } else {
            startVoiceListening()
        }
    }

    fun togglePause() {
        val currentlyPaused = _uiState.value.isPaused
        if (currentlyPaused) {
            _uiState.update { it.copy(isPaused = false, assistantState = AssistantState.IDLE) }
            startVoiceListening()
        } else {
            speechSynthesizer.stop()
            voiceListener.stop()
            if (_uiState.value.settings.soundEffects) AudioEffects.playSleepChime()
            _uiState.update {
                it.copy(
                    isPaused = true,
                    isMicActive = false,
                    assistantState = AssistantState.SLEEPING
                )
            }
        }
    }

    fun toggleFloatingMode() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(floatingMode = !it.floatingMode) }
        }
    }

    fun stopSpeaking() {
        speechSynthesizer.stop()
        voiceListener.resumeAfterSpeech()
        _uiState.update {
            it.copy(
                assistantState = when {
                    it.isPaused -> AssistantState.SLEEPING
                    it.isMicActive -> AssistantState.LISTENING
                    else -> AssistantState.IDLE
                }
            )
        }
    }

    fun speakText(text: String) {
        val s = _uiState.value.settings
        if (text.isBlank()) return
        voiceListener.pauseForSpeech()
        speechSynthesizer.speak(
            rawText = text,
            pitch = s.voicePitch,
            rate = s.voiceRate,
            volume = s.voiceVolume,
            callbacks = object : TuniSpeechSynthesizer.Callbacks {
                override fun onStart() {
                    _uiState.update { it.copy(assistantState = AssistantState.SPEAKING) }
                }

                override fun onEnd() {
                    voiceListener.resumeAfterSpeech()
                    _uiState.update {
                        it.copy(
                            assistantState = when {
                                it.isPaused -> AssistantState.SLEEPING
                                it.isMicActive -> AssistantState.LISTENING
                                else -> AssistantState.IDLE
                            }
                        )
                    }
                }

                override fun onError() {
                    voiceListener.resumeAfterSpeech()
                    _uiState.update { it.copy(assistantState = AssistantState.IDLE) }
                }
            }
        )
    }

    // --- Direct Hardware Control Actions for Home & Control Hub ---

    fun toggleTorchDirect() {
        val next = !_uiState.value.isTorchOn
        val success = deviceActions.toggleTorch(next)
        if (success) {
            _uiState.update {
                it.copy(
                    isTorchOn = next,
                    statusNotice = if (next) "ফ্ল্যাশলাইট চালু হয়েছে" else "ফ্ল্যাশলাইট বন্ধ হয়েছে"
                )
            }
        } else {
            _uiState.update { it.copy(statusNotice = "এই ডিভাইসে সরাসরি ফ্ল্যাশলাইট নিয়ন্ত্রণ করা যায়নি") }
        }
    }

    fun adjustVolumeDirect(raise: Boolean, mute: Boolean = false) {
        val pct = deviceActions.adjustMediaVolume(
            direction = if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            mute = mute
        )
        _uiState.update { it.copy(mediaVolumePercent = pct) }
    }

    fun controlMediaDirect(keyCode: Int) {
        deviceActions.dispatchMediaKey(keyCode)
        val label = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> "পরের গান চালানো হয়েছে"
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "আগের গান চালানো হয়েছে"
            else -> "মিডিয়া প্লে/পজ করা হয়েছে"
        }
        _uiState.update { it.copy(statusNotice = label) }
    }

    fun openSystemPanelDirect(panelType: String) {
        deviceActions.openSystemPanel(panelType)
    }

    fun setSystemAlarmDirect(hour: Int, minute: Int, label: String) {
        deviceActions.setSystemAlarm(hour, minute, label)
    }

    fun cancelActiveTimer() {
        reminderJob?.cancel()
        _uiState.update {
            it.copy(
                activeTimerSecondsLeft = 0,
                activeTimerLabel = "",
                statusNotice = "রিমাইন্ডার টাইমার বাতিল করা হয়েছে"
            )
        }
    }

    fun importContactFromUri(uri: Uri) {
        val extracted = deviceActions.extractPickedContact(uri)
        if (extracted != null) {
            val (name, phone) = extracted
            val palette = listOf(0xFFEC4899L, 0xFF06B6D4L, 0xFF10B981L, 0xFFF59E0BL, 0xFF8B5CF6L)
            saveContact(
                Contact(
                    name = name,
                    relationship = "ফোনবুক",
                    phone = phone,
                    whatsapp = phone,
                    avatarColorHex = palette.random()
                )
            )
            _uiState.update { it.copy(statusNotice = "$name নম্বরটি প্রিয় ফোনবুকে যোগ হয়েছে") }
        } else {
            _uiState.update { it.copy(statusNotice = "কন্টাক্ট থেকে নম্বর পড়া যায়নি; অনুগ্রহ করে হাতে যোগ করুন") }
        }
    }

    fun handleUserCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return

        val lower = text.lowercase()
        if (lower.contains("ঘুমাও টুনি") || lower.contains("চুপ থাকো") || lower.contains("চুপ করো")) {
            viewModelScope.launch {
                repository.appendMessage("user", text)
                val msg = "আচ্ছা আমার জান, আমি একটু চুপ হয়ে থাকছি। দরকার হলেই টুনি বলে ডাক দিও!"
                repository.appendMessage("tuni", msg)
                if (_uiState.value.settings.soundEffects) AudioEffects.playSleepChime()
                _uiState.update {
                    it.copy(
                        isPaused = true,
                        isMicActive = false,
                        currentTranscript = text,
                        lastResponseText = msg,
                        lastResponseIsAiPlaceholder = false,
                        lastAction = null,
                        assistantState = AssistantState.SLEEPING
                    )
                }
                voiceListener.stop()
                if (_uiState.value.settings.autoSpeakResponse) {
                    speakText(msg)
                }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    assistantState = AssistantState.THINKING,
                    currentTranscript = text,
                    statusNotice = null
                )
            }
            repository.appendMessage("user", text)

            val response = nlpEngine.processCommand(
                rawInput = text,
                contacts = _uiState.value.contacts,
                onAddNote = { note -> repository.addNote(note) },
                onScheduleReminder = { seconds, label -> scheduleReminder(seconds, label) },
                onTorchChanged = { enabled -> _uiState.update { it.copy(isTorchOn = enabled) } }
            )

            repository.appendMessage(
                sender = "tuni",
                text = response.displayText,
                action = response.action,
                isAiPlaceholder = response.isAiPlaceholder
            )

            if (_uiState.value.settings.soundEffects) {
                AudioEffects.playSuccessChime()
            }

            refreshDeviceTelemetry()

            _uiState.update {
                it.copy(
                    lastResponseText = response.displayText,
                    lastResponseIsAiPlaceholder = response.isAiPlaceholder,
                    lastAction = response.action,
                    assistantState = AssistantState.IDLE
                )
            }

            var spokenOverride: String? = null
            when (response.action?.type) {
                ActionType.CAMERA -> _uiState.update { it.copy(showCameraModal = true) }
                ActionType.READER -> _uiState.update { it.copy(showMessageReaderModal = true) }
                ActionType.NAVIGATION -> {
                    when (response.action.targetUrl) {
                        "contacts" -> _uiState.update { it.copy(currentScreen = TuniScreen.CONTACTS) }
                        "history" -> _uiState.update { it.copy(currentScreen = TuniScreen.HISTORY) }
                        "settings" -> _uiState.update { it.copy(currentScreen = TuniScreen.SETTINGS) }
                        "call_receiver" -> {
                            refreshCallCapabilities()
                            _uiState.update { it.copy(currentScreen = TuniScreen.CALL_RECEIVER) }
                        }
                        "auto_call_on" -> {
                            refreshCallCapabilities()
                            updateSettings { it.copy(autoAnswerCalls = true) }
                            _uiState.update { it.copy(currentScreen = TuniScreen.CALL_RECEIVER) }
                        }
                        "auto_call_off" -> {
                            updateSettings { it.copy(autoAnswerCalls = false) }
                        }
                        "answer_real_call" -> {
                            if (_uiState.value.realCallPhase == RealCallPhase.RINGING) {
                                acceptRealIncomingCall()
                            } else {
                                refreshCallCapabilities()
                                _uiState.update { it.copy(currentScreen = TuniScreen.CALL_RECEIVER) }
                            }
                        }
                        "lock" -> lockAppNow()
                        "notifications" -> {
                            refreshWatchCapabilities()
                            _uiState.update { it.copy(currentScreen = TuniScreen.NOTIFICATIONS) }
                        }
                        "always_on_on" -> {
                            refreshWatchCapabilities()
                            toggleAlwaysOnService(true)
                            _uiState.update { it.copy(currentScreen = TuniScreen.NOTIFICATIONS) }
                        }
                        "always_on_off" -> {
                            toggleAlwaysOnService(false)
                        }
                        "direct_reply" -> {
                            val replyBody = response.action.copyText.orEmpty()
                            val (_, replyResultMsg) = MessageNotificationBus.sendDirectReply(
                                context = appContext,
                                replyText = replyBody,
                                preferredAppKeyword = response.action.targetPackage
                            )
                            _uiState.update {
                                it.copy(
                                    lastResponseText = replyResultMsg,
                                    statusNotice = replyResultMsg
                                )
                            }
                            spokenOverride = replyResultMsg
                        }
                        "cloud_ai_off" -> {
                            updateSettings { it.copy(useCloudAi = false) }
                        }
                        "cloud_ai_on" -> {
                            updateSettings { it.copy(useCloudAi = true) }
                        }
                    }
                }
                else -> Unit
            }

            if (_uiState.value.settings.autoSpeakResponse) {
                speakText(spokenOverride ?: response.spokenText)
            }
        }
    }

    private fun scheduleReminder(seconds: Int, label: String) {
        reminderJob?.cancel()
        reminderJob = viewModelScope.launch {
            for (remaining in seconds downTo 1) {
                _uiState.update {
                    it.copy(activeTimerSecondsLeft = remaining, activeTimerLabel = label)
                }
                delay(1000L)
            }
            _uiState.update { it.copy(activeTimerSecondsLeft = 0, activeTimerLabel = "") }
            if (_uiState.value.settings.soundEffects) AudioEffects.playWakeChime()
            if (_uiState.value.settings.hapticFeedback) deviceActions.vibrateShort()
            val alertText = "আমার প্রিয় তানভীর, তোমার সময় হয়ে গেছে: $label"
            repository.appendMessage("tuni", "⏰ রিমাইন্ডার: $label")
            _uiState.update {
                it.copy(
                    lastResponseText = "⏰ রিমাইন্ডার: $label",
                    lastResponseIsAiPlaceholder = false,
                    statusNotice = "⏰ রিমাইন্ডার: $label"
                )
            }
            speakText(alertText)
        }
    }

    fun startAudioRecording() {
        if (_uiState.value.isRecordingAudio || _uiState.value.isTranscribingAudio) return
        voiceListener.stop()
        speechSynthesizer.stop()

        val outFile = File(appContext.cacheDir, "tuni_voice_note.m4a")
        recordedAudioFile = outFile

        val started = runCatching {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(64000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            true
        }.getOrDefault(false)

        if (!started) {
            _uiState.update {
                it.copy(statusNotice = "অডিও রেকর্ডিং শুরু করা যায়নি। মাইক্রোফোন অনুমতি পরীক্ষা করুন।")
            }
            return
        }

        _uiState.update {
            it.copy(
                isRecordingAudio = true,
                recordingSeconds = 0,
                assistantState = AssistantState.LISTENING
            )
        }

        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            for (sec in 1..18) {
                delay(1000L)
                if (!_uiState.value.isRecordingAudio) break
                _uiState.update { it.copy(recordingSeconds = sec) }
            }
            if (_uiState.value.isRecordingAudio) {
                stopAudioRecordingAndTranscribe()
            }
        }
    }

    fun stopAudioRecordingAndTranscribe() {
        if (!_uiState.value.isRecordingAudio) return
        val duration = _uiState.value.recordingSeconds.coerceAtLeast(1)
        recordingTimerJob?.cancel()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        mediaRecorder = null

        _uiState.update {
            it.copy(
                isRecordingAudio = false,
                isTranscribingAudio = true,
                assistantState = AssistantState.THINKING
            )
        }

        viewModelScope.launch {
            val result = aiRepository.transcribeRecordedAudio(recordedAudioFile, duration)
            repository.appendMessage("user", "🎙️ ভয়েস রেকর্ডিং ($duration সেকেন্ড)")
            repository.appendMessage("tuni", result.text, isAiPlaceholder = result.isPlaceholder)
            _uiState.update {
                it.copy(
                    isTranscribingAudio = false,
                    currentTranscript = "🎙️ ভয়েস রেকর্ডিং ($duration সেকেন্ড)",
                    lastResponseText = result.text,
                    lastResponseIsAiPlaceholder = result.isPlaceholder,
                    assistantState = AssistantState.IDLE
                )
            }
            if (_uiState.value.settings.autoSpeakResponse) {
                speakText(result.text)
            }
        }
    }

    fun analyzeCameraScene(bitmap: Bitmap?, customPrompt: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCameraAnalyzing = true, assistantState = AssistantState.THINKING) }
            val result = aiRepository.analyzeCameraScene(bitmap, customPrompt)
            repository.appendMessage(
                sender = "tuni",
                text = "📸 টুনির চোখ: ${result.text}",
                isAiPlaceholder = result.isPlaceholder
            )
            _uiState.update {
                it.copy(
                    isCameraAnalyzing = false,
                    cameraResult = result,
                    lastResponseText = result.text,
                    lastResponseIsAiPlaceholder = result.isPlaceholder,
                    assistantState = AssistantState.IDLE
                )
            }
            if (_uiState.value.settings.autoSpeakResponse) {
                speakText(result.text)
            }
        }
    }

    fun analyzeMessage(
        mode: String,
        text: String?,
        imageUri: Uri?,
        audioUri: Uri?,
        replyIdea: String?
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMessageAnalyzing = true, assistantState = AssistantState.THINKING) }
            val result = aiRepository.analyzeIncomingMessage(mode, text, imageUri, audioUri, replyIdea)
            _uiState.update {
                it.copy(
                    isMessageAnalyzing = false,
                    messageReaderResult = result,
                    assistantState = AssistantState.IDLE
                )
            }
            if (_uiState.value.settings.autoSpeakResponse) {
                speakText("${result.sender}। ${result.summary}। প্রস্তাবিত উত্তর: ${result.suggestedReply}")
            }
        }
    }

    fun clearMessageReaderResult() {
        _uiState.update { it.copy(messageReaderResult = null) }
    }

    // Call Receiver Preview State Machine
    fun startCallSimulation(callerName: String) {
        val cleanName = callerName.trim().ifEmpty { "অচেনা কলার" }
        _uiState.update {
            it.copy(
                callerName = cleanName,
                callStatus = CallStatus.RINGING,
                callExchanges = emptyList()
            )
        }
        if (_uiState.value.settings.soundEffects) AudioEffects.playWakeChime()
        if (_uiState.value.settings.hapticFeedback) deviceActions.vibrateShort()
    }

    fun answerSimulatedCall() {
        val greeting = "আসসালামু আলাইকুম, আমি টুনি বলছি। আমার প্রিয় তানভীর এখন একটু ব্যস্ত আছেন। বলুন, আমি আপনার কী কথা পৌঁছে দেব?"
        _uiState.update {
            it.copy(
                callStatus = CallStatus.CONNECTED,
                callExchanges = listOf(CallExchange(sender = "tuni", text = greeting))
            )
        }
        speakText(greeting)
    }

    fun submitCallerQuestion(question: String) {
        val q = question.trim()
        if (q.isEmpty() || _uiState.value.isCallProcessing) return
        _uiState.update {
            it.copy(
                isCallProcessing = true,
                callExchanges = it.callExchanges + CallExchange(sender = "caller", text = q)
            )
        }
        viewModelScope.launch {
            val lower = q.lowercase()
            val reply = if (
                lower.contains("বাড়ি") || lower.contains("ঠিকানা") ||
                lower.contains("বাসা") || lower.contains("কোথায়") ||
                lower.contains("address")
            ) {
                AiTextResponse(
                    text = "তানভীরের বাড়ি লালপুর বাজারের কাছাকাছি, নাটোর-রাজশাহী এলাকায়। তিনি ফ্রি হয়েই আপনাকে কল ব্যাক করবেন।",
                    isPlaceholder = false
                )
            } else {
                aiRepository.generateCallerReply(q)
            }
            _uiState.update {
                it.copy(
                    isCallProcessing = false,
                    callExchanges = it.callExchanges + CallExchange(
                        sender = "tuni",
                        text = reply.text,
                        isPlaceholder = reply.isPlaceholder
                    )
                )
            }
            speakText(reply.text)
        }
    }

    fun endSimulatedCall() {
        speechSynthesizer.stop()
        _uiState.update { it.copy(callStatus = CallStatus.ENDED) }
    }

    fun resetCallSimulation() {
        speechSynthesizer.stop()
        _uiState.update {
            it.copy(
                callStatus = CallStatus.IDLE,
                callExchanges = emptyList(),
                isCallProcessing = false
            )
        }
    }

    // Contacts CRUD
    fun saveContact(contact: Contact) {
        viewModelScope.launch { repository.addOrUpdateContact(contact) }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch { repository.deleteContact(id) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { repository.deleteNote(id) }
    }

    fun clearChatHistory() {
        viewModelScope.launch { repository.clearMessages() }
    }

    // Settings & Security Lock
    fun updateSettings(transform: (CompanionSettings) -> CompanionSettings) {
        viewModelScope.launch { repository.updateSettings(transform) }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            _uiState.update {
                it.copy(
                    isAppLocked = false,
                    showPinSetupModal = false,
                    statusNotice = "সব ডেটা রিসেট হয়েছে"
                )
            }
        }
    }

    fun lockAppNow() {
        val s = _uiState.value.settings
        if (s.securityPassword.isNotBlank()) {
            voiceListener.stop()
            speechSynthesizer.stop()
            _uiState.update {
                it.copy(
                    isAppLocked = true,
                    showMenuSheet = false,
                    pinErrorMessage = null
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    showPinSetupModal = true,
                    showMenuSheet = false,
                    pinErrorMessage = null
                )
            }
        }
    }

    fun dismissPinSetupModal() {
        _uiState.update { it.copy(showPinSetupModal = false, pinErrorMessage = null) }
    }

    fun savePasswordAndLock(newPassword: String) {
        val clean = newPassword.trim()
        if (clean.length < 4) {
            _uiState.update { it.copy(pinErrorMessage = "কমপক্ষে ৪ অক্ষরের পাসওয়ার্ড দিন") }
            return
        }
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(pinLockEnabled = true, securityPassword = clean)
            }
            _uiState.update {
                it.copy(
                    showPinSetupModal = false,
                    isAppLocked = true,
                    pinErrorMessage = null
                )
            }
        }
    }

    fun attemptUnlock(enteredPassword: String) {
        val saved = _uiState.value.settings.securityPassword
        if (enteredPassword.trim() == saved && saved.isNotEmpty()) {
            _uiState.update { it.copy(isAppLocked = false, pinErrorMessage = null) }
            if (_uiState.value.settings.soundEffects) AudioEffects.playWakeChime()
        } else {
            if (_uiState.value.settings.hapticFeedback) deviceActions.vibrateShort()
            _uiState.update { it.copy(pinErrorMessage = "ভুল পাসওয়ার্ড! আবার চেষ্টা করুন।") }
        }
    }

    fun executeAction(action: ActionPayload) {
        action.copyText?.let { deviceActions.copyToClipboard(it) }
        when (action.type) {
            ActionType.CAMERA -> setCameraModalVisible(true)
            ActionType.READER -> setMessageReaderVisible(true)
            ActionType.SETTINGS_PANEL -> openSystemPanelDirect("wifi")
            ActionType.VOLUME -> openSystemPanelDirect("volume")
            else -> {
                val pkg = action.targetPackage
                val url = action.targetUrl
                when {
                    pkg != null && url != null -> deviceActions.launchPackageOrUrl(pkg, url)
                    url != null -> deviceActions.launchUrl(url)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        recordingTimerJob?.cancel()
        reminderJob?.cancel()
        autoAnswerJob?.cancel()
        callAssistantManager.unregister()
        runCatching {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        }
        speechSynthesizer.release()
        voiceListener.release()
    }
}
