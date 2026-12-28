package com.phoebe.app.feature.playback

import com.phoebe.app.ui.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.phoebe.app.data.ListenBrainzFeedbackScore
import com.phoebe.app.data.ListenBrainzFeedbackTarget
import com.phoebe.app.domain.EqualizerProfile
import com.phoebe.app.domain.NowPlayingVisualizerPreset
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.Track
import com.phoebe.app.domain.canTogglePlexLike
import com.phoebe.app.feature.playback.EqualizerDialog
import com.phoebe.app.player.CastState
import com.phoebe.app.platform.isDesktopPlatform

@Composable
fun DesktopTransport(
    track: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    positionMs: Long,
    bufferedPositionMs: Long,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    castState: CastState = CastState(),
    remotePlaybackTarget: String? = null,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget = ListenBrainzFeedbackTarget(),
    equalizerProfile: EqualizerProfile = EqualizerProfile.Default,
    persistEqualizerSettings: Boolean = false,
    equalizerRemoteUnavailable: Boolean = false,
    visualizerPreset: NowPlayingVisualizerPreset = NowPlayingVisualizerPreset.Default,
    compact: Boolean,
    lyricsVisible: Boolean = false,
    upNextVisible: Boolean,
    upNextToggleEnabled: Boolean,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onLyrics: () -> Unit,
    onUltimateGuitar: (Track) -> Unit = {},
    showUltimateGuitarButton: Boolean = true,
    onEqualizerEnabled: (Boolean) -> Unit = {},
    onEqualizerBandCount: (Int) -> Unit = {},
    onEqualizerGain: (Int, Float) -> Unit = { _, _ -> },
    onEqualizerReset: () -> Unit = {},
    onPersistEqualizerSettings: (Boolean) -> Unit = {},
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit = {},
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit = {},
    onToggleUpNext: () -> Unit,
    onCast: () -> Unit,
    onOpenNowPlaying: () -> Unit = {},
) {
    val hasTrack = track != null
    val timelineBufferedPositionMs = rememberTimelineBufferedPositionMs(
        track = track,
        positionMs = positionMs,
        bufferedPositionMs = bufferedPositionMs,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
    )
    val likeActions = LocalLikeActions.current
    val trackNavigationActions = LocalTrackNavigationActions.current
    val canLike = track != null && (track.id.startsWith("radio:") || (likeActions.likesEnabled && track.canTogglePlexLike()))
    val liked = track != null && likeActions.isLiked(track)
    val showListenBrainzFeedback = track != null &&
        !track.id.startsWith("radio:") &&
        listenBrainzFeedbackTarget.enabled &&
        listenBrainzFeedbackTarget.trackId == track.id
    val showCastControls = true
    var equalizerOpen by remember { mutableStateOf(false) }
    var transportOptionsOpen by remember { mutableStateOf(false) }
    if (equalizerOpen) {
        EqualizerDialog(
            profile = equalizerProfile,
            persistEnabled = persistEqualizerSettings,
            remoteUnavailable = equalizerRemoteUnavailable,
            onEnabledChange = onEqualizerEnabled,
            onBandCountChange = onEqualizerBandCount,
            onGainChange = onEqualizerGain,
            onReset = onEqualizerReset,
            onPersistChange = onPersistEqualizerSettings,
            onDismiss = { equalizerOpen = false },
        )
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val ultimateGuitarTrack = track?.takeIf { showUltimateGuitarButton && it.title.isNotBlank() }
        val layoutPlan = resolveDesktopTransportLayoutPlan(
            maxWidth = maxWidth,
            compact = compact,
            showListenBrainzFeedback = showListenBrainzFeedback,
            showCastControls = showCastControls,
            hasUltimateGuitar = ultimateGuitarTrack != null,
            upNextToggleEnabled = upNextToggleEnabled,
        )
        val overflowSet = layoutPlan.overflowActions.toSet()
        val overflowHasActiveAction = layoutPlan.overflowActions.any { action ->
            when (action) {
                DesktopTransportSecondaryAction.Cast -> showCastControls && (castState.isConnected || remotePlaybackTarget != null)
                DesktopTransportSecondaryAction.Equalizer -> equalizerProfile.enabled
                DesktopTransportSecondaryAction.Visualizer -> visualizerPreset.isVisualizer
                DesktopTransportSecondaryAction.Lyrics -> lyricsVisible
                DesktopTransportSecondaryAction.UltimateGuitar -> false
                DesktopTransportSecondaryAction.UpNext -> upNextVisible
            }
        }
        val barBackgroundModifier = Modifier
            .fillMaxWidth()
            .background(PhoebeUi.panel)
            .border(BorderStroke(1.dp, PhoebeUi.border))
        if (layoutPlan.stacked) {
            Column(
                modifier = barBackgroundModifier
                    .heightIn(min = 124.dp)
                    .padding(horizontal = layoutPlan.horizontalPadding, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DesktopTransportNowPlayingBlock(
                        track = track,
                        hasTrack = hasTrack,
                        liked = liked,
                        canLike = canLike,
                        showListenBrainzFeedback = showListenBrainzFeedback,
                        listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                        remotePlaybackTarget = remotePlaybackTarget,
                        artworkSize = layoutPlan.artworkSize,
                        artworkGap = layoutPlan.artworkGap,
                        titleWidth = null,
                        showAlbumLine = false,
                        showAudioQuality = false,
                        likeButtonSize = 32.dp,
                        onToggleLiked = { track?.let(likeActions.onToggleLiked) },
                        onOpenNowPlaying = onOpenNowPlaying,
                        onOpenAlbum = { track?.let(trackNavigationActions.onOpenAlbumForTrack) },
                        onOpenArtist = { track?.let(trackNavigationActions.onOpenArtistForTrack) },
                        onListenBrainzFeedback = onListenBrainzFeedback,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(layoutPlan.sectionGap))
                    DesktopTransportControlsRow(
                        hasTrack = hasTrack,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        shuffle = shuffle,
                        repeat = repeat,
                        buttonSize = layoutPlan.controlButtonSize,
                        playButtonSize = layoutPlan.playButtonSize,
                        gap = layoutPlan.transportGap,
                        onShuffle = onShuffle,
                        onPrevious = onPrevious,
                        onToggle = onToggle,
                        onNext = onNext,
                        onRepeat = onRepeat,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProgressLine(
                        positionMs = positionMs,
                        bufferedPositionMs = timelineBufferedPositionMs,
                        durationMs = track?.durationMs ?: 0L,
                        waveformSeed = track?.let(::trackWaveformSeed) ?: "",
                        modifier = Modifier.weight(1f),
                        onSeek = if (hasTrack) onSeek else null,
                        barHeight = 18.dp,
                        labelFontSize = 11.sp,
                        labelSpacing = 2.dp,
                        maxBarSlots = layoutPlan.maxBarSlots,
                    )
                    Spacer(Modifier.width(12.dp))
                    DesktopTransportSecondaryBar(
                        layoutPlan = layoutPlan,
                        volume = volume,
                        showCastControls = showCastControls,
                        castState = castState,
                        remotePlaybackTarget = remotePlaybackTarget,
                        equalizerEnabled = equalizerProfile.enabled,
                        visualizerPreset = visualizerPreset,
                        lyricsVisible = lyricsVisible,
                        upNextVisible = upNextVisible,
                        upNextToggleEnabled = upNextToggleEnabled,
                        ultimateGuitarTrack = ultimateGuitarTrack,
                        overflowActions = overflowSet,
                        overflowHasActiveAction = overflowHasActiveAction,
                        transportOptionsOpen = transportOptionsOpen,
                        onTransportOptionsOpenChange = { transportOptionsOpen = it },
                        onVolume = onVolume,
                        onCast = onCast,
                        onEqualizer = { equalizerOpen = true },
                        onVisualizerPreset = onVisualizerPreset,
                        onLyrics = onLyrics,
                        onUltimateGuitar = onUltimateGuitar,
                        onToggleUpNext = onToggleUpNext,
                    )
                }
            }
        } else {
            Row(
                modifier = barBackgroundModifier
                    .height(124.dp)
                    .padding(horizontal = layoutPlan.horizontalPadding, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DesktopTransportNowPlayingBlock(
                    track = track,
                    hasTrack = hasTrack,
                    liked = liked,
                    canLike = canLike,
                    showListenBrainzFeedback = showListenBrainzFeedback,
                    listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                    remotePlaybackTarget = remotePlaybackTarget,
                    artworkSize = layoutPlan.artworkSize,
                    artworkGap = layoutPlan.artworkGap,
                    titleWidth = layoutPlan.titleWidth,
                    showAlbumLine = true,
                    showAudioQuality = layoutPlan.showAudioQuality,
                    likeButtonSize = 34.dp,
                    onToggleLiked = { track?.let(likeActions.onToggleLiked) },
                    onOpenNowPlaying = onOpenNowPlaying,
                    onOpenAlbum = { track?.let(trackNavigationActions.onOpenAlbumForTrack) },
                    onOpenArtist = { track?.let(trackNavigationActions.onOpenArtistForTrack) },
                    onListenBrainzFeedback = onListenBrainzFeedback,
                )
                Spacer(Modifier.width(layoutPlan.sectionGap))
                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val transportWidth = maxWidth.coerceAtMost(layoutPlan.transportWidthCap)
                    Column(
                        modifier = Modifier.width(transportWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DesktopTransportControlsRow(
                            hasTrack = hasTrack,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            shuffle = shuffle,
                            repeat = repeat,
                            buttonSize = layoutPlan.controlButtonSize,
                            playButtonSize = layoutPlan.playButtonSize,
                            gap = layoutPlan.transportGap,
                            onShuffle = onShuffle,
                            onPrevious = onPrevious,
                            onToggle = onToggle,
                            onNext = onNext,
                            onRepeat = onRepeat,
                        )
                        ProgressLine(
                            positionMs = positionMs,
                            bufferedPositionMs = timelineBufferedPositionMs,
                            durationMs = track?.durationMs ?: 0L,
                            waveformSeed = track?.let(::trackWaveformSeed) ?: "",
                            modifier = Modifier.fillMaxWidth(),
                            onSeek = if (hasTrack) onSeek else null,
                            barHeight = 20.dp,
                            labelFontSize = 11.sp,
                            labelSpacing = 2.dp,
                            maxBarSlots = layoutPlan.maxBarSlots,
                        )
                    }
                }
                Spacer(Modifier.width(layoutPlan.sectionGap))
                DesktopTransportSecondaryBar(
                    layoutPlan = layoutPlan,
                    volume = volume,
                    showCastControls = showCastControls,
                    castState = castState,
                    remotePlaybackTarget = remotePlaybackTarget,
                    equalizerEnabled = equalizerProfile.enabled,
                    visualizerPreset = visualizerPreset,
                    lyricsVisible = lyricsVisible,
                    upNextVisible = upNextVisible,
                    upNextToggleEnabled = upNextToggleEnabled,
                    ultimateGuitarTrack = ultimateGuitarTrack,
                    overflowActions = overflowSet,
                    overflowHasActiveAction = overflowHasActiveAction,
                    transportOptionsOpen = transportOptionsOpen,
                    onTransportOptionsOpenChange = { transportOptionsOpen = it },
                    onVolume = onVolume,
                    onCast = onCast,
                    onEqualizer = { equalizerOpen = true },
                    onVisualizerPreset = onVisualizerPreset,
                    onLyrics = onLyrics,
                    onUltimateGuitar = onUltimateGuitar,
                    onToggleUpNext = onToggleUpNext,
                )
            }
        }
    }
}

internal enum class DesktopTransportSecondaryAction {
    Cast,
    Equalizer,
    Visualizer,
    Lyrics,
    UltimateGuitar,
    UpNext,
}

private val DesktopTransportSecondaryVisualOrder = listOf(
    DesktopTransportSecondaryAction.Cast,
    DesktopTransportSecondaryAction.Equalizer,
    DesktopTransportSecondaryAction.Visualizer,
    DesktopTransportSecondaryAction.Lyrics,
    DesktopTransportSecondaryAction.UltimateGuitar,
    DesktopTransportSecondaryAction.UpNext,
)

internal data class DesktopTransportLayoutPlan(
    val stacked: Boolean,
    val horizontalPadding: Dp,
    val sectionGap: Dp,
    val artworkSize: Dp,
    val artworkGap: Dp,
    val titleWidth: Dp,
    val showAudioQuality: Boolean,
    val controlButtonSize: Dp,
    val playButtonSize: Dp,
    val transportGap: Dp,
    val transportWidthCap: Dp,
    val inlineVolume: Boolean,
    val volumeIconSize: Dp,
    val volumeSliderWidth: Dp,
    val rightActionGap: Dp,
    val actionButtonSize: Dp,
    val inlineActions: List<DesktopTransportSecondaryAction>,
    val overflowActions: List<DesktopTransportSecondaryAction>,
    val maxBarSlots: Int,
)

internal fun resolveDesktopTransportLayoutPlan(
    maxWidth: Dp,
    compact: Boolean,
    showListenBrainzFeedback: Boolean,
    showCastControls: Boolean,
    hasUltimateGuitar: Boolean,
    upNextToggleEnabled: Boolean,
): DesktopTransportLayoutPlan {
    val availableByPriority = buildList {
        if (hasUltimateGuitar) add(DesktopTransportSecondaryAction.UltimateGuitar)
        if (upNextToggleEnabled) add(DesktopTransportSecondaryAction.UpNext)
        add(DesktopTransportSecondaryAction.Lyrics)
        if (showCastControls) add(DesktopTransportSecondaryAction.Cast)
        add(DesktopTransportSecondaryAction.Equalizer)
        add(DesktopTransportSecondaryAction.Visualizer)
        if (!upNextToggleEnabled) add(DesktopTransportSecondaryAction.UpNext)
    }
    val listenBrainzWidth = if (showListenBrainzFeedback) 50.dp else 0.dp
    val singleRowMinWidth = maxOf(720.dp, 666.dp + listenBrainzWidth)
    if (maxWidth < singleRowMinWidth) {
        val horizontalPadding = 14.dp
        val sectionGap = 8.dp
        val rightActionGap = 6.dp
        val actionButtonSize = 36.dp
        val inlineVolume = maxWidth >= 380.dp
        val volumeIconSize = 18.dp
        val volumeSliderWidth = if (maxWidth >= 560.dp) 100.dp else 80.dp
        val volumeBlockWidth = if (inlineVolume) {
            volumeIconSize + rightActionGap + volumeSliderWidth
        } else {
            0.dp
        }
        val minProgressWidth = if (maxWidth >= 540.dp) 240.dp else 180.dp
        val secondaryBudget = (
            maxWidth - horizontalPadding * 2 - minProgressWidth - 12.dp - volumeBlockWidth
            ).coerceAtLeast(0.dp)
        val slotWidth = actionButtonSize + rightActionGap
        val (inlineActions, overflowActions) = packDesktopTransportSecondaryActions(
            availableByPriority = availableByPriority,
            budget = secondaryBudget,
            slotWidth = slotWidth,
        )
        return DesktopTransportLayoutPlan(
            stacked = true,
            horizontalPadding = horizontalPadding,
            sectionGap = sectionGap,
            artworkSize = 44.dp,
            artworkGap = 10.dp,
            titleWidth = 140.dp,
            showAudioQuality = false,
            controlButtonSize = 36.dp,
            playButtonSize = 42.dp,
            transportGap = 4.dp,
            transportWidthCap = 360.dp,
            inlineVolume = inlineVolume,
            volumeIconSize = volumeIconSize,
            volumeSliderWidth = volumeSliderWidth,
            rightActionGap = rightActionGap,
            actionButtonSize = actionButtonSize,
            inlineActions = inlineActions,
            overflowActions = overflowActions,
            maxBarSlots = 96,
        )
    }

    val roomyDesktop = maxWidth >= 1120.dp
    val wideDesktop = maxWidth >= 1240.dp && !compact
    val mediumLandscape = maxWidth >= 960.dp
    val horizontalPadding = when {
        roomyDesktop -> 24.dp
        else -> 16.dp
    }
    val sectionGap = when {
        wideDesktop -> 24.dp
        roomyDesktop -> 16.dp
        else -> 12.dp
    }
    val artworkSize = if (roomyDesktop) 56.dp else 52.dp
    val artworkGap = if (roomyDesktop) 12.dp else 10.dp
    val titleWidth = when {
        roomyDesktop -> 190.dp
        maxWidth >= 1000.dp -> 164.dp
        maxWidth >= 900.dp -> 148.dp
        else -> 128.dp
    }
    val likeWidth = 34.dp
    val leftWidth = artworkSize + artworkGap + titleWidth + likeWidth + listenBrainzWidth
    val controlButtonSize = if (roomyDesktop) 44.dp else 40.dp
    val playButtonSize = if (roomyDesktop) 48.dp else 44.dp
    val transportGap = when {
        wideDesktop -> 24.dp
        roomyDesktop -> 20.dp
        mediumLandscape -> 12.dp
        else -> 8.dp
    }
    val controlsRowWidth = controlButtonSize * 4 + playButtonSize + transportGap * 4
    val centerMinWidth = controlsRowWidth + 16.dp
    val volumeIconSize = 20.dp
    val rightActionGap = when {
        wideDesktop -> 10.dp
        mediumLandscape -> 8.dp
        else -> 6.dp
    }
    val volumeSliderWidth = when {
        wideDesktop -> 112.dp
        roomyDesktop -> 104.dp
        mediumLandscape -> 88.dp
        else -> 76.dp
    }
    val actionButtonSize = when {
        mediumLandscape -> 40.dp
        else -> 38.dp
    }
    val volumeBlockWidth = volumeIconSize + rightActionGap + volumeSliderWidth
    val secondaryBudget = (
        maxWidth - horizontalPadding * 2 - leftWidth - sectionGap * 2 - centerMinWidth - volumeBlockWidth
        ).coerceAtLeast(0.dp)
    val slotWidth = actionButtonSize + rightActionGap
    val (inlineActions, overflowActions) = packDesktopTransportSecondaryActions(
        availableByPriority = availableByPriority,
        budget = secondaryBudget,
        slotWidth = slotWidth,
    )
    return DesktopTransportLayoutPlan(
        stacked = false,
        horizontalPadding = horizontalPadding,
        sectionGap = sectionGap,
        artworkSize = artworkSize,
        artworkGap = artworkGap,
        titleWidth = titleWidth,
        showAudioQuality = roomyDesktop,
        controlButtonSize = controlButtonSize,
        playButtonSize = playButtonSize,
        transportGap = transportGap,
        transportWidthCap = when {
            wideDesktop -> 640.dp
            roomyDesktop -> 480.dp
            else -> 380.dp
        },
        inlineVolume = true,
        volumeIconSize = volumeIconSize,
        volumeSliderWidth = volumeSliderWidth,
        rightActionGap = rightActionGap,
        actionButtonSize = actionButtonSize,
        inlineActions = inlineActions,
        overflowActions = overflowActions,
        maxBarSlots = when {
            wideDesktop -> 220
            mediumLandscape -> 160
            else -> 120
        },
    )
}

private fun packDesktopTransportSecondaryActions(
    availableByPriority: List<DesktopTransportSecondaryAction>,
    budget: Dp,
    slotWidth: Dp,
): Pair<List<DesktopTransportSecondaryAction>, List<DesktopTransportSecondaryAction>> {
    if (availableByPriority.isEmpty()) return emptyList<DesktopTransportSecondaryAction>() to emptyList()
    val allWidth = slotWidth * availableByPriority.size
    if (allWidth <= budget) {
        val inlineSet = availableByPriority.toSet()
        return DesktopTransportSecondaryVisualOrder.filter { it in inlineSet } to emptyList()
    }
    val remainingForInline = (budget - slotWidth).coerceAtLeast(0.dp)
    val inlineCount = (remainingForInline / slotWidth).toInt().coerceIn(0, availableByPriority.size)
    val inlineSet = availableByPriority.take(inlineCount).toSet()
    val inline = DesktopTransportSecondaryVisualOrder.filter { it in inlineSet }
    val overflow = DesktopTransportSecondaryVisualOrder.filter { it in availableByPriority && it !in inlineSet }
    return inline to overflow
}

@Composable
private fun DesktopTransportNowPlayingBlock(
    track: Track?,
    hasTrack: Boolean,
    liked: Boolean,
    canLike: Boolean,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    remotePlaybackTarget: String?,
    artworkSize: Dp,
    artworkGap: Dp,
    titleWidth: Dp?,
    showAlbumLine: Boolean,
    showAudioQuality: Boolean,
    likeButtonSize: Dp,
    onToggleLiked: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    modifier: Modifier = Modifier,
) {
    val artworkHoverInteraction = remember { MutableInteractionSource() }
    val artworkHovered by artworkHoverInteraction.collectIsHoveredAsState()
    val motionEnabled = LocalContinuousMotionEnabled.current
    val artworkScaleState = animateFloatAsState(
        targetValue = if (artworkHovered && motionEnabled) 1.04f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "transport-artwork-hover-scale",
    )
    val artworkOverlayAlphaState = animateFloatAsState(
        targetValue = if (artworkHovered) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "transport-artwork-hover-overlay",
    )
    val artworkShape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BottomTransportArtworkShadow(
            modifier = Modifier
                .size(artworkSize)
                .hoverable(artworkHoverInteraction)
                .phoebeClickable(onClick = onOpenNowPlaying)
                .semantics { contentDescription = "Open Now Playing" },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(artworkShape),
            ) {
                if (track != null) {
                    TrackArtworkImage(
                        track,
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val s = artworkScaleState.value
                                scaleX = s
                                scaleY = s
                            },
                        elevated = false,
                    )
                } else {
                    EmptyNowPlayingArtworkSlot(
                        Modifier.fillMaxSize(),
                        glyphSp = if (artworkSize < 50.dp) 18.sp else 20.sp,
                        shadowElevation = 0.dp,
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp)
                        .graphicsLayer { alpha = artworkOverlayAlphaState.value }
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PhoebeIconView(
                        PhoebeIcon.ChevronUp,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(artworkGap))
        Column(
            modifier = if (titleWidth != null) {
                Modifier.width(titleWidth)
            } else {
                Modifier.weight(1f)
            },
        ) {
            Text(
                track?.title ?: "Nothing playing",
                color = PhoebeUi.primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = if (showAlbumLine) 14.sp else 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track?.artist?.takeIf { it.isNotBlank() } ?: "Pick a track to begin",
                color = if (hasTrack) PhoebeUi.secondaryText else PhoebeUi.mutedText,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.phoebeClickable(
                    enabled = track != null && track.artist.isNotBlank(),
                    onClick = onOpenArtist,
                ),
            )
            if (showAlbumLine) {
                Text(
                    track?.album?.takeIf { it.isNotBlank() } ?: "",
                    color = PhoebeUi.mutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.phoebeClickable(
                        enabled = track != null && track.album.isNotBlank(),
                        onClick = onOpenAlbum,
                    ),
                )
            }
            if (remotePlaybackTarget != null) {
                Text(
                    text = if (remotePlaybackTarget.startsWith("Music Assistant:") || remotePlaybackTarget.startsWith("Controlling ")) remotePlaybackTarget else "Controlling $remotePlaybackTarget",
                    color = PhoebeUi.accentLight,
                    fontSize = if (showAlbumLine) 11.sp else 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (showAudioQuality) {
                AudioQualityText(
                    track = track,
                    compact = true,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
        }
        LikeButton(
            liked = liked,
            enabled = canLike,
            onClick = onToggleLiked,
            modifier = Modifier.size(likeButtonSize),
        )
        if (showListenBrainzFeedback) {
            Spacer(Modifier.width(8.dp))
            ListenBrainzFeedbackControls(
                target = listenBrainzFeedbackTarget,
                onFeedback = onListenBrainzFeedback,
                stackedVotes = true,
            )
        }
    }
}

@Composable
private fun DesktopTransportControlsRow(
    hasTrack: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    buttonSize: Dp,
    playButtonSize: Dp,
    gap: Dp,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
) {
    val skipIconSize = if (buttonSize < 40.dp) 15.dp else 16.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(playButtonSize),
    ) {
        ShuffleIcon(active = shuffle, onClick = onShuffle, buttonSize = buttonSize)
        TransportIcon(PhoebeIcon.Previous, "Previous Track", onPrevious, iconSize = skipIconSize, buttonSize = buttonSize)
        PlayButton(isPlaying, isBuffering, playButtonSize, onToggle, enabled = hasTrack)
        TransportIcon(PhoebeIcon.Next, "Next Track", onNext, iconSize = skipIconSize, buttonSize = buttonSize)
        RepeatIcon(mode = repeat, onClick = onRepeat, buttonSize = buttonSize)
    }
}

@Composable
private fun DesktopTransportSecondaryBar(
    layoutPlan: DesktopTransportLayoutPlan,
    volume: Float,
    showCastControls: Boolean,
    castState: CastState,
    remotePlaybackTarget: String?,
    equalizerEnabled: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    lyricsVisible: Boolean,
    upNextVisible: Boolean,
    upNextToggleEnabled: Boolean,
    ultimateGuitarTrack: Track?,
    overflowActions: Set<DesktopTransportSecondaryAction>,
    overflowHasActiveAction: Boolean,
    transportOptionsOpen: Boolean,
    onTransportOptionsOpenChange: (Boolean) -> Unit,
    onVolume: (Float) -> Unit,
    onCast: () -> Unit,
    onEqualizer: () -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onLyrics: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onToggleUpNext: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(layoutPlan.rightActionGap),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(44.dp),
    ) {
        if (layoutPlan.inlineVolume) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                PhoebeIconView(
                    PhoebeIcon.Volume,
                    tint = PhoebeUi.secondaryText,
                    modifier = Modifier.size(layoutPlan.volumeIconSize),
                )
            }
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                VolumeSlider(
                    volume,
                    onVolume,
                    Modifier.width(layoutPlan.volumeSliderWidth),
                )
            }
        }
        layoutPlan.inlineActions.forEach { action ->
            when (action) {
                DesktopTransportSecondaryAction.Cast -> if (showCastControls) {
                    CastIcon(
                        active = castState.isConnected || remotePlaybackTarget != null,
                        loading = castState.isBuffering,
                        enabled = true,
                        onClick = onCast,
                        buttonSize = layoutPlan.actionButtonSize,
                    )
                }
                DesktopTransportSecondaryAction.Equalizer -> TransportIcon(
                    PhoebeIcon.Equalizer,
                    "Equalizer",
                    onEqualizer,
                    active = equalizerEnabled,
                    buttonSize = layoutPlan.actionButtonSize,
                )
                DesktopTransportSecondaryAction.Visualizer -> VisualizerPresetButton(
                    selected = visualizerPreset,
                    onSelected = onVisualizerPreset,
                    buttonSize = layoutPlan.actionButtonSize,
                )
                DesktopTransportSecondaryAction.Lyrics -> TransportIcon(
                    PhoebeIcon.Lyrics,
                    if (lyricsVisible) "Hide Lyrics" else "Show Lyrics",
                    onLyrics,
                    active = lyricsVisible,
                    buttonSize = layoutPlan.actionButtonSize,
                )
                DesktopTransportSecondaryAction.UltimateGuitar -> ultimateGuitarTrack?.let { guitarTrack ->
                    TransportIcon(
                        PhoebeIcon.Guitar,
                        "Open Ultimate Guitar",
                        { onUltimateGuitar(guitarTrack) },
                        buttonSize = layoutPlan.actionButtonSize,
                    )
                }
                DesktopTransportSecondaryAction.UpNext -> UpNextToggleIcon(
                    visible = upNextVisible,
                    enabled = upNextToggleEnabled,
                    onClick = onToggleUpNext,
                    buttonSize = layoutPlan.actionButtonSize,
                )
            }
        }
        if (overflowActions.isNotEmpty() || !layoutPlan.inlineVolume) {
            Box {
                TransportIcon(
                    PhoebeIcon.More,
                    "More playback options",
                    { onTransportOptionsOpenChange(true) },
                    active = overflowHasActiveAction,
                    buttonSize = layoutPlan.actionButtonSize,
                )
                PlaybackOptionsMenu(
                    expanded = transportOptionsOpen,
                    includeVolume = !layoutPlan.inlineVolume,
                    overflowActions = overflowActions,
                    showCastControls = showCastControls,
                    volume = volume,
                    castState = castState,
                    equalizerEnabled = equalizerEnabled,
                    visualizerPreset = visualizerPreset,
                    lyricsVisible = lyricsVisible,
                    upNextVisible = upNextVisible,
                    upNextToggleEnabled = upNextToggleEnabled,
                    ultimateGuitarTrack = ultimateGuitarTrack,
                    onDismiss = { onTransportOptionsOpenChange(false) },
                    onVolume = onVolume,
                    onCast = onCast,
                    onEqualizer = onEqualizer,
                    onVisualizerPreset = onVisualizerPreset,
                    onLyrics = onLyrics,
                    onUltimateGuitar = onUltimateGuitar,
                    onToggleUpNext = onToggleUpNext,
                )
            }
        }
    }
}

@Composable
fun ListenBrainzFeedbackControls(
    target: ListenBrainzFeedbackTarget,
    onFeedback: (ListenBrainzFeedbackScore) -> Unit,
    modifier: Modifier = Modifier,
    stackedVotes: Boolean = false,
    horizontalVotes: Boolean = false,
    showVoteBorders: Boolean = true,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(
            when {
                horizontalVotes -> 8.dp
                stackedVotes -> 6.dp
                else -> 4.dp
            },
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val loveActive = target.score == ListenBrainzFeedbackScore.Love
        val hateActive = target.score == ListenBrainzFeedbackScore.Hate
        val resolvingTarget = target.enabled && target.recordingMsid.isNullOrBlank()
        val resolvingFeedback = resolvingTarget || target.loadingScore
        val canSubmitFeedback = target.available && !target.loadingScore && target.submittingScore == null
        if (stackedVotes) {
            ListenBrainzFeedbackVoteStack(
                target = target,
                resolvingFeedback = resolvingFeedback,
                canSubmitFeedback = canSubmitFeedback,
                onFeedback = onFeedback,
            )
        } else if (horizontalVotes) {
            ListenBrainzFeedbackVoteButton(
                icon = PhoebeIcon.ThumbsUp,
                label = "Love on ListenBrainz",
                active = loveActive,
                loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Love,
                enabled = canSubmitFeedback,
                onClick = { onFeedback(if (loveActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Love) },
                modifier = Modifier.size(width = 46.dp, height = 40.dp),
                iconSize = 20.dp,
                showBorder = showVoteBorders,
            )
            ListenBrainzFeedbackVoteButton(
                icon = PhoebeIcon.ThumbsDown,
                label = "Hate on ListenBrainz",
                active = hateActive,
                loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Hate,
                enabled = canSubmitFeedback,
                onClick = { onFeedback(if (hateActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Hate) },
                modifier = Modifier.size(width = 46.dp, height = 40.dp),
                iconSize = 20.dp,
                showBorder = showVoteBorders,
            )
        } else {
            ListenBrainzFeedbackButton(
                icon = PhoebeIcon.Heart,
                label = "Love on ListenBrainz",
                active = loveActive,
                loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Love,
                enabled = canSubmitFeedback,
                onClick = { onFeedback(if (loveActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Love) },
            )
            ListenBrainzFeedbackTextButton(
                label = "Hate",
                active = hateActive,
                loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Hate,
                enabled = canSubmitFeedback,
                onClick = { onFeedback(if (hateActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Hate) },
            )
        }
    }
}

@Composable
private fun ListenBrainzFeedbackVoteStack(
    target: ListenBrainzFeedbackTarget,
    resolvingFeedback: Boolean,
    canSubmitFeedback: Boolean,
    onFeedback: (ListenBrainzFeedbackScore) -> Unit,
) {
    val loveActive = target.score == ListenBrainzFeedbackScore.Love
    val hateActive = target.score == ListenBrainzFeedbackScore.Hate
    Column(
        modifier = Modifier
            .width(42.dp)
            .height(60.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ListenBrainzFeedbackVoteButton(
            icon = PhoebeIcon.ThumbsUp,
            label = "Love on ListenBrainz",
            active = loveActive,
            loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Love,
            enabled = canSubmitFeedback,
            onClick = { onFeedback(if (loveActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Love) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            iconSize = 20.dp,
            contentPadding = 2.dp,
        )
        ListenBrainzFeedbackVoteButton(
            icon = PhoebeIcon.ThumbsDown,
            label = "Hate on ListenBrainz",
            active = hateActive,
            loading = resolvingFeedback || target.submittingScore == ListenBrainzFeedbackScore.Hate,
            enabled = canSubmitFeedback,
            onClick = { onFeedback(if (hateActive) ListenBrainzFeedbackScore.Clear else ListenBrainzFeedbackScore.Hate) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            iconSize = 20.dp,
            contentPadding = 2.dp,
        )
    }
}

@Composable
private fun ListenBrainzFeedbackVoteButton(
    icon: PhoebeIcon,
    label: String,
    active: Boolean,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    contentPadding: Dp = 0.dp,
    showBorder: Boolean = true,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (active) PhoebeUi.accent.copy(alpha = 0.18f) else Color.Transparent)
            .then(
                if (showBorder) {
                    Modifier.border(
                        BorderStroke(1.dp, if (active) PhoebeUi.accent.copy(alpha = 0.28f) else PhoebeUi.border.copy(alpha = 0.45f)),
                        shape,
                    )
                } else {
                    Modifier
                },
            )
            .phoebeClickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            PhoebeLoadingBorder(
                modifier = Modifier.matchParentSize(),
                radius = 7.dp,
                strokeWidth = 1.5.dp,
                label = "listenbrainz-feedback-loading",
            )
        }
        PhoebeIconView(
            icon,
            tint = if (active) PhoebeUi.accentLight else PhoebeUi.secondaryText,
            modifier = Modifier.size(iconSize).padding(contentPadding),
        )
    }
}

@Composable
private fun ListenBrainzFeedbackButton(
    icon: PhoebeIcon,
    label: String,
    active: Boolean,
    loading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) PhoebeUi.accent.copy(alpha = 0.18f) else Color.Transparent)
            .phoebeClickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            PhoebeLoadingBorder(
                modifier = Modifier.matchParentSize(),
                radius = 999.dp,
                strokeWidth = 1.5.dp,
                label = "listenbrainz-feedback-loading",
            )
        }
        PhoebeIconView(
            icon,
            tint = if (active) PhoebeUi.accentLight else PhoebeUi.secondaryText,
            modifier = Modifier.size(17.dp),
            filled = active,
        )
    }
}

@Composable
private fun ListenBrainzFeedbackTextButton(
    label: String,
    active: Boolean,
    loading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .height(34.dp)
            .widthIn(min = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) PhoebeUi.accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(
                BorderStroke(1.dp, if (active) PhoebeUi.accent.copy(alpha = 0.28f) else PhoebeUi.border.copy(alpha = 0.55f)),
                RoundedCornerShape(999.dp),
            )
            .phoebeClickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = "$label on ListenBrainz" }
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            PhoebeLoadingBorder(
                modifier = Modifier.matchParentSize(),
                radius = 999.dp,
                strokeWidth = 1.5.dp,
                label = "listenbrainz-feedback-loading",
            )
        }
        Text(
            label,
            color = if (active) PhoebeUi.accentLight else PhoebeUi.secondaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlaybackOptionsMenu(
    expanded: Boolean,
    includeVolume: Boolean,
    overflowActions: Set<DesktopTransportSecondaryAction>,
    showCastControls: Boolean,
    volume: Float,
    castState: CastState,
    equalizerEnabled: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    lyricsVisible: Boolean,
    upNextVisible: Boolean,
    upNextToggleEnabled: Boolean,
    ultimateGuitarTrack: Track?,
    onDismiss: () -> Unit,
    onVolume: (Float) -> Unit,
    onCast: () -> Unit,
    onEqualizer: () -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onLyrics: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onToggleUpNext: () -> Unit,
) {
    SuppressVisualizerHtmlOverlay(expanded)
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (includeVolume) {
            Row(
                modifier = Modifier
                    .width(224.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PhoebeIconView(PhoebeIcon.Volume, tint = PhoebeUi.secondaryText, modifier = Modifier.size(18.dp))
                VolumeSlider(volume, onVolume, Modifier.weight(1f))
            }
        }
        if (showCastControls && DesktopTransportSecondaryAction.Cast in overflowActions) {
            PlaybackOptionsMenuItem(
                icon = PhoebeIcon.Cast,
                text = when {
                    castState.isBuffering -> "Connecting to Chromecast"
                    castState.isConnected -> "Casting"
                    castState.isAvailable -> "Cast"
                    else -> "Cast unavailable"
                },
                active = castState.isConnected || castState.isBuffering,
                enabled = (castState.isAvailable || castState.isConnected) && !castState.isBuffering,
                onClick = {
                    onCast()
                    onDismiss()
                },
            )
        }
        if (DesktopTransportSecondaryAction.Equalizer in overflowActions) {
            PlaybackOptionsMenuItem(
                icon = PhoebeIcon.Equalizer,
                text = "Equalizer",
                active = equalizerEnabled,
                onClick = {
                    onEqualizer()
                    onDismiss()
                },
            )
        }
        if (DesktopTransportSecondaryAction.Visualizer in overflowActions) {
            visualizerQuickChoices().forEach { preset ->
                val active = visualizerChoiceActive(preset, visualizerPreset)
                PlaybackOptionsMenuItem(
                    icon = if (preset is NowPlayingVisualizerPreset.Artwork) {
                        PhoebeIcon.Music
                    } else {
                        PhoebeIcon.Visualizer
                    },
                    text = preset.label,
                    active = active,
                    onClick = {
                        onVisualizerPreset(preset)
                        onDismiss()
                    },
                )
            }
        }
        if (DesktopTransportSecondaryAction.Lyrics in overflowActions) {
            PlaybackOptionsMenuItem(
                icon = PhoebeIcon.Lyrics,
                text = if (lyricsVisible) "Hide Lyrics" else "Show Lyrics",
                active = lyricsVisible,
                onClick = {
                    onLyrics()
                    onDismiss()
                },
            )
        }
        if (ultimateGuitarTrack != null) {
            PlaybackOptionsMenuItem(
                icon = PhoebeIcon.Guitar,
                text = "Open Ultimate Guitar",
                active = false,
                onClick = {
                    onUltimateGuitar(ultimateGuitarTrack)
                    onDismiss()
                },
            )
        }
        if (DesktopTransportSecondaryAction.UpNext in overflowActions) {
            PlaybackOptionsMenuItem(
                icon = PhoebeIcon.Queue,
                text = if (upNextVisible) "Hide Up Next" else "Show Up Next",
                active = upNextVisible,
                enabled = upNextToggleEnabled,
                onClick = {
                    onToggleUpNext()
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun PlaybackOptionsMenuItem(
    icon: PhoebeIcon,
    text: String,
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text,
                color = if (enabled) PhoebeUi.primaryText else PhoebeUi.mutedText,
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            )
        },
        leadingIcon = {
            PhoebeIconView(
                icon,
                tint = when {
                    !enabled -> PhoebeUi.mutedText.copy(alpha = 0.45f)
                    active -> PhoebeUi.accentLight
                    else -> PhoebeUi.secondaryText
                },
                modifier = Modifier.size(18.dp),
            )
        },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun BottomTransportArtworkShadow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val shadowColor = Color.Black.copy(alpha = 0.24f)
    Box(
        modifier.shadow(
            elevation = 12.dp,
            shape = shape,
            clip = false,
            ambientColor = shadowColor,
            spotColor = shadowColor,
        ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun ShuffleIcon(active: Boolean, onClick: () -> Unit, buttonSize: Dp = 44.dp) {
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (active) PhoebeUi.accent.copy(alpha = 0.16f) else Color.Transparent)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = if (active) "Shuffle on" else "Shuffle off" },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (active) PhoebeUi.accentLight else PhoebeUi.primaryText
        PhoebeIconView(
            PhoebeIcon.InterwovenArrows,
            tint = tint,
            modifier = Modifier.size(if (buttonSize < 40.dp) 18.dp else 20.dp),
        )
    }
}

@Composable
fun RepeatIcon(mode: RepeatMode, onClick: () -> Unit, buttonSize: Dp = 44.dp) {
    val active = mode != RepeatMode.Off
    val label = when (mode) {
        RepeatMode.Off -> "Repeat off"
        RepeatMode.One -> "Repeat one"
        RepeatMode.All -> "Repeat all"
    }
    val badgeHorizontalPadding = if (buttonSize < 40.dp) 6.dp else 8.dp
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (active) PhoebeUi.accent.copy(alpha = 0.16f) else Color.Transparent)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        when (mode) {
            RepeatMode.Off -> PhoebeIconView(
                PhoebeIcon.Repeat,
                tint = PhoebeUi.primaryText,
                modifier = Modifier.size(if (buttonSize < 40.dp) 18.dp else 20.dp),
            )
            RepeatMode.One -> Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(PhoebeUi.accentLight)
                    .padding(horizontal = badgeHorizontalPadding, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "1",
                    color = PhoebeUi.canvasBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            RepeatMode.All -> Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(PhoebeUi.accentLight)
                    .padding(horizontal = badgeHorizontalPadding, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "All",
                    color = PhoebeUi.canvasBackground,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.02.em,
                )
            }
        }
    }
}

@Composable
fun UpNextToggleIcon(visible: Boolean, enabled: Boolean, onClick: () -> Unit, buttonSize: Dp = 40.dp) {
    val tint = when {
        !enabled -> PhoebeUi.mutedText.copy(alpha = 0.35f)
        visible -> PhoebeUi.accentLight
        else -> PhoebeUi.secondaryText
    }
    Box(
        Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (visible) PhoebeUi.accent.copy(alpha = 0.16f) else Color.Transparent)
            .let { if (enabled) it.phoebeClickable(onClick = onClick) else it }
            .semantics { contentDescription = if (visible) "Hide Up Next" else "Show Up Next" },
        contentAlignment = Alignment.Center,
    ) {
        PhoebeIconView(PhoebeIcon.Queue, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun CastIcon(
    active: Boolean,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 40.dp,
) {
    val strokeColor = when {
        loading -> PhoebeUi.accentLight
        active -> PhoebeUi.accentLight
        enabled -> PhoebeUi.secondaryText
        else -> PhoebeUi.mutedText.copy(alpha = 0.45f)
    }
    Box(
        modifier
            .size(buttonSize)
            .clip(CircleShape)
            .background(if (active || loading) PhoebeUi.accent.copy(alpha = 0.14f) else Color.Transparent)
            .phoebeClickable(enabled = enabled && !loading, onClick = onClick)
            .semantics {
                contentDescription = when {
                    loading -> "Connecting to Chromecast"
                    active -> "Casting"
                    enabled -> "Cast"
                    else -> "Cast unavailable"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = PhoebeUi.accentLight,
                strokeWidth = 2.dp,
            )
            return@Box
        }
        PhoebeIconView(PhoebeIcon.Cast, tint = strokeColor, modifier = Modifier.size(20.dp))
    }
}
