package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PendingConfirmation

@Composable
fun ActionConfirmationDialog(
    pending: PendingConfirmation,
    onTargetChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onSubjectChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val accent = if (pending.isSensitive) colorScheme.secondary else colorScheme.primary
    val containerTint = if (pending.isSensitive) {
        colorScheme.secondaryContainer.copy(alpha = 0.55f)
    } else {
        colorScheme.primaryContainer.copy(alpha = 0.45f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("action_confirmation_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = colorScheme.surfaceContainer,
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.75f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = containerTint
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (pending.isSensitive) Icons.Rounded.WarningAmber else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.confirm_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = accent
                        )
                    }
                }

                Text(
                    text = pending.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface
                )

                Text(
                    text = pending.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
                )

                if (pending.supportsTargetEdit) {
                    OutlinedTextField(
                        value = pending.editableTarget,
                        onValueChange = onTargetChange,
                        label = { Text(stringResource(R.string.confirm_target_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_target_input"),
                        colors = hudTextFieldColors(accent)
                    )
                }

                if (pending.supportsSubjectEdit) {
                    OutlinedTextField(
                        value = pending.editableSubject,
                        onValueChange = onSubjectChange,
                        label = { Text(stringResource(R.string.confirm_subject_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_subject_input"),
                        colors = hudTextFieldColors(accent)
                    )
                }

                if (pending.supportsMessageEdit) {
                    OutlinedTextField(
                        value = pending.editableMessage,
                        onValueChange = onMessageChange,
                        label = { Text(stringResource(R.string.confirm_message_label)) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_message_input"),
                        colors = hudTextFieldColors(accent)
                    )
                }

                Text(
                    text = stringResource(R.string.confirm_safety_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_cancel_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colorScheme.outline)
                    ) {
                        Text(
                            text = stringResource(R.string.confirm_cancel),
                            color = colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_proceed_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = if (pending.isSensitive) colorScheme.onSecondary else colorScheme.onPrimary
                        )
                    ) {
                        Text(text = stringResource(R.string.confirm_proceed))
                    }
                }
            }
        }
    }
}

@Composable
fun ClearHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(R.string.confirm_clear_history_title),
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = stringResource(R.string.confirm_clear_history_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("clear_history_cancel")
            ) {
                Text(stringResource(R.string.confirm_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("clear_history_confirm"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.error,
                    contentColor = colorScheme.onError
                )
            ) {
                Text(stringResource(R.string.confirm_clear_action))
            }
        }
    )
}

@Composable
fun QuickAlarmDialog(
    onDismiss: () -> Unit,
    onCreate: (hour: Int, minute: Int, label: String) -> Unit
) {
    var hourText by remember { mutableStateOf("07") }
    var minuteText by remember { mutableStateOf("00") }
    var label by remember { mutableStateOf("Wake up") }
    val colorScheme = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainer,
        icon = { Icon(Icons.Rounded.Alarm, contentDescription = null, tint = colorScheme.primary) },
        title = { Text("Set Alarm (24h)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { if (it.length <= 2) hourText = it.filter(Char::isDigit) },
                        label = { Text("Hour (0-23)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = hudTextFieldColors(colorScheme.primary)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { if (it.length <= 2) minuteText = it.filter(Char::isDigit) },
                        label = { Text("Min (0-59)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = hudTextFieldColors(colorScheme.primary)
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = hudTextFieldColors(colorScheme.primary)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.confirm_cancel)) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val h = hourText.toIntOrNull()?.coerceIn(0, 23) ?: 7
                    val m = minuteText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    onCreate(h, m, label)
                    onDismiss()
                },
                modifier = Modifier.testTag("create_alarm_confirm")
            ) {
                Text("Set Alarm")
            }
        }
    )
}

@Composable
fun QuickTimerDialog(
    onDismiss: () -> Unit,
    onCreate: (minutes: Int, seconds: Int, label: String) -> Unit
) {
    var minutesText by remember { mutableStateOf("5") }
    var secondsText by remember { mutableStateOf("0") }
    var label by remember { mutableStateOf("Focus timer") }
    val colorScheme = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainer,
        icon = { Icon(Icons.Rounded.Timer, contentDescription = null, tint = colorScheme.primary) },
        title = { Text("Start Timer", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { if (it.length <= 3) minutesText = it.filter(Char::isDigit) },
                        label = { Text("Minutes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = hudTextFieldColors(colorScheme.primary)
                    )
                    OutlinedTextField(
                        value = secondsText,
                        onValueChange = { if (it.length <= 2) secondsText = it.filter(Char::isDigit) },
                        label = { Text("Seconds") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        colors = hudTextFieldColors(colorScheme.primary)
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = hudTextFieldColors(colorScheme.primary)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.confirm_cancel)) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val m = minutesText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val s = secondsText.toIntOrNull()?.coerceIn(0, 59) ?: 0
                    if (m > 0 || s > 0) {
                        onCreate(m, s, label)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("create_timer_confirm")
            ) {
                Text("Start")
            }
        }
    )
}

@Composable
fun QuickReminderDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, delayMinutes: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var delayText by remember { mutableStateOf("15") }
    val colorScheme = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surfaceContainer,
        icon = {
            Icon(
                Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = colorScheme.secondary
            )
        },
        title = { Text("New Reminder", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What should I remind you?") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_title_input"),
                    colors = hudTextFieldColors(colorScheme.primary)
                )
                OutlinedTextField(
                    value = delayText,
                    onValueChange = { if (it.length <= 4) delayText = it.filter(Char::isDigit) },
                    label = { Text("In how many minutes?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    colors = hudTextFieldColors(colorScheme.primary)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 30, 60).forEach { mins ->
                        OutlinedButton(
                            onClick = { delayText = mins.toString() },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colorScheme.outline)
                        ) {
                            Text("${mins}m", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.confirm_cancel)) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = title.trim()
                    val mins = delayText.toIntOrNull()?.coerceAtLeast(1) ?: 15
                    if (clean.isNotBlank()) {
                        onCreate(clean, mins)
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("create_reminder_confirm")
            ) {
                Text("Save")
            }
        }
    )
}

@Composable
private fun hudTextFieldColors(accent: androidx.compose.ui.graphics.Color) =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedLabelColor = accent,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = accent,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
    )
