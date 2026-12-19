package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ShanviAiRepository
import com.example.data.PreferencesRepository
import com.example.data.ShanviDatabase
import com.example.data.ShanviLocalRepository
import com.example.device.AssistantActionPolicy
import com.example.device.DeviceActionExecutor
import com.example.model.ActionOutcome
import com.example.model.ActionType
import com.example.model.AssistantDecision
import com.example.model.CapturedNotification
import com.example.model.ChatMessage
import com.example.model.CoreState
import com.example.model.DeviceTelemetry
import com.example.model.InstalledApp
import com.example.model.LanguageMode
import com.example.model.MessageSender
import com.example.model.PendingConfirmation
import com.example.model.PermissionSnapshot
import com.example.model.ReminderItem
import com.example.model.ShanviTab
import com.example.model.UserPreferences
import com.example.service.NotificationInboxStore
import com.example.service.ReminderScheduler
import com.example.voice.VoiceListenState
import com.example.voice.VoiceRecognizerManager
import com.example.voice.VoiceSpeakerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "ShanviViewModel"

data class ShanviUiState(
    val currentTab: ShanviTab = ShanviTab.CORE,
    val coreState: CoreState = CoreState.IDLE,
    val inputText: String = "",
    val attachedImage: Bitmap? = null,
    val partialTranscript: String = "",
    val voiceRms: Float = 0.15f,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val speakingMessageId: Long? = null,
    val messages: List<ChatMessage> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val appSearchQuery: String = "",
    val notifications: List<CapturedNotification> = emptyList(),
    val notificationSummary: String? = null,
    val isSummarizingNotifications: Boolean = false,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val pendingConfirmation: PendingConfirmation? = null,
    val showVisionScanner: Boolean = false,
    val showClearHistoryDialog: Boolean = false
)

sealed interface ShanviEvent {
    data class ShowSnackbar(val message: String) : ShanviEvent
    data object RequestMicrophonePermission : ShanviEvent
    data object RequestCameraPermission : ShanviEvent
    data object RequestPostNotificationsPermission : ShanviEvent
}

class ShanviViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val aiRepository = ShanviAiRepository()
    private val localRepository = ShanviLocalRepository(ShanviDatabase.getInstance(appContext))
    private val preferencesRepository = PreferencesRepository(appContext)
    private val deviceExecutor = DeviceActionExecutor(appContext)
    private val speakerManager = VoiceSpeakerManager(appContext)

    // Ephemeral in-memory thumbnails for session messages that included an image.
    private val sessionThumbnails = MutableStateFlow<Map<Long, Bitmap>>(emptyMap())

    private val voiceManager = VoiceRecognizerManager(appContext) { transcript ->
        viewModelScope.launch {
            if (transcript.isNotBlank()) {
                _draftInput.value = ""
                submitPrompt(transcript)
            }
        }
    }

    private val _currentTab = MutableStateFlow(ShanviTab.CORE)
    private val _draftInput = MutableStateFlow("")
    private val _attachedImage = MutableStateFlow<Bitmap?>(null)
    private val _isThinking = MutableStateFlow(false)
    private val _lastErrorActive = MutableStateFlow(false)
    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val _appSearchQuery = MutableStateFlow("")
    private val _telemetry = MutableStateFlow(deviceExecutor.readTelemetry())
    private val _permissions = MutableStateFlow(readPermissions())
    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    private val _showVisionScanner = MutableStateFlow(false)
    private val _showClearHistoryDialog = MutableStateFlow(false)
    private val _notificationSummary = MutableStateFlow<String?>(null)
    private val _isSummarizingNotifications = MutableStateFlow(false)

    private val _events = MutableSharedFlow<ShanviEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ShanviEvent> = _events.asSharedFlow()

    private val preferencesFlow: StateFlow<UserPreferences> = preferencesRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val messagesFlow: StateFlow<List<ChatMessage>> = combine(
        localRepository.messages,
        sessionThumbnails
    ) { list, thumbs ->
        list.map { msg ->
            if (msg.hasImage) msg.copy(thumbnail = thumbs[msg.id]) else msg
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val remindersFlow: StateFlow<List<ReminderItem>> = localRepository.reminders
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val uiState: StateFlow<ShanviUiState> = combine(
        combine(
            _currentTab,
            _draftInput,
            _attachedImage,
            _isThinking,
            _lastErrorActive
        ) { tab, draft, image, thinking, err ->
            CoreDraftBundle(tab, draft, image, thinking, err)
        },
        combine(
            voiceManager.state,
            speakerManager.isSpeaking,
            speakerManager.speakingMessageId,
            _pendingConfirmation,
            preferencesFlow
        ) { voice, speaking, speakingId, confirm, prefs ->
            VoicePrefsBundle(voice, speaking, speakingId, confirm, prefs)
        },
        combine(
            messagesFlow,
            remindersFlow,
            _installedApps,
            _appSearchQuery,
            NotificationInboxStore.notifications
        ) { msgs, rems, apps, query, notifs ->
            DataBundle(msgs, rems, apps, query, notifs)
        },
        combine(
            combine(_telemetry, _permissions, _showVisionScanner) { t, p, v -> Triple(t, p, v) },
            combine(_showClearHistoryDialog, _notificationSummary, _isSummarizingNotifications) { c, s, sum ->
                Triple(c, s, sum)
            }
        ) { left, right ->
            SystemBundle(
                telemetry = left.first,
                permissions = left.second,
                showVision = left.third,
                showClear = right.first,
                summary = right.second,
                summarizing = right.third
            )
        }
    ) { core, voice, data, sys ->
        val listenState = voice.voiceState
        val computedCoreState = when {
            voice.pendingConfirmation != null -> CoreState.AWAITING_CONFIRM
            core.isThinking -> CoreState.THINKING
            listenState is VoiceListenState.Listening -> CoreState.LISTENING
            voice.isSpeaking -> CoreState.SPEAKING
            core.lastErrorActive || listenState is VoiceListenState.Error -> CoreState.ERROR
            else -> CoreState.IDLE
        }
        ShanviUiState(
            currentTab = core.tab,
            coreState = computedCoreState,
            inputText = core.draft,
            attachedImage = core.image,
            partialTranscript = (listenState as? VoiceListenState.Listening)?.partialText.orEmpty(),
            voiceRms = (listenState as? VoiceListenState.Listening)?.rmsNormalized ?: 0.15f,
            isThinking = core.isThinking,
            isSpeaking = voice.isSpeaking,
            speakingMessageId = voice.speakingMessageId,
            messages = data.messages,
            reminders = data.reminders,
            installedApps = data.installedApps,
            appSearchQuery = data.appSearchQuery,
            notifications = data.notifications,
            notificationSummary = sys.summary,
            isSummarizingNotifications = sys.summarizing,
            telemetry = sys.telemetry,
            permissions = sys.permissions,
            preferences = voice.preferences,
            pendingConfirmation = voice.pendingConfirmation,
            showVisionScanner = sys.showVision,
            showClearHistoryDialog = sys.showClear
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShanviUiState())

    init {
        ReminderScheduler.ensureChannel(appContext)
        refreshInstalledApps()
        refreshSystemState()

        viewModelScope.launch {
            preferencesFlow.collect { prefs ->
                speakerManager.setSpeechRate(prefs.speechRate)
            }
        }
        viewModelScope.launch {
            voiceManager.state.collect { state ->
                if (state is VoiceListenState.Error) {
                    emitSnackbar(state.message)
                    voiceManager.clearError()
                }
            }
        }
    }

    fun selectTab(tab: ShanviTab) {
        _currentTab.value = tab
        if (tab == ShanviTab.COMMAND) {
            refreshSystemState()
            if (_installedApps.value.isEmpty()) refreshInstalledApps()
        } else if (tab == ShanviTab.ALERTS) {
            refreshSystemState()
            if (_permissions.value.hasNotificationAccess) {
                NotificationInboxStore.refreshIfConnected()
            }
        } else if (tab == ShanviTab.SYSTEM) {
            refreshSystemState()
        }
    }

    fun refreshSystemState() {
        _permissions.value = readPermissions()
        _telemetry.value = deviceExecutor.readTelemetry()
        if (_permissions.value.hasNotificationAccess) {
            NotificationInboxStore.refreshIfConnected()
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = deviceExecutor.loadInstalledApps()
            _installedApps.value = apps
        }
    }

    fun onInputTextChange(value: String) {
        _draftInput.value = value
        _lastErrorActive.value = false
    }

    fun onAppSearchQueryChange(value: String) {
        _appSearchQuery.value = value
    }

    fun cycleLanguageMode() {
        val next = when (preferencesFlow.value.languageMode) {
            LanguageMode.AUTO -> LanguageMode.ENGLISH
            LanguageMode.ENGLISH -> LanguageMode.HINDI
            LanguageMode.HINDI -> LanguageMode.AUTO
        }
        setLanguageMode(next)
    }

    fun setLanguageMode(mode: LanguageMode) {
        viewModelScope.launch { preferencesRepository.setLanguageMode(mode) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSpeak(enabled)
            if (!enabled) speakerManager.stop()
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferencesRepository.setSpeechRate(rate) }
    }

    fun setConfirmSystemActions(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setConfirmSystemActions(enabled) }
    }

    fun onCoreOrbOrMicTapped() {
        _lastErrorActive.value = false
        if (speakerManager.isSpeaking.value) {
            speakerManager.stop()
            return
        }
        if (voiceManager.state.value is VoiceListenState.Listening) {
            voiceManager.stopListening()
            return
        }
        if (_isThinking.value) return

        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            startVoiceCapture()
        } else {
            _events.tryEmit(ShanviEvent.RequestMicrophonePermission)
        }
    }

    fun onMicrophonePermissionResult(granted: Boolean) {
        refreshSystemState()
        if (granted) {
            startVoiceCapture()
        } else {
            emitSnackbar("Microphone permission denied. You can still type commands to Shanvi.")
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        refreshSystemState()
        if (!granted) {
            emitSnackbar("Camera access denied. You can still choose a photo from your gallery.")
        }
    }

    fun onPostNotificationsPermissionResult(granted: Boolean) {
        refreshSystemState()
        if (!granted) {
            emitSnackbar("Reminder notifications are off. You can still view reminders in Command.")
        }
    }

    private fun startVoiceCapture() {
        speakerManager.stop()
        voiceManager.startListening(preferencesFlow.value.languageMode)
    }

    fun openVisionScanner() {
        _showVisionScanner.value = true
    }

    fun closeVisionScanner() {
        _showVisionScanner.value = false
    }

    fun requestCameraPermission() {
        _events.tryEmit(ShanviEvent.RequestCameraPermission)
    }

    fun requestMicrophonePermission() {
        _events.tryEmit(ShanviEvent.RequestMicrophonePermission)
    }

    fun requestPostNotificationsPermission() {
        _events.tryEmit(ShanviEvent.RequestPostNotificationsPermission)
    }

    fun onImageCaptured(bitmap: Bitmap) {
        _attachedImage.value = bitmap
        _showVisionScanner.value = false
        _currentTab.value = ShanviTab.CORE
    }

    fun onGalleryImageSelected(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val decoded = runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    val maxDim = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                    var sample = 1
                    while (maxDim / sample > 1280) sample *= 2
                    appContext.contentResolver.openInputStream(uri)?.use { second ->
                        BitmapFactory.decodeStream(
                            second,
                            null,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )
                    }
                }
            }.getOrNull()

            if (decoded != null) {
                _attachedImage.value = decoded
                _showVisionScanner.value = false
                _currentTab.value = ShanviTab.CORE
            } else {
                emitSnackbar("Could not load selected photo.")
            }
        }
    }

    fun clearAttachedImage() {
        _attachedImage.value = null
    }

    fun submitCurrentDraft() {
        val text = _draftInput.value.trim()
        val image = _attachedImage.value
        if (text.isBlank() && image == null) return
        _draftInput.value = ""
        submitPrompt(text, image)
    }

    fun submitPrompt(rawText: String, explicitImage: Bitmap? = _attachedImage.value) {
        if (_isThinking.value) return
        val image = explicitImage
        val text = rawText.trim().ifBlank {
            if (image != null) "What is in this image?" else return
        }

        _attachedImage.value = null
        _lastErrorActive.value = false
        speakerManager.stop()
        voiceManager.stopListening()
        _currentTab.value = ShanviTab.CORE

        viewModelScope.launch {
            val userMsgId = localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.USER,
                    text = text,
                    hasImage = image != null
                )
            )
            if (image != null) {
                val thumb = createThumbnail(image)
                sessionThumbnails.update { it + (userMsgId to thumb) }
            }

            _isThinking.value = true
            try {
                val currentTelemetry = deviceExecutor.readTelemetry()
                _telemetry.value = currentTelemetry
                val prefs = preferencesFlow.value
                val appNames = _installedApps.value.map { it.label }

                val decision = withContext(Dispatchers.IO) {
                    aiRepository.processCommand(
                        userText = text,
                        attachedImage = image,
                        languageMode = prefs.languageMode,
                        installedAppNames = appNames,
                        recentMessages = messagesFlow.value,
                        telemetry = currentTelemetry
                    )
                }

                handleDecision(decision)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                recordError("Request timed out. Please check your connection and try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini request failed", e)
                val friendly = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not reach Gemini AI right now."
                recordError(friendly)
            } finally {
                _isThinking.value = false
            }
        }
    }

    private suspend fun handleDecision(decision: AssistantDecision) {
        val prefs = preferencesFlow.value
        if (decision.actionType == ActionType.NONE) {
            val id = localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.SHANVI,
                    text = decision.reply,
                    language = decision.language
                )
            )
            if (prefs.autoSpeak) {
                speakerManager.speak(decision.spokenReply, decision.language, id)
            }
            return
        }

        if (AssistantActionPolicy.shouldConfirm(decision, prefs.confirmSystemActions)) {
            val id = localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.SHANVI,
                    text = decision.reply,
                    language = decision.language,
                    actionBadge = "AWAITING CONFIRM",
                    actionDetail = decision.confirmationSummary.ifBlank { "Please confirm below to proceed." },
                    actionSuccess = true
                )
            )
            _pendingConfirmation.value = AssistantActionPolicy.buildConfirmation(decision)
            if (prefs.autoSpeak) {
                speakerManager.speak(decision.spokenReply, decision.language, id)
            }
            return
        }

        executeDecisionNow(decision, announceReply = true)
    }

    fun updatePendingConfirmation(
        target: String? = null,
        message: String? = null,
        subject: String? = null
    ) {
        _pendingConfirmation.update { current ->
            current?.copy(
                editableTarget = target ?: current.editableTarget,
                editableMessage = message ?: current.editableMessage,
                editableSubject = subject ?: current.editableSubject
            )
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val updatedDecision = pending.decision.copy(
            contactOrTarget = pending.editableTarget.trim(),
            messageBody = pending.editableMessage.trim(),
            subject = pending.editableSubject.trim()
        )
        viewModelScope.launch {
            executeDecisionNow(updatedDecision, announceReply = false)
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.SHANVI,
                    text = "Cancelled. No action was taken.",
                    language = pending.decision.language,
                    actionBadge = "CANCELLED",
                    actionDetail = pending.title.removeSuffix("?"),
                    actionSuccess = false
                )
            )
        }
    }

    private suspend fun executeDecisionNow(decision: AssistantDecision, announceReply: Boolean) {
        val outcome: ActionOutcome = deviceExecutor.execute(
            decision = decision,
            installedApps = _installedApps.value,
            onCreateReminder = { title, triggerAt ->
                saveAndScheduleReminder(title, triggerAt)
            }
        )
        _telemetry.value = deviceExecutor.readTelemetry()

        if (outcome.openVisionScanner) {
            _showVisionScanner.value = true
        }

        if (outcome.needsNotificationPermission) {
            val id = localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.SHANVI,
                    text = "Notification access is currently off. Please grant explicit access in the Alerts tab so I can read your notifications.",
                    language = decision.language,
                    actionBadge = outcome.badge,
                    actionDetail = outcome.detail,
                    actionSuccess = false
                )
            )
            _currentTab.value = ShanviTab.ALERTS
            if (preferencesFlow.value.autoSpeak) {
                speakerManager.speak("Notification access is off. Please enable it in Alerts.", decision.language, id)
            }
            return
        }

        if (outcome.shouldSummarizeNotifications) {
            val items = NotificationInboxStore.notifications.value
            if (items.isEmpty()) {
                val msg = if (decision.language == "hi") {
                    "अभी कोई नई नोटिफिकेशन नहीं है।"
                } else {
                    "You have no active unread notifications right now."
                }
                val id = localRepository.insertMessage(
                    ChatMessage(
                        sender = MessageSender.SHANVI,
                        text = msg,
                        language = decision.language,
                        actionBadge = "INBOX CLEAR",
                        actionDetail = "0 active notifications",
                        actionSuccess = true
                    )
                )
                if (preferencesFlow.value.autoSpeak) {
                    speakerManager.speak(msg, decision.language, id)
                }
            } else {
                summarizeNotificationsIntoChat(items, decision.language)
            }
            return
        }

        val displayText = when {
            !announceReply && outcome.success -> "Done. ${outcome.detail}"
            !announceReply && !outcome.success -> outcome.detail
            !outcome.success -> "${decision.reply}\n\n${outcome.detail}"
            else -> decision.reply
        }

        val id = localRepository.insertMessage(
            ChatMessage(
                sender = MessageSender.SHANVI,
                text = displayText,
                language = decision.language,
                actionBadge = outcome.badge.ifBlank { null },
                actionDetail = outcome.detail.ifBlank { null },
                actionSuccess = outcome.success
            )
        )

        if (preferencesFlow.value.autoSpeak) {
            val toSpeak = if (announceReply && outcome.success) decision.spokenReply else displayText
            speakerManager.speak(toSpeak, decision.language, id)
        }
    }

    private suspend fun summarizeNotificationsIntoChat(
        items: List<CapturedNotification>,
        language: String
    ) {
        try {
            val summary = withContext(Dispatchers.IO) {
                aiRepository.summarizeNotifications(
                    notifications = items,
                    languageMode = if (language == "hi") LanguageMode.HINDI else preferencesFlow.value.languageMode,
                    onChunk = { _notificationSummary.value = it }
                )
            }
            _notificationSummary.value = summary
            val id = localRepository.insertMessage(
                ChatMessage(
                    sender = MessageSender.SHANVI,
                    text = summary,
                    language = language,
                    actionBadge = "BRIEFING · ${items.size}",
                    actionDetail = "Summarized ${items.size} active notifications",
                    actionSuccess = true
                )
            )
            if (preferencesFlow.value.autoSpeak) {
                speakerManager.speak(summary, language, id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to summarize notifications", e)
            recordError(e.localizedMessage ?: "Failed to summarize notifications.")
        }
    }

    fun summarizeNotificationsFromAlertsTab() {
        val items = NotificationInboxStore.notifications.value
        if (items.isEmpty()) {
            emitSnackbar("No active notifications to summarize.")
            return
        }
        if (_isSummarizingNotifications.value) return
        viewModelScope.launch {
            _isSummarizingNotifications.value = true
            _notificationSummary.value = null
            try {
                val langMode = preferencesFlow.value.languageMode
                val summary = withContext(Dispatchers.IO) {
                    aiRepository.summarizeNotifications(items, langMode) { partial ->
                        _notificationSummary.value = partial
                    }
                }
                _notificationSummary.value = summary
                val langCode = if (langMode == LanguageMode.HINDI) "hi" else "en"
                speakerManager.speak(summary, langCode, null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Notification briefing error", e)
                emitSnackbar(e.localizedMessage ?: "Could not generate notification briefing.")
            } finally {
                _isSummarizingNotifications.value = false
            }
        }
    }

    fun readNotificationAloud(item: CapturedNotification) {
        val text = "${item.appName}. ${item.title}. ${item.text}"
        val lang = if (text.any { it in '\u0900'..'\u097F' }) "hi" else "en"
        speakerManager.speak(text, lang, null)
    }

    fun dismissNotification(key: String) {
        NotificationInboxStore.removeByKey(key)
    }

    fun toggleSpeakMessage(message: ChatMessage) {
        if (speakerManager.isSpeaking.value && speakerManager.speakingMessageId.value == message.id) {
            speakerManager.stop()
        } else {
            speakerManager.speak(message.text, message.language, message.id)
        }
    }

    // Direct Command Hub actions
    fun toggleFlashlightDirect() {
        val outcome = deviceExecutor.setFlashlight("toggle")
        _telemetry.value = deviceExecutor.readTelemetry()
        emitSnackbar(outcome.detail)
    }

    fun openSettingDirect(settingName: String) {
        val outcome = deviceExecutor.openSetting(settingName)
        if (!outcome.success) emitSnackbar(outcome.detail)
    }

    fun openNotificationAccessSettings() {
        val outcome = deviceExecutor.openNotificationListenerSettings()
        if (!outcome.success) emitSnackbar(outcome.detail)
    }

    fun onVolumeSliderChange(fraction: Float) {
        deviceExecutor.setVolumeFraction(fraction)
        _telemetry.update { it.copy(volumeFraction = fraction) }
    }

    fun toggleMuteDirect() {
        _telemetry.value = deviceExecutor.toggleMute()
    }

    fun launchAppDirect(app: InstalledApp) {
        val outcome = deviceExecutor.launchPackage(app.packageName, app.label)
        if (!outcome.success) emitSnackbar(outcome.detail)
    }

    fun createAlarmDirect(hour: Int, minute: Int, label: String) {
        val outcome = deviceExecutor.setAlarm(hour, minute, label)
        emitSnackbar(outcome.detail)
    }

    fun openClockAlarms() {
        val outcome = deviceExecutor.showAlarms()
        if (!outcome.success) emitSnackbar(outcome.detail)
    }

    fun createTimerDirect(minutes: Int, seconds: Int, label: String) {
        val total = minutes * 60 + seconds
        val outcome = deviceExecutor.setTimer(total, label)
        emitSnackbar(outcome.detail)
    }

    fun createReminderDirect(title: String, delayMinutes: Int) {
        val clean = title.trim().ifBlank { return }
        val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
        viewModelScope.launch {
            saveAndScheduleReminder(clean, triggerAt)
            val formatted = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(triggerAt))
            emitSnackbar("Reminder set for $formatted")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !_permissions.value.hasPostNotifications) {
                _events.tryEmit(ShanviEvent.RequestPostNotificationsPermission)
            }
        }
    }

    private suspend fun saveAndScheduleReminder(title: String, triggerAtMillis: Long): Long {
        val id = localRepository.insertReminder(title, triggerAtMillis)
        ReminderScheduler.schedule(appContext, id, title, triggerAtMillis)
        return id
    }

    fun toggleReminderCompleted(item: ReminderItem) {
        viewModelScope.launch {
            val next = !item.isCompleted
            localRepository.setReminderCompleted(item.id, next)
            if (next) {
                ReminderScheduler.cancel(appContext, item.id)
            } else if (item.triggerAtMillis > System.currentTimeMillis()) {
                ReminderScheduler.schedule(appContext, item.id, item.title, item.triggerAtMillis)
            }
        }
    }

    fun deleteReminder(item: ReminderItem) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, item.id)
            localRepository.deleteReminder(item.id)
        }
    }

    fun addReminderToCalendar(item: ReminderItem) {
        val outcome = deviceExecutor.openCalendarReminder(item.title, item.triggerAtMillis)
        if (!outcome.success) emitSnackbar(outcome.detail)
    }

    fun requestClearHistory() {
        _showClearHistoryDialog.value = true
    }

    fun dismissClearHistory() {
        _showClearHistoryDialog.value = false
    }

    fun confirmClearHistory() {
        _showClearHistoryDialog.value = false
        viewModelScope.launch {
            speakerManager.stop()
            localRepository.clearMessages()
            sessionThumbnails.value = emptyMap()
            emitSnackbar("Conversation log cleared.")
        }
    }

    private suspend fun recordError(message: String) {
        _lastErrorActive.value = true
        localRepository.insertMessage(
            ChatMessage(
                sender = MessageSender.ERROR,
                text = message,
                actionBadge = "ERROR",
                actionSuccess = false
            )
        )
    }

    private fun emitSnackbar(message: String) {
        _events.tryEmit(ShanviEvent.ShowSnackbar(message))
    }

    private fun readPermissions(): PermissionSnapshot {
        val mic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        val postNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val readNotif = NotificationInboxStore.isAccessGranted(appContext)
        return PermissionSnapshot(
            hasMicrophone = mic,
            hasCamera = cam,
            hasPostNotifications = postNotif,
            hasNotificationAccess = readNotif
        )
    }

    private fun createThumbnail(source: Bitmap): Bitmap {
        val maxEdge = maxOf(source.width, source.height).coerceAtLeast(1)
        if (maxEdge <= 320) return source
        val scale = 320f / maxEdge.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    override fun onCleared() {
        voiceManager.destroy()
        speakerManager.shutdown()
        super.onCleared()
    }
}

private data class CoreDraftBundle(
    val tab: ShanviTab,
    val draft: String,
    val image: Bitmap?,
    val isThinking: Boolean,
    val lastErrorActive: Boolean
)

private data class VoicePrefsBundle(
    val voiceState: VoiceListenState,
    val isSpeaking: Boolean,
    val speakingMessageId: Long?,
    val pendingConfirmation: PendingConfirmation?,
    val preferences: UserPreferences
)

private data class DataBundle(
    val messages: List<ChatMessage>,
    val reminders: List<ReminderItem>,
    val installedApps: List<InstalledApp>,
    val appSearchQuery: String,
    val notifications: List<CapturedNotification>
)

private data class SystemBundle(
    val telemetry: DeviceTelemetry,
    val permissions: PermissionSnapshot,
    val showVision: Boolean,
    val showClear: Boolean,
    val summary: String?,
    val summarizing: Boolean
)
