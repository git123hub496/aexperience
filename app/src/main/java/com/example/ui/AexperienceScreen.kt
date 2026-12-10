package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.overlay.NotchOverlayService
import com.example.ui.components.AuroraGlassBackdrop
import com.example.ui.components.BlurredGlassCard
import com.example.ui.components.BlurredGlassPill
import com.example.ui.components.DynamicNotchOverlay
import com.example.ui.components.VolumeBezelLocatorOverlay
import com.example.ui.components.VolumeBezelStretchOverlay
import com.example.system.VolumeStreamKind
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.GlacialCyan
import com.example.ui.theme.SapphirePulse
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.AexperienceUiState
import com.example.viewmodel.AexperienceViewModel
import com.example.viewmodel.BezelVolumeButton
import com.example.viewmodel.NotchNotificationKind
import kotlin.math.roundToInt

@Composable
fun AexperienceScreen(
    viewModel: AexperienceViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler(enabled = state.isNotchExpanded || state.isLocatingVolumeButton) {
        if (state.isLocatingVolumeButton) {
            viewModel.finishLocatingVolumeButton()
        } else {
            viewModel.collapseNotch()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.refreshPermissions()
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshPermissions()
        if (Settings.canDrawOverlays(context)) {
            startNotchOverlayService(context)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.loadExternalAudio(uri)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Living animated aurora background for frosted transparent glass refraction
        AuroraGlassBackdrop(
            isAudioPlaying = state.music.isPlaying,
            volumeFraction = state.volume.fraction,
        )

        // Layer 2: Main blurred transparent glass control deck
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 52.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HeaderGlassStrip(state = state)

                OverlayModeGlassCard(
                    state = state,
                    onToggleOverlay = {
                        if (!Settings.canDrawOverlays(context)) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                            overlayPermissionLauncher.launch(intent)
                        } else if (state.isOverlayActive) {
                            stopNotchOverlayService(context)
                        } else {
                            startNotchOverlayService(context)
                        }
                    },
                )

                FullControlGlassCard(
                    state = state,
                    onOpenMediaAccess = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    onOpenKeyAccess = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                )

                NotchOptionsGlassCard(
                    state = state,
                    isFoldable = viewModel.isFoldableDevice,
                    onWeatherPinnedChange = viewModel::setWeatherPinned,
                    onBlurChange = viewModel::setBlurNotch,
                    onHideInnerScreenChange = viewModel::setHideNotchOnInnerScreen,
                )

                MusicGlassCard(
                    state = state,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNextTrack = viewModel::nextTrack,
                    onPreviousTrack = viewModel::previousTrack,
                    onSeek = viewModel::seekAudio,
                    onPickAudio = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                )

                NotificationsGlassCard(
                    state = state,
                    onSendNotification = viewModel::sendLiveNotification,
                    onDismissNotification = viewModel::dismissNotification,
                    onClearAll = viewModel::clearAllNotifications,
                    onRequestNotifPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                )

                VolumeBezelGlassCard(
                    state = state,
                    onBezelPress = viewModel::onBezelTriggerPress,
                    onBezelRelease = viewModel::onBezelTriggerRelease,
                    onSelectStream = viewModel::selectVolumeStream,
                    onStartLocate = { viewModel.setLocatingVolumeButton(true) },
                    onSideChange = viewModel::updateVolumeBezelSide,
                    onVerticalFractionChange = viewModel::updateVolumeBezelVerticalFraction,
                    onIntensityChange = viewModel::updateBezelStretchIntensity,
                )

                NotchFitGlassCard(
                    state = state,
                    expanded = state.showAlignmentSheet,
                    onToggleExpanded = { viewModel.toggleAlignmentSheet(!state.showAlignmentSheet) },
                    onOffsetXChange = viewModel::updateNotchOffsetX,
                    onOffsetYChange = viewModel::updateNotchOffsetY,
                    onExtraWidthChange = viewModel::updateNotchExtraWidth,
                    onReset = viewModel::resetAlignmentDefaults,
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        // Layer 3: Full-screen iOS-style Volume Bezel & Border Stretch overlay
        VolumeBezelStretchOverlay(
            state = state,
            onBezelPress = viewModel::onBezelTriggerPress,
            onBezelRelease = viewModel::onBezelTriggerRelease,
        )

        if (state.isLocatingVolumeButton) {
            VolumeBezelLocatorOverlay(
                state = state,
                onSelectTarget = viewModel::setLocatorTarget,
                onAutoDetect = viewModel::autoDetectDeviceButtons,
                onSnapToTouch = viewModel::snapVolumeButtonToTouch,
                onDone = viewModel::finishLocatingVolumeButton,
            )
        }

        // Layer 4: Top Camera-Wrapping Black Dynamic Notch (in-app when floating overlay is off)
        if (!state.isOverlayActive) {
            DynamicNotchOverlay(
                state = state,
                onToggleExpand = viewModel::toggleNotchExpanded,
                onCollapse = viewModel::collapseNotch,
                onTogglePlayPause = viewModel::togglePlayPause,
                onNextTrack = viewModel::nextTrack,
                onPreviousTrack = viewModel::previousTrack,
                onSeekAudio = viewModel::seekAudio,
                onDismissNotification = viewModel::dismissNotification,
                onRefreshWeather = viewModel::refreshWeather,
                onTurnOffFlashlight = viewModel::turnOffFlashlight,
                onOpenNavigation = viewModel::openNavigation,
                onHideNavigation = viewModel::hideNavigation,
                onTriggerNavigationAction = viewModel::triggerNavigationAction,
                onTriggerClockAction = viewModel::triggerClockAction,
                onOpenClockEntry = viewModel::openClockEntry,
                onHideClockEntry = viewModel::hideClockEntry,
                onHideCompactItem = viewModel::hideCompactNotchItem,
                onCycleNotification = viewModel::cycleNotification,
                onStartReply = viewModel::startReply,
                onCancelReply = viewModel::cancelReply,
                onSendReply = viewModel::sendNotificationReply,
                onHideLiveActivity = viewModel::hideLiveActivity,
                onOpenLiveActivity = viewModel::openLiveActivity,
                onTriggerLiveActivityAction = viewModel::triggerLiveActivityAction,
                onDismissHardwareBanner = viewModel::dismissHardwareBanner,
                onOpenNotification = viewModel::openNotification,
                onTriggerNotificationAction = viewModel::triggerNotificationAction,
                onSelectVolumeStream = viewModel::selectVolumeStream,
                onSetStreamVolume = viewModel::setStreamVolumeFraction,
            )
        }
    }
}

private fun startNotchOverlayService(context: Context) {
    val intent = Intent(context, NotchOverlayService::class.java).apply {
        action = NotchOverlayService.ACTION_START
    }
    ContextCompat.startForegroundService(context, intent)
}

private fun stopNotchOverlayService(context: Context) {
    val intent = Intent(context, NotchOverlayService::class.java).apply {
        action = NotchOverlayService.ACTION_STOP
    }
    context.startService(intent)
}

@Composable
private fun NotchOptionsGlassCard(
    state: AexperienceUiState,
    isFoldable: Boolean,
    onWeatherPinnedChange: (Boolean) -> Unit,
    onBlurChange: (Boolean) -> Unit,
    onHideInnerScreenChange: (Boolean) -> Unit,
) {
    BlurredGlassCard(
        accentGlow = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.section_notch_options),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BlurredGlassPill(
                    onClick = { onWeatherPinnedChange(!state.config.weatherPinned) },
                    selected = state.config.weatherPinned,
                    accentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("weather_pin_toggle"),
                ) {
                    Text(
                        text = stringResource(
                            if (state.config.weatherPinned) R.string.weather_pinned else R.string.weather_unpinned,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
                BlurredGlassPill(
                    onClick = { onBlurChange(!state.config.blurNotch) },
                    selected = state.config.blurNotch,
                    accentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blur_toggle"),
                ) {
                    Text(
                        text = stringResource(if (state.config.blurNotch) R.string.blur_on else R.string.blur_off),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
            }
            if (isFoldable) {
                BlurredGlassPill(
                    onClick = { onHideInnerScreenChange(!state.config.hideNotchOnInnerScreen) },
                    selected = state.config.hideNotchOnInnerScreen,
                    accentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hide_inner_screen_toggle"),
                ) {
                    Text(
                        text = stringResource(
                            if (state.config.hideNotchOnInnerScreen) {
                                R.string.inner_screen_notch_off
                            } else {
                                R.string.inner_screen_notch_on
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullControlGlassCard(
    state: AexperienceUiState,
    onOpenMediaAccess: () -> Unit,
    onOpenKeyAccess: () -> Unit,
) {
    BlurredGlassCard(
        accentGlow = Color.White,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.section_full_control),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = stringResource(R.string.full_control_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BlurredGlassPill(
                    onClick = onOpenMediaAccess,
                    selected = state.hasMediaAccess,
                    accentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("music_access_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_music_access) +
                            if (state.hasMediaAccess) " · " + stringResource(R.string.action_enabled) else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
                BlurredGlassPill(
                    onClick = onOpenKeyAccess,
                    selected = state.hasKeyAccess,
                    accentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("key_access_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_button_access) +
                            if (state.hasKeyAccess) " · " + stringResource(R.string.action_enabled) else "",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayModeGlassCard(
    state: AexperienceUiState,
    onToggleOverlay: () -> Unit,
) {
    val accent = if (state.isOverlayActive) EmeraldLive else GlacialCyan
    val subtitleRes = when {
        state.isOverlayActive -> R.string.overlay_mode_active
        !state.hasOverlayPermission -> R.string.overlay_mode_grant
        else -> R.string.overlay_mode_ready
    }
    val actionLabelRes = when {
        state.isOverlayActive -> R.string.action_disable_overlay
        !state.hasOverlayPermission -> R.string.action_grant_overlay
        else -> R.string.action_enable_overlay
    }

    BlurredGlassCard(
        accentGlow = accent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = accent,
                    )
                }

                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.section_overlay_mode),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(subtitleRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }

            BlurredGlassPill(
                onClick = onToggleOverlay,
                selected = state.isOverlayActive,
                accentColor = accent,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_overlay_button"),
            ) {
                Text(
                    text = stringResource(actionLabelRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun HeaderGlassStrip(state: AexperienceUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
            Text(
                text = stringResource(R.string.notch_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }

        BlurredGlassPill(
            accentColor = if (state.volumeStretch.visible) GlacialCyan else SapphirePulse,
            selected = state.volumeStretch.visible,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "${state.volume.activeStream.shortLabel.uppercase()} ${state.volume.percent}%",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun MusicGlassCard(
    state: AexperienceUiState,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    onSeek: (Float) -> Unit,
    onPickAudio: () -> Unit,
) {
    val track = state.music.currentTrack
    val hasTrack = track != null
    val accent = track?.let { Color(it.accentHex) } ?: GlacialCyan

    BlurredGlassCard(
        accentGlow = accent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.50f),
                                        ElectricViolet.copy(alpha = 0.35f),
                                    ),
                                ),
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = TextPrimary,
                        )
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.section_live_music),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                        Text(
                            text = track?.title ?: stringResource(R.string.notch_nothing_here),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (track != null) {
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                BlurredGlassPill(
                    onClick = onPickAudio,
                    accentColor = GlacialCyan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("pick_audio_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = stringResource(R.string.cd_pick_audio),
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_load_audio),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                }
            }

            if (hasTrack) {
                Slider(
                    value = state.music.progressFraction,
                    onValueChange = onSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = TextPrimary,
                        activeTrackColor = accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onPreviousTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("card_prev_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous_track),
                            tint = TextPrimary,
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.55f),
                                        Color.White.copy(alpha = 0.22f),
                                    ),
                                ),
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("card_play_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (state.music.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = TextPrimary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = onNextTrack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("card_next_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_track),
                            tint = TextPrimary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsGlassCard(
    state: AexperienceUiState,
    onSendNotification: (NotchNotificationKind) -> Unit,
    onDismissNotification: (Int) -> Unit,
    onClearAll: () -> Unit,
    onRequestNotifPermission: () -> Unit,
) {
    BlurredGlassCard(
        accentGlow = AmberAlert,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.section_notifications),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )

                if (!state.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    BlurredGlassPill(
                        accentColor = AmberAlert,
                        selected = true,
                        onClick = onRequestNotifPermission,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("allow_notifications_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_enable_notifications),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                } else if (state.notifications.isNotEmpty()) {
                    BlurredGlassPill(
                        onClick = onClearAll,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("clear_notifications_button"),
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BlurredGlassPill(
                    onClick = { onSendNotification(NotchNotificationKind.MESSAGE) },
                    accentColor = AmberAlert,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_message_alert"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Message", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }

                BlurredGlassPill(
                    onClick = { onSendNotification(NotchNotificationKind.CALL) },
                    accentColor = EmeraldLive,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("send_call_alert"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = EmeraldLive,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
                }
            }

            if (state.notifications.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = TextTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.notifications_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.notifications.take(3).forEach { item ->
                        val itemAccent = when (item.kind) {
                            NotchNotificationKind.CALL -> EmeraldLive
                            NotchNotificationKind.MESSAGE -> AmberAlert
                            NotchNotificationKind.SYSTEM -> GlacialCyan
                        }
                        BlurredGlassPill(
                            cornerRadius = 18.dp,
                            accentColor = itemAccent,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = item.sender,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = item.timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = itemAccent,
                                        )
                                    }
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onDismissNotification(item.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_dismiss_notification),
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeBezelGlassCard(
    state: AexperienceUiState,
    onBezelPress: (BezelVolumeButton) -> Unit,
    onBezelRelease: () -> Unit,
    onSelectStream: (VolumeStreamKind) -> Unit,
    onStartLocate: () -> Unit,
    onSideChange: (Boolean) -> Unit,
    onVerticalFractionChange: (Float) -> Unit,
    onIntensityChange: (Float) -> Unit,
) {
    val config = state.config
    BlurredGlassCard(
        accentGlow = GlacialCyan,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.section_volume_bezel),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${config.detectedDeviceLabel} · Vol ${(config.volumeBezelVerticalFraction * 100).roundToInt()}% · Pwr ${(config.powerBezelVerticalFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }

                BlurredGlassPill(
                    onClick = onStartLocate,
                    accentColor = GlacialCyan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("locate_volume_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = GlacialCyan,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_find_volume_on_screen),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                        )
                    }
                }
            }

            // Stream selector (Media, Ring, Notification, Alarm, Call)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VolumeStreamKind.entries.forEach { kind ->
                    val selected = state.volume.activeStream == kind
                    BlurredGlassPill(
                        selected = selected,
                        accentColor = Color.White,
                        onClick = { onSelectStream(kind) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stream_select_${kind.name.lowercase()}"),
                    ) {
                        Text(
                            text = kind.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) TextPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Hold-sensitive tactile glass pads mirroring physical volume buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BezelHoldButton(
                    label = "Volume Down",
                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                    active = state.volumeStretch.visible && state.volumeStretch.button == BezelVolumeButton.DOWN,
                    onPress = { onBezelPress(BezelVolumeButton.DOWN) },
                    onRelease = onBezelRelease,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_volume_down_button"),
                )
                BezelHoldButton(
                    label = "Volume Up",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    active = state.volumeStretch.visible && state.volumeStretch.button == BezelVolumeButton.UP,
                    onPress = { onBezelPress(BezelVolumeButton.UP) },
                    onRelease = onBezelRelease,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_volume_up_button"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Edge Side",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                BlurredGlassPill(
                    selected = !config.volumeBezelRightSide,
                    accentColor = GlacialCyan,
                    onClick = { onSideChange(false) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("bezel_left_side_button"),
                ) {
                    Text("Left", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
                BlurredGlassPill(
                    selected = config.volumeBezelRightSide,
                    accentColor = GlacialCyan,
                    onClick = { onSideChange(true) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("bezel_right_side_button"),
                ) {
                    Text("Right", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }

            LabeledGlassSlider(
                label = "Button Height",
                valueText = "${(config.volumeBezelVerticalFraction * 100).roundToInt()}%",
                value = config.volumeBezelVerticalFraction,
                valueRange = 0.14f..0.84f,
                onValueChange = onVerticalFractionChange,
            )

            LabeledGlassSlider(
                label = "Border Stretch",
                valueText = "${(config.bezelStretchIntensity * 100).roundToInt()}%",
                value = config.bezelStretchIntensity,
                valueRange = 0.6f..1.6f,
                onValueChange = onIntensityChange,
            )
        }
    }
}

@Composable
private fun BezelHoldButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(
                if (active) GlacialCyan.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f),
            )
            .border(
                width = 1.dp,
                color = if (active) GlacialCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.24f),
                shape = shape,
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) GlacialCyan else TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun NotchFitGlassCard(
    state: AexperienceUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOffsetXChange: (Float) -> Unit,
    onOffsetYChange: (Float) -> Unit,
    onExtraWidthChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val config = state.config
    BlurredGlassCard(
        accentGlow = ElectricViolet,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_settings_tune),
                        tint = ElectricViolet,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.section_notch_fit),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }

                BlurredGlassPill(
                    onClick = onToggleExpanded,
                    accentColor = ElectricViolet,
                    selected = expanded,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("toggle_notch_fit_button"),
                ) {
                    Text(
                        text = if (expanded) "Hide" else "Adjust",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledGlassSlider(
                        label = "Camera X Offset",
                        valueText = "${config.notchOffsetXDp.roundToInt()} dp",
                        value = config.notchOffsetXDp,
                        valueRange = -48f..48f,
                        onValueChange = onOffsetXChange,
                    )
                    LabeledGlassSlider(
                        label = "Camera Y Offset",
                        valueText = "${config.notchOffsetYDp.roundToInt()} dp",
                        value = config.notchOffsetYDp,
                        valueRange = -12f..24f,
                        onValueChange = onOffsetYChange,
                    )
                    LabeledGlassSlider(
                        label = "Notch Width",
                        valueText = "${config.notchExtraWidthDp.roundToInt()} dp",
                        value = config.notchExtraWidthDp,
                        valueRange = -16f..60f,
                        onValueChange = onExtraWidthChange,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        BlurredGlassPill(
                            onClick = onReset,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("reset_alignment_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Reset Defaults",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledGlassSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = GlacialCyan,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f),
            ),
        )
    }
}
