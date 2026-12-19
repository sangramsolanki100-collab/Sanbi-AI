package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.CoreState
import com.example.model.LanguageMode
import com.example.model.MessageSender
import com.example.ui.components.HudPanel
import com.example.ui.components.ShanviCoreOrb
import com.example.ui.theme.LocalShanviColors
import com.example.viewmodel.ShanviUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val StarterCommandsEn = listOf(
    "Set alarm for 7 AM",
    "Open YouTube",
    "Flashlight on",
    "मेरा दिन प्लान करो",
    "Read notifications",
    "Call Mom"
)

private val StarterCommandsHi = listOf(
    "सुबह 7 बजे का अलार्म लगाओ",
    "YouTube खोलो",
    "टॉर्च चालू करो",
    "नोटिफिकेशन पढ़ो",
    "आज की बड़ी तकनीक खबर क्या है?",
    "15 मिनट का टाइमर लगाओ"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoreScreen(
    uiState: ShanviUiState,
    onOrbOrMicClick: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onQuickPromptClick: (String) -> Unit,
    onOpenVisionClick: () -> Unit,
    onRemoveImageClick: () -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onToggleSpeakMessage: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current
    val hasMessages = uiState.messages.isNotEmpty()
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isThinking) {
        val total = uiState.messages.size + if (uiState.isThinking) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val orbCd = when (uiState.coreState) {
        CoreState.LISTENING -> stringResource(R.string.cd_core_orb_listening)
        CoreState.SPEAKING -> stringResource(R.string.cd_core_orb_speaking)
        else -> stringResource(R.string.cd_core_orb_idle)
    }

    val statusText = when (uiState.coreState) {
        CoreState.IDLE -> stringResource(R.string.state_idle)
        CoreState.LISTENING -> stringResource(R.string.state_listening)
        CoreState.THINKING -> stringResource(R.string.state_thinking)
        CoreState.SPEAKING -> stringResource(R.string.state_speaking)
        CoreState.AWAITING_CONFIRM -> stringResource(R.string.state_confirm)
        CoreState.ERROR -> stringResource(R.string.state_error)
    }

    val statusColor = when (uiState.coreState) {
        CoreState.AWAITING_CONFIRM -> colorScheme.secondary
        CoreState.ERROR -> colorScheme.error
        CoreState.LISTENING, CoreState.SPEAKING -> colorScheme.primary
        CoreState.THINKING -> extended.coreIce
        CoreState.IDLE -> extended.online
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .statusBarsPadding()
        ) {
            // Top HUD telemetry bar
            CoreTopBar(
                languageMode = uiState.preferences.languageMode,
                autoSpeak = uiState.preferences.autoSpeak,
                batteryPercent = uiState.telemetry.batteryPercent,
                isCharging = uiState.telemetry.isCharging,
                isOnline = uiState.telemetry.isOnline,
                onCycleLanguage = onCycleLanguage,
                onToggleAutoSpeak = onToggleAutoSpeak
            )

            // Center orb section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (hasMessages) 4.dp else 18.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ShanviCoreOrb(
                    coreState = uiState.coreState,
                    voiceRms = uiState.voiceRms,
                    compact = hasMessages,
                    contentDescriptionText = orbCd,
                    onClick = onOrbOrMicClick
                )
                Spacer(Modifier.height(if (hasMessages) 6.dp else 14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        modifier = Modifier.testTag("core_status_label")
                    )
                }

                AnimatedVisibility(
                    visible = uiState.partialTranscript.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "“${uiState.partialTranscript}”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Conversation stream or welcome HUD
            if (!hasMessages && !uiState.isThinking) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        val isHindi = uiState.preferences.languageMode == LanguageMode.HINDI
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (isHindi) R.string.greeting_title_hi else R.string.greeting_title_en
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                color = colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(
                                    if (isHindi) R.string.greeting_subtitle_hi else R.string.greeting_subtitle_en
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 420.dp)
                            )
                        }
                    }

                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_try_saying),
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.muted
                            )
                            val prompts = if (uiState.preferences.languageMode == LanguageMode.HINDI) {
                                StarterCommandsHi
                            } else {
                                StarterCommandsEn
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                prompts.forEachIndexed { index, prompt ->
                                    StarterPromptChip(
                                        text = prompt,
                                        onClick = { onQuickPromptClick(prompt) },
                                        modifier = Modifier.testTag("starter_prompt_$index")
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("conversation_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.messages, key = { it.id }) { message ->
                        MessageItem(
                            message = message,
                            isCurrentlySpeaking = uiState.isSpeaking && uiState.speakingMessageId == message.id,
                            onToggleSpeak = { onToggleSpeakMessage(message) }
                        )
                    }
                    if (uiState.isThinking) {
                        item(key = "thinking_indicator") {
                            ThinkingBubble()
                        }
                    }
                }
            }

            // Bottom command composer
            CommandComposerBar(
                inputText = uiState.inputText,
                attachedImage = uiState.attachedImage,
                isListening = uiState.coreState == CoreState.LISTENING,
                isThinking = uiState.isThinking,
                isHindi = uiState.preferences.languageMode == LanguageMode.HINDI,
                onInputChange = onInputChange,
                onSendClick = onSendClick,
                onMicClick = onOrbOrMicClick,
                onOpenVisionClick = onOpenVisionClick,
                onRemoveImageClick = onRemoveImageClick,
                onQuickImagePrompt = onQuickPromptClick
            )
        }
    }
}

