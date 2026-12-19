package com.example.device

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.example.model.ActionOutcome
import com.example.model.ActionType
import com.example.model.AssistantDecision
import com.example.model.DeviceTelemetry
import com.example.model.InstalledApp
import com.example.model.PendingConfirmation
import com.example.service.NotificationInboxStore
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AssistantActionPolicy {
    private val alwaysSensitiveActions = setOf(
        ActionType.MAKE_CALL,
        ActionType.SEND_SMS,
        ActionType.SEND_WHATSAPP,
        ActionType.SEND_EMAIL,
        ActionType.OPEN_URL
    )

    private val sensitiveSettings = setOf("airplane", "dnd")

    fun isAlwaysSensitive(decision: AssistantDecision): Boolean {
        if (decision.actionType in alwaysSensitiveActions) return true
        if (decision.actionType == ActionType.OPEN_SETTING && decision.settingName in sensitiveSettings) {
            return true
        }
        return false
    }

    fun shouldConfirm(decision: AssistantDecision, confirmSystemActions: Boolean): Boolean {
        if (decision.actionType == ActionType.NONE ||
            decision.actionType == ActionType.GET_BATTERY_STATUS ||
            decision.actionType == ActionType.GET_TIME_DATE ||
            decision.actionType == ActionType.OPEN_CAMERA_VISION
        ) {
            return false
        }
        if (isAlwaysSensitive(decision)) return true
        if (decision.requiresConfirmation) return true
        return confirmSystemActions
    }

    fun buildConfirmation(decision: AssistantDecision): PendingConfirmation {
        val sensitive = isAlwaysSensitive(decision)
        val (title, defaultDesc) = when (decision.actionType) {
            ActionType.MAKE_CALL -> "Open dialer for call?" to
                "Prepare to call ${decision.contactOrTarget.ifBlank { "this number" }} in the Phone dialer."
            ActionType.SEND_SMS -> "Prepare SMS message?" to
                "Review recipient and message before opening your SMS app."
            ActionType.SEND_WHATSAPP -> "Prepare WhatsApp message?" to
                "Review recipient and message before opening WhatsApp."
            ActionType.SEND_EMAIL -> "Compose email draft?" to
                "Review recipient, subject, and message before opening your email app."
            ActionType.OPEN_URL -> "Open external website?" to
                "Open ${decision.query.ifBlank { decision.contactOrTarget }} in your browser."
            ActionType.OPEN_SETTING -> "Open ${decision.settingName.replaceFirstChar { it.uppercase() }} settings?" to
                "Navigate to Android system settings for ${decision.settingName}."
            ActionType.SET_ALARM -> "Set alarm?" to
                "Set an alarm for ${formatClock(decision.hour, decision.minute)}."
            ActionType.SET_TIMER -> "Start timer?" to
                "Start a timer for ${formatDuration(decision.durationSeconds)}."
            ActionType.SET_REMINDER -> "Save reminder?" to
                "Schedule a local reminder: ${decision.title.ifBlank { "Reminder" }}."
            ActionType.TOGGLE_FLASHLIGHT -> "Toggle flashlight?" to
                "Turn flashlight ${decision.toggleState.ifBlank { "toggle" }}."
            ActionType.OPEN_APP -> "Open ${decision.appName.ifBlank { "app" }}?" to
                "Launch ${decision.appName.ifBlank { "the requested app" }}."
            else -> "Confirm action?" to "Proceed with ${decision.actionType.name.lowercase().replace('_', ' ')}?"
        }

        val supportsTarget = decision.actionType in setOf(
            ActionType.MAKE_CALL,
            ActionType.SEND_SMS,
            ActionType.SEND_WHATSAPP,
            ActionType.SEND_EMAIL
        )
        val supportsMessage = decision.actionType in setOf(
            ActionType.SEND_SMS,
            ActionType.SEND_WHATSAPP,
            ActionType.SEND_EMAIL
        )
        val supportsSubject = decision.actionType == ActionType.SEND_EMAIL

        return PendingConfirmation(
            decision = decision,
            title = title,
            description = decision.confirmationSummary.ifBlank { defaultDesc },
            isSensitive = sensitive,
            editableTarget = decision.contactOrTarget,
            editableMessage = decision.messageBody,
            editableSubject = decision.subject,
            supportsTargetEdit = supportsTarget,
            supportsMessageEdit = supportsMessage,
            supportsSubjectEdit = supportsSubject
        )
    }

    private fun formatClock(hour: Int, minute: Int): String {
        if (hour !in 0..23 || minute !in 0..59) return "the requested time"
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    private fun formatDuration(seconds: Int): String {
        if (seconds <= 0) return "0s"
        val mins = seconds / 60
        val rem = seconds % 60
        return when {
            mins > 0 && rem > 0 -> "${mins}m ${rem}s"
            mins > 0 -> "${mins}m"
            else -> "${rem}s"
        }
    }
}

class DeviceActionExecutor(private val context: Context) {

    private var flashlightOn: Boolean = false
    private var lastNonZeroVolume: Int = 5

    fun loadInstalledApps(): List<InstalledApp> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seen = HashSet<String>()
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            val iconBitmap = runCatching {
                info.loadIcon(pm).toBitmap(width = 72, height = 72).asImageBitmap()
            }.getOrNull()
            InstalledApp(packageName = pkg, label = label, icon = iconBitmap)
        }.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val battery = batteryManager
            ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 }
            ?: 100
        val charging = batteryManager?.isCharging ?: false

        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = connectivity?.activeNetwork
        val caps = connectivity?.getNetworkCapabilities(network)
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val maxVol = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 10
        val curVol = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 5
        if (curVol > 0) lastNonZeroVolume = curVol

        return DeviceTelemetry(
            batteryPercent = battery,
            isCharging = charging,
            isOnline = online,
            isFlashlightOn = flashlightOn,
            hasFlashlight = findFlashCameraId() != null,
            volumeFraction = curVol.toFloat() / maxVol.toFloat(),
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        )
    }

    suspend fun execute(
        decision: AssistantDecision,
        installedApps: List<InstalledApp>,
        onCreateReminder: suspend (title: String, triggerAtMillis: Long) -> Long
    ): ActionOutcome {
        return when (decision.actionType) {
            ActionType.NONE -> ActionOutcome(true, "", "")
            ActionType.OPEN_APP -> openAppByName(decision.appName, installedApps)
            ActionType.SET_ALARM -> setAlarm(decision.hour, decision.minute, decision.title)
            ActionType.SHOW_ALARMS -> showAlarms()
            ActionType.SET_TIMER -> setTimer(decision.durationSeconds, decision.title)
            ActionType.SET_REMINDER -> createReminder(decision, onCreateReminder)
            ActionType.OPEN_SETTING -> openSetting(decision.settingName)
            ActionType.TOGGLE_FLASHLIGHT -> setFlashlight(decision.toggleState)
            ActionType.SET_VOLUME -> adjustVolume(decision.toggleState, decision.durationSeconds)
            ActionType.MAKE_CALL -> openDialer(decision.contactOrTarget)
            ActionType.SEND_SMS -> openSmsComposer(decision.contactOrTarget, decision.messageBody)
            ActionType.SEND_WHATSAPP -> openWhatsApp(decision.contactOrTarget, decision.messageBody)
            ActionType.SEND_EMAIL -> openEmailComposer(
                decision.contactOrTarget,
                decision.subject,
                decision.messageBody
            )
            ActionType.READ_NOTIFICATIONS -> checkNotifications()
            ActionType.WEB_SEARCH -> openWebSearch(decision.query)
            ActionType.OPEN_URL -> openUrl(decision.query.ifBlank { decision.contactOrTarget })
            ActionType.NAVIGATE -> openNavigation(decision.query)
            ActionType.GET_BATTERY_STATUS -> {
                val t = readTelemetry()
                val status = if (t.isCharging) "Charging" else "On battery"
                ActionOutcome(true, "BATTERY · ${t.batteryPercent}%", status)
            }
            ActionType.GET_TIME_DATE -> {
                val formatted = SimpleDateFormat("hh:mm a · EEE, dd MMM", Locale.getDefault()).format(Date())
                ActionOutcome(true, "CLOCK SYNC", formatted)
            }
            ActionType.OPEN_CAMERA_VISION -> ActionOutcome(
                success = true,
                badge = "OPTICAL SCANNER",
                detail = "Camera vision opened.",
                openVisionScanner = true
            )
            ActionType.PLAY_MEDIA_SEARCH -> playMediaSearch(decision.query)
        }
    }

    fun launchPackage(packageName: String, label: String): ActionOutcome {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ActionOutcome(false, "LAUNCH FAILED", "$label cannot be opened.")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return launchSafely(intent, "LAUNCHED", label)
    }

    fun openAppByName(rawName: String, installedApps: List<InstalledApp>): ActionOutcome {
        val query = rawName.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) {
            return ActionOutcome(false, "APP NOT SPECIFIED", "Tell me which app you want to open.")
        }

        val apps = installedApps.ifEmpty { loadInstalledApps() }
        val exact = apps.firstOrNull { it.label.equals(query, ignoreCase = true) }
        val startsWith = exact ?: apps.firstOrNull { it.label.lowercase(Locale.getDefault()).startsWith(query) }
        val contains = startsWith ?: apps.firstOrNull {
            it.label.lowercase(Locale.getDefault()).contains(query) ||
                it.packageName.lowercase(Locale.getDefault()).contains(query)
        }

        if (contains != null) {
            return launchPackage(contains.packageName, contains.label)
        }
        return ActionOutcome(false, "APP NOT FOUND", "Could not find \"$rawName\" installed on this device.")
    }

    fun setAlarm(hour: Int, minute: Int, label: String): ActionOutcome {
        if (hour !in 0..23 || minute !in 0..59) {
            return ActionOutcome(false, "ALARM NEEDS TIME", "Please specify an exact hour and minute.")
        }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Shanvi Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val formatted = formatTime(hour, minute)
        return launchSafely(intent, "ALARM · $formatted", label.ifBlank { "Sent to Clock app" })
    }

    fun showAlarms(): ActionOutcome {
        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "CLOCK APP", "Opened alarms list.")
    }

    fun setTimer(durationSeconds: Int, label: String): ActionOutcome {
        if (durationSeconds <= 0) {
            return ActionOutcome(false, "TIMER NEEDS DURATION", "Please specify how long the timer should run.")
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Shanvi Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "TIMER · ${formatDuration(durationSeconds)}", label.ifBlank { "Sent to Clock app" })
    }

    private suspend fun createReminder(
        decision: AssistantDecision,
        onCreateReminder: suspend (title: String, triggerAtMillis: Long) -> Long
    ): ActionOutcome {
        val title = decision.title.ifBlank { decision.query.ifBlank { "Reminder" } }
        val triggerAt = computeReminderTime(decision.delayMinutes, decision.hour, decision.minute)
        onCreateReminder(title, triggerAt)
        val formatted = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(triggerAt))
        return ActionOutcome(true, "REMINDER SAVED", "$title · $formatted")
    }

    fun openCalendarReminder(title: String, triggerAtMillis: Long): ActionOutcome {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, triggerAtMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, triggerAtMillis + 30 * 60_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "CALENDAR", "Opened event draft for $title.")
    }

    fun openSetting(settingName: String): ActionOutcome {
        val key = settingName.lowercase(Locale.US)
        val action = when (key) {
            "wifi", "wi-fi", "internet" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "audio" -> Settings.ACTION_SOUND_SETTINGS
            "volume" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_VOLUME
            } else {
                Settings.ACTION_SOUND_SETTINGS
            }
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "airplane", "flight" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "dnd", "do not disturb" -> Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "apps", "applications" -> Settings.ACTION_APPLICATION_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            "date", "time" -> Settings.ACTION_DATE_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "notifications" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val pretty = key.ifBlank { "system" }.replaceFirstChar { it.uppercase() }
        return launchSafely(intent, "SETTINGS · $pretty", "Opened Android $pretty settings.")
    }

    fun openNotificationListenerSettings(): ActionOutcome {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "NOTIFICATION ACCESS", "Opened Android Notification Access settings.")
    }

    fun setFlashlight(state: String): ActionOutcome {
        val cameraId = findFlashCameraId()
            ?: return ActionOutcome(false, "NO FLASHLIGHT", "No camera flash hardware detected on this device.")
        val target = when (state.lowercase(Locale.US)) {
            "on", "enable", "true" -> true
            "off", "disable", "false" -> false
            else -> !flashlightOn
        }
        return runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            manager.setTorchMode(cameraId, target)
            flashlightOn = target
            ActionOutcome(
                success = true,
                badge = if (target) "TORCH · ON" else "TORCH · OFF",
                detail = if (target) "Flashlight turned on." else "Flashlight turned off."
            )
        }.getOrElse { e ->
            ActionOutcome(false, "TORCH ERROR", e.localizedMessage ?: "Could not toggle flashlight.")
        }
    }

    fun adjustVolume(mode: String, percent: Int = 0): ActionOutcome {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return ActionOutcome(false, "AUDIO ERROR", "Audio service unavailable.")
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current > 0) lastNonZeroVolume = current

        val newVol = when (mode.lowercase(Locale.US)) {
            "up", "increase" -> (current + (maxVol / 6).coerceAtLeast(1)).coerceAtMost(maxVol)
            "down", "decrease" -> (current - (maxVol / 6).coerceAtLeast(1)).coerceAtLeast(0)
            "mute" -> 0
            "unmute" -> lastNonZeroVolume.coerceIn(1, maxVol)
            "max", "full" -> maxVol
            "set" -> ((percent.coerceIn(0, 100) / 100f) * maxVol).toInt().coerceIn(0, maxVol)
            else -> current
        }
        return runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, AudioManager.FLAG_SHOW_UI)
            val pct = ((newVol.toFloat() / maxVol.toFloat()) * 100).toInt()
            ActionOutcome(true, "VOLUME · $pct%", "Media volume set to $pct%.")
        }.getOrElse { e ->
            ActionOutcome(false, "VOLUME ERROR", e.localizedMessage ?: "Unable to change volume.")
        }
    }

    fun setVolumeFraction(fraction: Float) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * maxVol).toInt().coerceIn(0, maxVol)
        if (target > 0) lastNonZeroVolume = target
        runCatching {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun toggleMute(): DeviceTelemetry {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio != null) {
            val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val target = if (current == 0) lastNonZeroVolume.coerceIn(1, maxVol) else 0
            if (current > 0) lastNonZeroVolume = current
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
        }
        return readTelemetry()
    }

    private fun openDialer(target: String): ActionOutcome {
        val cleaned = target.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleaned.isBlank()) {
            return ActionOutcome(
                false,
                "NUMBER NEEDED",
                "Enter a phone number in the confirmation box to dial \"$target\"."
            )
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(cleaned)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "DIALER READY", "Loaded $cleaned in Phone app.")
    }

    private fun openSmsComposer(target: String, body: String): ActionOutcome {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(target.trim())}")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "SMS DRAFT", "Opened messaging app for ${target.ifBlank { "recipient" }}.")
    }

    private fun openWhatsApp(target: String, body: String): ActionOutcome {
        val digits = target.filter { it.isDigit() }
        val encodedBody = URLEncoder.encode(body, "UTF-8")
        val uri = if (digits.isNotBlank()) {
            Uri.parse("https://wa.me/$digits?text=$encodedBody")
        } else {
            Uri.parse("https://wa.me/?text=$encodedBody")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "WHATSAPP DRAFT", "Prepared WhatsApp message.")
    }

    private fun openEmailComposer(target: String, subject: String, body: String): ActionOutcome {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (target.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(target.trim()))
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "EMAIL DRAFT", "Opened email app.")
    }

    private fun checkNotifications(): ActionOutcome {
        if (!NotificationInboxStore.isAccessGranted(context)) {
            return ActionOutcome(
                success = false,
                badge = "PERMISSION NEEDED",
                detail = "Enable Notification Access in Alerts to let Shanvi read notifications.",
                needsNotificationPermission = true
            )
        }
        NotificationInboxStore.refreshIfConnected()
        return ActionOutcome(
            success = true,
            badge = "NOTIFICATIONS",
            detail = "Checking active notifications…",
            shouldSummarizeNotifications = true
        )
    }

    private fun openWebSearch(query: String): ActionOutcome {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "WEB SEARCH", query)
    }

    private fun openUrl(rawUrl: String): ActionOutcome {
        val trimmed = rawUrl.trim()
        val normalized = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://")
            trimmed.contains('.') -> "https://$trimmed"
            else -> return ActionOutcome(false, "INVALID URL", "Could not recognize a valid web address.")
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "BROWSER", normalized)
    }

    private fun openNavigation(destination: String): ActionOutcome {
        val encoded = Uri.encode(destination.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(intent, "NAVIGATION", destination)
    }

    private fun playMediaSearch(query: String): ActionOutcome {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(android.app.SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val result = runCatching { context.startActivity(intent) }
        if (result.isSuccess) {
            return ActionOutcome(true, "MEDIA SEARCH", query)
        }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafely(web, "MEDIA SEARCH", query)
    }

    private fun findFlashCameraId(): String? {
        return runCatching {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    private fun computeReminderTime(delayMinutes: Int, hour: Int, minute: Int): Long {
        val now = System.currentTimeMillis()
        if (delayMinutes > 0) {
            return now + delayMinutes * 60_000L
        }
        if (hour in 0..23 && minute in 0..59) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= now) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
        return now + 15 * 60_000L
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(cal.time)
    }

    private fun formatDuration(seconds: Int): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return buildList {
            if (h > 0) add("${h}h")
            if (m > 0) add("${m}m")
            if (s > 0 || isEmpty()) add("${s}s")
        }.joinToString(" ")
    }

    private fun launchSafely(intent: Intent, badge: String, detail: String): ActionOutcome {
        return runCatching {
            context.startActivity(intent)
            ActionOutcome(true, badge, detail)
        }.getOrElse {
            ActionOutcome(false, "NO APP AVAILABLE", "No compatible Android app is installed to handle this action.")
        }
    }
}
