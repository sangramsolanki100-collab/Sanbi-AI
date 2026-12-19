package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ShanviTab
import com.example.ui.components.ActionConfirmationDialog
import com.example.ui.components.ClearHistoryDialog
import com.example.ui.components.ShanviHudBackdrop
import com.example.ui.components.VisionScannerDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.CommandHubScreen
import com.example.ui.screens.CoreScreen
import com.example.ui.screens.SystemScreen
import com.example.viewmodel.ShanviEvent
import com.example.viewmodel.ShanviUiState
import com.example.viewmodel.ShanviViewModel

private data class NavDestination(
    val tab: ShanviTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val ShanviDestinations = listOf(
    NavDestination(ShanviTab.CORE, R.string.nav_core, Icons.Rounded.Hub, Icons.Outlined.Hub, "nav_core"),
    NavDestination(ShanviTab.COMMAND, R.string.nav_command, Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_command"),
    NavDestination(ShanviTab.ALERTS, R.string.nav_alerts, Icons.Rounded.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
    NavDestination(ShanviTab.SYSTEM, R.string.nav_system, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_system")
)

@Composable
fun ShanviApp(viewModel: ShanviViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = viewModel::onMicrophonePermissionResult
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = viewModel::onCameraPermissionResult
    )
    val postNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = viewModel::onPostNotificationsPermissionResult
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemState()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ShanviEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                ShanviEvent.RequestMicrophonePermission -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                ShanviEvent.RequestCameraPermission -> cameraLauncher.launch(Manifest.permission.CAMERA)
                ShanviEvent.RequestPostNotificationsPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val unreadCount = if (uiState.permissions.hasNotificationAccess) uiState.notifications.size else 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        ShanviHudBackdrop(coreState = uiState.coreState) {
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    NavigationRail(
                        containerColor = colorScheme.surface.copy(alpha = 0.94f),
                        contentColor = colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        Spacer(Modifier.weight(1f))
                        ShanviDestinations.forEach { dest ->
                            val selected = uiState.currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    NavIcon(
                                        dest = dest,
                                        selected = selected,
                                        badgeCount = if (dest.tab == ShanviTab.ALERTS) unreadCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colorScheme.primary,
                                    selectedTextColor = colorScheme.primary,
                                    indicatorColor = colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    unselectedIconColor = colorScheme.onSurfaceVariant,
                                    unselectedTextColor = colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier
                            .weight(1f)
                            .navigationBarsPadding()
                    ) { innerPadding ->
                        TabContent(
                            uiState = uiState,
                            viewModel = viewModel,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        Box {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = colorScheme.outlineVariant
                            )
                            NavigationBar(
                                containerColor = colorScheme.surface.copy(alpha = 0.96f),
                                contentColor = colorScheme.onSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                ShanviDestinations.forEach { dest ->
                                    val selected = uiState.currentTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            NavIcon(
                                                dest = dest,
                                                selected = selected,
                                                badgeCount = if (dest.tab == ShanviTab.ALERTS) unreadCount else 0
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag(dest.testTag),
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = colorScheme.primary,
                                            selectedTextColor = colorScheme.primary,
                                            indicatorColor = colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            unselectedIconColor = colorScheme.onSurfaceVariant,
                                            unselectedTextColor = colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    TabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        modifier = Modifier
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    )
                }
            }
        }
    }

    // Overlays & modals
    uiState.pendingConfirmation?.let { pending ->
        ActionConfirmationDialog(
            pending = pending,
            onTargetChange = { viewModel.updatePendingConfirmation(target = it) },
            onMessageChange = { viewModel.updatePendingConfirmation(message = it) },
            onSubjectChange = { viewModel.updatePendingConfirmation(subject = it) },
            onConfirm = viewModel::confirmPendingAction,
            onDismiss = viewModel::cancelPendingAction
        )
    }

    if (uiState.showVisionScanner) {
        VisionScannerDialog(
            hasCameraPermission = uiState.permissions.hasCamera,
            onRequestCameraPermission = viewModel::requestCameraPermission,
            onImageCaptured = viewModel::onImageCaptured,
            onGalleryImagePicked = viewModel::onGalleryImageSelected,
            onDismiss = viewModel::closeVisionScanner
        )
    }

    if (uiState.showClearHistoryDialog) {
        ClearHistoryDialog(
            onConfirm = viewModel::confirmClearHistory,
            onDismiss = viewModel::dismissClearHistory
        )
    }
}

@Composable
private fun NavIcon(dest: NavDestination, selected: Boolean, badgeCount: Int) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    val label = stringResource(dest.labelRes)
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ) {
                    Text(if (badgeCount > 9) "9+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}

@Composable
private fun TabContent(
    uiState: ShanviUiState,
    viewModel: ShanviViewModel,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = uiState.currentTab,
        animationSpec = tween(220),
        modifier = modifier.fillMaxSize(),
        label = "shanviTabs"
    ) { tab ->
        when (tab) {
            ShanviTab.CORE -> CoreScreen(
                uiState = uiState,
                onOrbOrMicClick = viewModel::onCoreOrbOrMicTapped,
                onInputChange = viewModel::onInputTextChange,
                onSendClick = viewModel::submitCurrentDraft,
                onQuickPromptClick = { viewModel.submitPrompt(it) },
                onOpenVisionClick = viewModel::openVisionScanner,
                onRemoveImageClick = viewModel::clearAttachedImage,
                onCycleLanguage = viewModel::cycleLanguageMode,
                onToggleAutoSpeak = { viewModel.setAutoSpeak(!uiState.preferences.autoSpeak) },
                onToggleSpeakMessage = viewModel::toggleSpeakMessage
            )

            ShanviTab.COMMAND -> CommandHubScreen(
                uiState = uiState,
                onBackToCore = { viewModel.selectTab(ShanviTab.CORE) },
                onToggleFlashlight = viewModel::toggleFlashlightDirect,
                onOpenSetting = viewModel::openSettingDirect,
                onVolumeChange = viewModel::onVolumeSliderChange,
                onToggleMute = viewModel::toggleMuteDirect,
                onCreateAlarm = viewModel::createAlarmDirect,
                onCreateTimer = viewModel::createTimerDirect,
                onCreateReminder = viewModel::createReminderDirect,
                onOpenClock = viewModel::openClockAlarms,
                onToggleReminder = viewModel::toggleReminderCompleted,
                onDeleteReminder = viewModel::deleteReminder,
                onAddReminderToCalendar = viewModel::addReminderToCalendar,
                onAppSearchChange = viewModel::onAppSearchQueryChange,
                onLaunchApp = viewModel::launchAppDirect
            )

            ShanviTab.ALERTS -> AlertsScreen(
                uiState = uiState,
                onBackToCore = { viewModel.selectTab(ShanviTab.CORE) },
                onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                onSummarizeClick = viewModel::summarizeNotificationsFromAlertsTab,
                onReadNotification = viewModel::readNotificationAloud,
                onDismissNotification = viewModel::dismissNotification
            )

            ShanviTab.SYSTEM -> SystemScreen(
                uiState = uiState,
                onBackToCore = { viewModel.selectTab(ShanviTab.CORE) },
                onSelectLanguage = viewModel::setLanguageMode,
                onToggleAutoSpeak = viewModel::setAutoSpeak,
                onSpeechRateChange = viewModel::setSpeechRate,
                onToggleConfirmSystem = viewModel::setConfirmSystemActions,
                onRequestMic = viewModel::requestMicrophonePermission,
                onRequestCamera = viewModel::requestCameraPermission,
                onRequestPostNotifications = viewModel::requestPostNotificationsPermission,
                onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                onRequestClearHistory = viewModel::requestClearHistory
            )
        }
    }
}
