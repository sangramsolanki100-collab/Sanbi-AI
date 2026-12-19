package com.example.model

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

enum class ShanviTab {
    CORE,
    COMMAND,
    ALERTS,
    SYSTEM
}

enum class CoreState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    AWAITING_CONFIRM,
    ERROR
}

enum class LanguageMode(val code: String, val speechLocale: String) {
    AUTO("auto", "en-IN"),
    ENGLISH("en", "en-IN"),
    HINDI("hi", "hi-IN");

    companion object {
        fun fromCode(code: String?): LanguageMode =
            entries.firstOrNull { it.code == code } ?: AUTO
    }
}

enum class ActionType {
    NONE,
    OPEN_APP,
    SET_ALARM,
    SHOW_ALARMS,
    SET_TIMER,
    SET_REMINDER,
    OPEN_SETTING,
    TOGGLE_FLASHLIGHT,
    SET_VOLUME,
    MAKE_CALL,
    SEND_SMS,
    SEND_WHATSAPP,
    SEND_EMAIL,
    READ_NOTIFICATIONS,
    WEB_SEARCH,
    OPEN_URL,
    NAVIGATE,
    GET_BATTERY_STATUS,
    GET_TIME_DATE,
    OPEN_CAMERA_VISION,
    PLAY_MEDIA_SEARCH;

    companion object {
        fun fromWire(value: String?): ActionType =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: NONE
    }
}

@Immutable
data class AssistantDecision(
    val reply: String,
    val spokenReply: String,
    val language: String,
    val actionType: ActionType = ActionType.NONE,
    val requiresConfirmation: Boolean = false,
    val confirmationSummary: String = "",
    val appName: String = "",
    val contactOrTarget: String = "",
    val messageBody: String = "",
    val subject: String = "",
    val hour: Int = -1,
    val minute: Int = -1,
    val durationSeconds: Int = 0,
    val delayMinutes: Int = 0,
    val title: String = "",
    val settingName: String = "",
    val toggleState: String = "",
    val query: String = ""
)

@Immutable
data class ActionOutcome(
    val success: Boolean,
    val badge: String,
    val detail: String,
    val needsNotificationPermission: Boolean = false,
    val openVisionScanner: Boolean = false,
    val shouldSummarizeNotifications: Boolean = false
)

@Immutable
data class PendingConfirmation(
    val decision: AssistantDecision,
    val title: String,
    val description: String,
    val isSensitive: Boolean,
    val editableTarget: String = decision.contactOrTarget,
    val editableMessage: String = decision.messageBody,
    val editableSubject: String = decision.subject,
    val supportsTargetEdit: Boolean = false,
    val supportsMessageEdit: Boolean = false,
    val supportsSubjectEdit: Boolean = false
)

enum class MessageSender {
    USER,
    SHANVI,
    ERROR
}

@Immutable
data class ChatMessage(
    val id: Long = 0,
    val sender: MessageSender,
    val text: String,
    val language: String = "en",
    val actionBadge: String? = null,
    val actionDetail: String? = null,
    val actionSuccess: Boolean = true,
    val timestampMillis: Long = System.currentTimeMillis(),
    val hasImage: Boolean = false,
    val thumbnail: Bitmap? = null
)

@Immutable
data class ReminderItem(
    val id: Long = 0,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

@Immutable
data class CapturedNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val postTimeMillis: Long
)

@Immutable
data class DeviceTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isOnline: Boolean = true,
    val isFlashlightOn: Boolean = false,
    val hasFlashlight: Boolean = false,
    val volumeFraction: Float = 0.6f,
    val deviceModel: String = ""
)

@Immutable
data class PermissionSnapshot(
    val hasMicrophone: Boolean = false,
    val hasCamera: Boolean = false,
    val hasPostNotifications: Boolean = true,
    val hasNotificationAccess: Boolean = false
)

@Immutable
data class UserPreferences(
    val languageMode: LanguageMode = LanguageMode.AUTO,
    val autoSpeak: Boolean = true,
    val speechRate: Float = 1.0f,
    val confirmSystemActions: Boolean = false
)
