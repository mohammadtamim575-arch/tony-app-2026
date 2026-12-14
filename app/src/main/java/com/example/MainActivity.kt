package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ai.configureAppCheck
import com.example.data.model.SharedMediaPayload
import com.example.ui.TuniScreen
import com.example.ui.TuniViewModel
import com.example.ui.components.FloatingBubbleOverlay
import com.example.ui.screens.CallReceiverScreen
import com.example.ui.screens.CameraVisionModal
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.MessageReaderModal
import com.example.ui.screens.NotificationInboxScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.PinSetupDialog
import com.example.ui.screens.PlayStoreDownloaderDialog
import com.example.ui.screens.PrivacyGuaranteeDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SongStudioDialog
import com.example.ui.screens.UnifiedMenuSheet
import com.example.ui.theme.TuniTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TuniViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            TuniTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                Box(modifier = Modifier.fillMaxSize()) {
                    if (uiState.isAppLocked) {
                        PinLockScreen(
                            errorMessage = uiState.pinErrorMessage,
                            onUnlock = viewModel::attemptUnlock
                        )
                    } else {
                        when (uiState.currentScreen) {
                            TuniScreen.MAIN -> MainScreen(
                                uiState = uiState,
                                onAutoStartListening = viewModel::autoStartHandsFreeIfPermitted,
                                onToggleMic = viewModel::toggleMic,
                                onStopSpeech = viewModel::stopSpeaking,
                                onTogglePause = viewModel::togglePause,
                                onLockClick = viewModel::lockAppNow,
                                onMenuClick = { viewModel.setMenuSheetVisible(true) },
                                onCancelTimer = viewModel::cancelActiveTimer,
                                onSubmitTextCommand = viewModel::handleUserCommand,
                                onExecuteAction = viewModel::executeAction,
                                onDismissNotice = viewModel::clearStatusNotice
                            )

                            TuniScreen.CONTACTS -> ContactsScreen(
                                contacts = uiState.contacts,
                                deviceActions = viewModel.deviceActions,
                                onSaveContact = viewModel::saveContact,
                                onDeleteContact = viewModel::deleteContact,
                                onImportContact = viewModel::importContactFromUri,
                                onBack = { viewModel.setScreen(TuniScreen.MAIN) }
                            )

                            TuniScreen.HISTORY -> ChatHistoryScreen(
                                messages = uiState.messages,
                                notes = uiState.notes,
                                onSpeakText = viewModel::speakText,
                                onShareText = { text -> viewModel.deviceActions.shareText(text) },
                                onExecuteAction = viewModel::executeAction,
                                onClearHistory = viewModel::clearChatHistory,
                                onDeleteNote = viewModel::deleteNote,
                                onBack = { viewModel.setScreen(TuniScreen.MAIN) }
                            )

                            TuniScreen.SETTINGS -> SettingsScreen(
                                settings = uiState.settings,
                                onUpdateSettings = viewModel::updateSettings,
                                onTestVoice = {
                                    viewModel.speakText("আসসালামু আলাইকুম আমার প্রিয় তানভীর! আমি তোমার ভালোবাসার টুনি বলছি।")
                                },
                                onResetAllData = viewModel::resetAllData,
                                onBack = { viewModel.setScreen(TuniScreen.MAIN) }
                            )

                            TuniScreen.CALL_RECEIVER -> CallReceiverScreen(
                                settings = uiState.settings,
                                callAssistantManager = viewModel.callAssistantManager,
                                realCallPhase = uiState.realCallPhase,
                                realIncomingCaller = uiState.realIncomingCaller,
                                hasPhoneStatePermission = uiState.hasPhoneStatePermission,
                                hasAnswerCallsPermission = uiState.hasAnswerCallsPermission,
                                hasCallScreeningRole = uiState.hasCallScreeningRole,
                                callStatus = uiState.callStatus,
                                callerName = uiState.callerName,
                                exchanges = uiState.callExchanges,
                                isProcessing = uiState.isCallProcessing,
                                onRefreshCapabilities = viewModel::refreshCallCapabilities,
                                onUpdateSettings = viewModel::updateSettings,
                                onAcceptRealCall = viewModel::acceptRealIncomingCall,
                                onEndRealCall = viewModel::endRealCall,
                                onSpeakGreetingOnRealCall = viewModel::speakGreetingOnRealCall,
                                onStartSimulation = viewModel::startCallSimulation,
                                onAnswerCall = viewModel::answerSimulatedCall,
                                onSubmitQuestion = viewModel::submitCallerQuestion,
                                onEndCall = viewModel::endSimulatedCall,
                                onResetSimulation = viewModel::resetCallSimulation,
                                onBack = { viewModel.setScreen(TuniScreen.MAIN) }
                            )

                            TuniScreen.NOTIFICATIONS -> NotificationInboxScreen(
                                settings = uiState.settings,
                                isAlwaysOnRunning = uiState.isAlwaysOnRunning,
                                isNotificationAccessEnabled = uiState.isNotificationAccessEnabled,
                                notifications = uiState.capturedNotifications,
                                deviceActions = viewModel.deviceActions,
                                onRefreshWatchCapabilities = viewModel::refreshWatchCapabilities,
                                onToggleAlwaysOnService = viewModel::toggleAlwaysOnService,
                                onUpdateSettings = viewModel::updateSettings,
                                onSpeakNotification = viewModel::speakCapturedNotification,
                                onReplyToNotification = viewModel::openReplyForNotification,
                                onDirectReplyNotification = { item, text ->
                                    viewModel.sendDirectReplyToNotification(text, item.id, item.appName)
                                },
                                onClearNotifications = viewModel::clearCapturedNotifications,
                                onBack = { viewModel.setScreen(TuniScreen.MAIN) }
                            )
                        }

                        if (uiState.showMenuSheet) {
                            UnifiedMenuSheet(
                                floatingMode = uiState.settings.floatingMode,
                                deviceActions = viewModel.deviceActions,
                                onDismiss = { viewModel.setMenuSheetVisible(false) },
                                onNavigateScreen = viewModel::setScreen,
                                onOpenMessageReader = { viewModel.setMessageReaderVisible(true) },
                                onOpenCamera = { viewModel.setCameraModalVisible(true) },
                                onOpenPlayStoreDialog = { viewModel.setPlayStoreDialogVisible(true) },
                                onOpenSongStudioDialog = { viewModel.setSongStudioDialogVisible(true) },
                                onOpenPrivacyDialog = { viewModel.setPrivacyDialogVisible(true) },
                                onToggleFloatingMode = viewModel::toggleFloatingMode,
                                onLockAppNow = viewModel::lockAppNow,
                                onRunQuickCommand = viewModel::handleUserCommand
                            )
                        }

                        if (uiState.showCameraModal) {
                            CameraVisionModal(
                                isAnalyzing = uiState.isCameraAnalyzing,
                                cameraResult = uiState.cameraResult,
                                onAnalyzeScene = viewModel::analyzeCameraScene,
                                onClose = { viewModel.setCameraModalVisible(false) }
                            )
                        }

                        if (uiState.showMessageReaderModal) {
                            MessageReaderModal(
                                sharedPayload = uiState.sharedMediaPayload,
                                isAnalyzing = uiState.isMessageAnalyzing,
                                result = uiState.messageReaderResult,
                                deviceActions = viewModel.deviceActions,
                                onAnalyze = viewModel::analyzeMessage,
                                onClearResult = viewModel::clearMessageReaderResult,
                                onClearSharedPayload = viewModel::clearSharedMediaPayload,
                                onClose = { viewModel.setMessageReaderVisible(false) }
                            )
                        }

                        if (uiState.showPinSetupModal) {
                            PinSetupDialog(
                                errorMessage = uiState.pinErrorMessage,
                                onDismiss = viewModel::dismissPinSetupModal,
                                onSaveAndLock = viewModel::savePasswordAndLock
                            )
                        }

                        if (uiState.showPlayStoreDialog) {
                            PlayStoreDownloaderDialog(
                                onDismiss = { viewModel.setPlayStoreDialogVisible(false) },
                                onSearchApp = { appName -> viewModel.deviceActions.openPlayStore(appName) }
                            )
                        }

                        if (uiState.showSongStudioDialog) {
                            SongStudioDialog(
                                onDismiss = { viewModel.setSongStudioDialogVisible(false) },
                                onComposeSong = viewModel::handleUserCommand
                            )
                        }

                        if (uiState.showPrivacyDialog) {
                            PrivacyGuaranteeDialog(
                                onDismiss = { viewModel.setPrivacyDialogVisible(false) }
                            )
                        }

                        if (uiState.settings.floatingMode) {
                            FloatingBubbleOverlay(
                                assistantState = uiState.assistantState,
                                bubbleSize = uiState.settings.bubbleSize,
                                onTapWake = viewModel::startVoiceListening,
                                onDismiss = viewModel::toggleFloatingMode
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_SEND) return
        val mime = intent.type ?: return
        when {
            mime.startsWith("text/") -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                if (text.isNotBlank()) {
                    viewModel.handleIncomingShare(SharedMediaPayload.Text(text))
                }
            }
            mime.startsWith("image/") -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    viewModel.handleIncomingShare(SharedMediaPayload.Image(uri.toString()))
                }
            }
            mime.startsWith("audio/") -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    viewModel.handleIncomingShare(
                        SharedMediaPayload.Audio(uri.toString(), uri.lastPathSegment)
                    )
                }
            }
        }
    }
}