@Composable
private fun CoreTopBar(
    languageMode: LanguageMode,
    autoSpeak: Boolean,
    batteryPercent: Int,
    isCharging: Boolean,
    isOnline: Boolean,
    onCycleLanguage: () -> Unit,
    onToggleAutoSpeak: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) extended.online else colorScheme.secondary)
            )
            Text(
                text = stringResource(R.string.hud_wordmark),
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onBackground
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Battery readout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Icon(
                    imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = null,
                    tint = if (batteryPercent <= 20) colorScheme.secondary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$batteryPercent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
            }

            // Bilingual mode pill (48dp minimum interactive target around crisp compact visual)
            val langLabel = when (languageMode) {
                LanguageMode.AUTO -> "AUTO"
                LanguageMode.ENGLISH -> "EN"
                LanguageMode.HINDI -> "हिन्दी"
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .background(colorScheme.surfaceContainerHigh)
                    .border(1.dp, colorScheme.outline, RoundedCornerShape(999.dp))
                    .testTag("language_cycle_button")
                    .clickable(onClick = onCycleLanguage)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = langLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurface
                    )
                }
            }

            IconButton(
                onClick = onToggleAutoSpeak,
                modifier = Modifier.testTag("auto_speak_toggle_button")
            ) {
                Icon(
                    imageVector = if (autoSpeak) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = stringResource(R.string.cd_toggle_speech),
                    tint = if (autoSpeak) colorScheme.primary else colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StarterPromptChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .background(colorScheme.surfaceContainer.copy(alpha = 0.9f))
            .border(1.dp, colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MessageItem(
    message: ChatMessage,
    isCurrentlySpeaking: Boolean,
    onToggleSpeak: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LocalShanviColors.current
    val timeText = remember(message.timestampMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(message.timestampMillis))
    }

    when (message.sender) {
        MessageSender.USER -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                HudPanel(
                    modifier = Modifier.widthIn(max = 320.dp),
                    backgroundColor = colorScheme.primaryContainer.copy(alpha = 0.52f),
                    borderColor = colorScheme.primary.copy(alpha = 0.45f),
                    cornerRadius = 18.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        message.thumbnail?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.label_vision_attached),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }

        MessageSender.SHANVI -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                HudPanel(
                    modifier = Modifier.widthIn(max = 380.dp),
                    backgroundColor = colorScheme.surfaceContainer.copy(alpha = 0.92f),
                    borderColor = colorScheme.outline.copy(alpha = 0.6f),
                    cornerRadius = 18.dp
                ) {
                    Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(colorScheme.primary)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 13.dp, end = 6.dp, top = 11.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurface,
                                modifier = Modifier.padding(end = 8.dp)
                            )

                            if (!message.actionBadge.isNullOrBlank()) {
                                val badgeColor = if (message.actionSuccess) extended.online else colorScheme.secondary
                                val badgeBg = if (message.actionSuccess) {
                                    extended.onlineContainer.copy(alpha = 0.65f)
                                } else {
                                    colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                }
                                Surface(
                                    modifier = Modifier.padding(end = 8.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeBg,
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (message.actionSuccess) {
                                                Icons.Rounded.CheckCircleOutline
                                            } else {
                                                Icons.Rounded.Info
                                            },
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Column {
                                            Text(
                                                text = message.actionBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor
                                            )
                                            if (!message.actionDetail.isNullOrBlank()) {
                                                Text(
                                                    text = message.actionDetail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colorScheme.onSurface.copy(alpha = 0.9f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "SHANVI · $timeText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.muted
                                )
                                IconButton(
                                    onClick = onToggleSpeak,
                                    modifier = Modifier.testTag("speak_message_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentlySpeaking) {
                                            Icons.Rounded.StopCircle
                                        } else {
                                            Icons.Rounded.VolumeUp
                                        },
                                        contentDescription = stringResource(
                                            if (isCurrentlySpeaking) R.string.cd_stop_reply else R.string.cd_speak_reply
                                        ),
                                        tint = if (isCurrentlySpeaking) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        MessageSender.ERROR -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                HudPanel(
                    modifier = Modifier.widthIn(max = 380.dp),
                    backgroundColor = colorScheme.errorContainer.copy(alpha = 0.55f),
                    borderColor = colorScheme.error.copy(alpha = 0.6f),
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val colorScheme = MaterialTheme.colorScheme
    val infinite = rememberInfiniteTransition(label = "thinkingDots")
    HudPanel(
        modifier = Modifier.widthIn(max = 260.dp),
        borderColor = colorScheme.primary.copy(alpha = 0.45f),
        cornerRadius = 16.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(3) { index ->
                val alpha by infinite.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(550, delayMillis = index * 140, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dot$index"
                )
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(alpha)
                        .clip(CircleShape)
                        .background(colorScheme.primary)
                )
            }
            Text(
                text = "Analyzing with Gemini…",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CommandComposerBar(
    inputText: String,
    attachedImage: Bitmap?,
    isListening: Boolean,
    isThinking: Boolean,
    isHindi: Boolean,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onOpenVisionClick: () -> Unit,
    onRemoveImageClick: () -> Unit,
    onQuickImagePrompt: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val canSend = (inputText.isNotBlank() || attachedImage != null) && !isThinking

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = attachedImage != null) {
            attachedImage?.let { bmp ->
                HudPanel(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = colorScheme.primary.copy(alpha = 0.55f),
                    cornerRadius = 16.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.label_vision_attached),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.label_vision_attached),
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniVisionAction("Describe") { onQuickImagePrompt("Describe what you see.") }
                                MiniVisionAction("हिंदी अनुवाद") { onQuickImagePrompt("इस इमेज को हिंदी में समझाओ।") }
                            }
                        }
                        IconButton(
                            onClick = onRemoveImageClick,
                            modifier = Modifier.testTag("remove_attached_image")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_remove_image),
                                tint = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        HudPanel(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            borderColor = if (isListening) colorScheme.primary else colorScheme.outline.copy(alpha = 0.75f),
            cornerRadius = 28.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenVisionClick,
                    modifier = Modifier.testTag("open_vision_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusWeak,
                        contentDescription = stringResource(R.string.cd_open_vision),
                        tint = colorScheme.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = stringResource(
                                if (isHindi) R.string.input_placeholder_hi else R.string.input_placeholder_en
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onSurface),
                        cursorBrush = SolidColor(colorScheme.primary),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (canSend) onSendClick() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("command_input_field")
                    )
                }

                val showSend = inputText.isNotBlank() || attachedImage != null
                Surface(
                    shape = CircleShape,
                    color = when {
                        isListening -> colorScheme.error
                        showSend -> colorScheme.primary
                        else -> colorScheme.primaryContainer
                    }
                ) {
                    IconButton(
                        onClick = { if (showSend) onSendClick() else onMicClick() },
                        enabled = !isThinking || isListening,
                        modifier = Modifier.testTag(if (showSend) "send_command_button" else "mic_command_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isListening -> Icons.Rounded.Stop
                                showSend -> Icons.AutoMirrored.Rounded.Send
                                else -> Icons.Rounded.Mic
                            },
                            contentDescription = stringResource(
                                when {
                                    isListening -> R.string.cd_stop_voice
                                    showSend -> R.string.cd_send_message
                                    else -> R.string.cd_start_voice
                                }
                            ),
                            tint = when {
                                isListening -> colorScheme.onError
                                showSend -> colorScheme.onPrimary
                                else -> colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniVisionAction(label: String, onClick: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurface
        )
    }
}
