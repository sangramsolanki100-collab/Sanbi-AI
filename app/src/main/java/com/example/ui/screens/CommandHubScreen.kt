package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.InstalledApp
import com.example.model.ReminderItem
import com.example.ui.components.HudPanel
import com.example.ui.components.QuickAlarmDialog
import com.example.ui.components.QuickReminderDialog
import com.example.ui.components.QuickTimerDialog
import com.example.ui.theme.LocalShanviColors
import com.example.viewmodel.ShanviUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CommandHubScreen(
    uiState: ShanviUiState,
    onBackToCore: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenSetting: (String) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onCreateAlarm: (Int, Int, String) -> Unit,
    onCreateTimer: (Int, Int, String) -> Unit,
    onCreateReminder: (String, Int) -> Unit,
    onOpenClock: () -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onAddReminderToCalendar: (ReminderItem) -> Unit,
    onAppSearchChange: (String) -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToCore)

    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current
    var showAlarmDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(uiState.installedApps, uiState.appSearchQuery) {
        val q = uiState.appSearchQuery.trim()
        if (q.isEmpty()) uiState.installedApps
        else uiState.installedApps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }
    val appRows = remember(filteredApps) { filteredApps.chunked(4) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .statusBarsPadding()
                .testTag("command_hub_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.command_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.command_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.telemetry.deviceModel.ifBlank { "Android Device" },
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "BAT ${uiState.telemetry.batteryPercent}% · " +
                                    if (uiState.telemetry.isOnline) "ONLINE" else "OFFLINE",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (uiState.telemetry.isOnline) extended.online else colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Quick device controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.section_quick_controls))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlTile(
                            label = stringResource(R.string.ctrl_flashlight),
                            subtitle = if (uiState.telemetry.isFlashlightOn) "ON" else "OFF",
                            icon = if (uiState.telemetry.isFlashlightOn) {
                                Icons.Rounded.FlashlightOn
                            } else {
                                Icons.Rounded.FlashlightOff
                            },
                            active = uiState.telemetry.isFlashlightOn,
                            onClick = onToggleFlashlight,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_flashlight")
                        )
                        ControlTile(
                            label = stringResource(R.string.ctrl_wifi),
                            subtitle = "Panel",
                            icon = Icons.Rounded.Wifi,
                            onClick = { onOpenSetting("wifi") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_wifi")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlTile(
                            label = stringResource(R.string.ctrl_bluetooth),
                            subtitle = "Devices",
                            icon = Icons.Rounded.Bluetooth,
                            onClick = { onOpenSetting("bluetooth") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_bluetooth")
                        )
                        ControlTile(
                            label = stringResource(R.string.ctrl_display),
                            subtitle = "Brightness",
                            icon = Icons.Rounded.BrightnessMedium,
                            onClick = { onOpenSetting("display") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_display")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlTile(
                            label = stringResource(R.string.ctrl_sound),
                            subtitle = "Audio",
                            icon = Icons.Rounded.GraphicEq,
                            onClick = { onOpenSetting("sound") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_sound")
                        )
                        ControlTile(
                            label = stringResource(R.string.ctrl_battery),
                            subtitle = "${uiState.telemetry.batteryPercent}%",
                            icon = Icons.Rounded.BatterySaver,
                            onClick = { onOpenSetting("battery") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_battery")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ControlTile(
                            label = stringResource(R.string.ctrl_location),
                            subtitle = "GPS",
                            icon = Icons.Rounded.LocationOn,
                            onClick = { onOpenSetting("location") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_location")
                        )
                        ControlTile(
                            label = stringResource(R.string.ctrl_settings),
                            subtitle = "Android",
                            icon = Icons.Rounded.Settings,
                            onClick = { onOpenSetting("general") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ctrl_settings")
                        )
                    }

                    // Volume slider card
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier.testTag("volume_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.telemetry.volumeFraction <= 0.01f) {
                                        Icons.Rounded.VolumeOff
                                    } else {
                                        Icons.Rounded.VolumeUp
                                    },
                                    contentDescription = stringResource(R.string.cd_mute_volume),
                                    tint = colorScheme.primary
                                )
                            }
                            Slider(
                                value = uiState.telemetry.volumeFraction,
                                onValueChange = onVolumeChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("volume_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = colorScheme.primary,
                                    activeTrackColor = colorScheme.primary,
                                    inactiveTrackColor = colorScheme.surfaceContainerHighest
                                )
                            )
                            Text(
                                text = "${(uiState.telemetry.volumeFraction * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }

            // Alarms & Reminders
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(R.string.section_schedule))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickActionButton(
                            label = stringResource(R.string.btn_new_alarm),
                            icon = Icons.Rounded.Alarm,
                            onClick = { showAlarmDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_alarm_button")
                        )
                        QuickActionButton(
                            label = stringResource(R.string.btn_new_timer),
                            icon = Icons.Rounded.Timer,
                            onClick = { showTimerDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_timer_button")
                        )
                        QuickActionButton(
                            label = stringResource(R.string.btn_new_reminder),
                            icon = Icons.Rounded.NotificationsActive,
                            onClick = { showReminderDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_reminder_button")
                        )
                        QuickActionButton(
                            label = stringResource(R.string.btn_open_clock),
                            icon = Icons.Rounded.Schedule,
                            onClick = onOpenClock,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_clock_button")
                        )
                    }

                    if (uiState.reminders.isEmpty()) {
                        HudPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_reminders_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.empty_reminders_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.reminders.forEach { reminder ->
                                ReminderRow(
                                    item = reminder,
                                    onToggle = { onToggleReminder(reminder) },
                                    onAddToCalendar = { onAddReminderToCalendar(reminder) },
                                    onDelete = { onDeleteReminder(reminder) }
                                )
                            }
                        }
                    }
                }
            }

            // Installed apps section header & search
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("${stringResource(R.string.section_apps)} · ${filteredApps.size}")
                    OutlinedTextField(
                        value = uiState.appSearchQuery,
                        onValueChange = onAppSearchChange,
                        placeholder = { Text(stringResource(R.string.search_apps_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colorScheme.primary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_apps_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colorScheme.outline,
                            focusedContainerColor = colorScheme.surfaceContainer,
                            unfocusedContainerColor = colorScheme.surfaceContainer
                        )
                    )
                }
            }

            if (appRows.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.empty_apps_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
            } else {
                items(appRows, key = { row -> row.first().packageName }) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { app ->
                            AppLauncherTile(
                                app = app,
                                onClick = { onLaunchApp(app) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showAlarmDialog) {
        QuickAlarmDialog(onDismiss = { showAlarmDialog = false }, onCreate = onCreateAlarm)
    }
    if (showTimerDialog) {
        QuickTimerDialog(onDismiss = { showTimerDialog = false }, onCreate = onCreateTimer)
    }
    if (showReminderDialog) {
        QuickReminderDialog(onDismiss = { showReminderDialog = false }, onCreate = onCreateReminder)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun ControlTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (active) {
            colorScheme.secondaryContainer.copy(alpha = 0.72f)
        } else {
            colorScheme.surfaceContainer.copy(alpha = 0.9f)
        },
        border = BorderStroke(
            1.dp,
            if (active) colorScheme.secondary.copy(alpha = 0.8f) else colorScheme.outline.copy(alpha = 0.55f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) colorScheme.secondary else colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) colorScheme.secondary else colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReminderRow(
    item: ReminderItem,
    onToggle: () -> Unit,
    onAddToCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val timeText = remember(item.triggerAtMillis) {
        SimpleDateFormat("EEE, dd MMM · hh:mm a", Locale.getDefault()).format(Date(item.triggerAtMillis))
    }
    HudPanel(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (item.isCompleted) {
            colorScheme.outlineVariant
        } else {
            colorScheme.secondary.copy(alpha = 0.45f)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkedColor = colorScheme.primary,
                    uncheckedColor = colorScheme.outline
                )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.isCompleted) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
            }
            IconButton(onClick = onAddToCalendar) {
                Icon(
                    imageVector = Icons.Rounded.Event,
                    contentDescription = stringResource(R.string.cd_add_calendar),
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_reminder),
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun AppLauncherTile(
    app: InstalledApp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colorScheme.surfaceContainerHigh)
        ) {
            if (app.icon != null) {
                Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.label,
                    tint = colorScheme.primary
                )
            }
        }
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
