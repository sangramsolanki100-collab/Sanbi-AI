package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LanguageMode
import com.example.ui.components.HudPanel
import com.example.ui.theme.LocalShanviColors
import com.example.viewmodel.ShanviUiState
import java.util.Locale

@Composable
fun SystemScreen(
    uiState: ShanviUiState,
    onBackToCore: () -> Unit,
    onSelectLanguage: (LanguageMode) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onToggleConfirmSystem: (Boolean) -> Unit,
    onRequestMic: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestPostNotifications: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToCore)

    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current
    val prefs = uiState.preferences
    val perms = uiState.permissions

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .statusBarsPadding()
                .testTag("system_settings_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.system_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.system_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Language & Voice
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_voice_lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.primary
                    )
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LanguageOptionButton(
                                    label = stringResource(R.string.lang_auto),
                                    selected = prefs.languageMode == LanguageMode.AUTO,
                                    onClick = { onSelectLanguage(LanguageMode.AUTO) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lang_option_auto")
                                )
                                LanguageOptionButton(
                                    label = stringResource(R.string.lang_en),
                                    selected = prefs.languageMode == LanguageMode.ENGLISH,
                                    onClick = { onSelectLanguage(LanguageMode.ENGLISH) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lang_option_en")
                                )
                                LanguageOptionButton(
                                    label = stringResource(R.string.lang_hi),
                                    selected = prefs.languageMode == LanguageMode.HINDI,
                                    onClick = { onSelectLanguage(LanguageMode.HINDI) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("lang_option_hi")
                                )
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.pref_auto_speak),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.pref_auto_speak_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = prefs.autoSpeak,
                                    onCheckedChange = onToggleAutoSpeak,
                                    modifier = Modifier.testTag("pref_auto_speak_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colorScheme.onPrimary,
                                        checkedTrackColor = colorScheme.primary
                                    )
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.pref_speech_rate),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.2fx", prefs.speechRate),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = prefs.speechRate,
                                    onValueChange = onSpeechRateChange,
                                    valueRange = 0.75f..1.5f,
                                    steps = 5,
                                    colors = SliderDefaults.colors(
                                        thumbColor = colorScheme.primary,
                                        activeTrackColor = colorScheme.primary,
                                        inactiveTrackColor = colorScheme.surfaceContainerHighest
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Safety guardrails
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_safety),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.primary
                    )
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = extended.online,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.pref_confirm_sensitive),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.pref_confirm_sensitive_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(active = true)
                            }

                            HorizontalDivider(color = colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.pref_confirm_system),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.pref_confirm_system_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = prefs.confirmSystemActions,
                                    onCheckedChange = onToggleConfirmSystem,
                                    modifier = Modifier.testTag("pref_confirm_system_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colorScheme.onSecondary,
                                        checkedTrackColor = colorScheme.secondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Permissions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_permissions),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.primary
                    )
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            PermissionRow(
                                icon = Icons.Rounded.Mic,
                                title = stringResource(R.string.perm_mic),
                                description = stringResource(R.string.perm_mic_desc),
                                granted = perms.hasMicrophone,
                                actionLabel = stringResource(R.string.btn_grant),
                                onAction = onRequestMic
                            )
                            HorizontalDivider(
                                color = colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            PermissionRow(
                                icon = Icons.Rounded.CameraAlt,
                                title = stringResource(R.string.perm_camera),
                                description = stringResource(R.string.perm_camera_desc),
                                granted = perms.hasCamera,
                                actionLabel = stringResource(R.string.btn_grant),
                                onAction = onRequestCamera
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                HorizontalDivider(
                                    color = colorScheme.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                PermissionRow(
                                    icon = Icons.Rounded.NotificationsActive,
                                    title = stringResource(R.string.perm_post_notif),
                                    description = stringResource(R.string.perm_post_notif_desc),
                                    granted = perms.hasPostNotifications,
                                    actionLabel = stringResource(R.string.btn_grant),
                                    onAction = onRequestPostNotifications
                                )
                            }
                            HorizontalDivider(
                                color = colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            PermissionRow(
                                icon = Icons.Rounded.NotificationsNone,
                                title = stringResource(R.string.perm_read_notif),
                                description = stringResource(R.string.perm_read_notif_desc),
                                granted = perms.hasNotificationAccess,
                                actionLabel = stringResource(R.string.btn_open_settings),
                                alwaysShowAction = true,
                                onAction = onOpenNotificationAccess
                            )
                        }
                    }
                }
            }

            // Data & AI Engine
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.section_data),
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.primary
                    )
                    HudPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.engine_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.engine_card_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onRequestClearHistory,
                                enabled = uiState.messages.isNotEmpty(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("clear_conversation_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colorScheme.error.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = stringResource(R.string.btn_clear_log),
                                    color = colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun LanguageOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (selected) colorScheme.primary else colorScheme.outlineVariant
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    alwaysShowAction: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface
                )
                StatusPill(active = granted)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        if (!granted || alwaysShowAction) {
            TextButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun StatusPill(active: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) extended.onlineContainer else colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = stringResource(if (active) R.string.status_granted else R.string.status_denied),
            style = MaterialTheme.typography.labelSmall,
            color = if (active) extended.online else colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
