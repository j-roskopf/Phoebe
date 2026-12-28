package com.phoebe.app.feature.playback

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoebe.app.data.ListenBrainzFeedbackScore
import com.phoebe.app.data.ListenBrainzFeedbackTarget
import com.phoebe.app.domain.EqualizerProfile
import com.phoebe.app.domain.NowPlayingVisualizerPreset
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.StreamingQuality
import com.phoebe.app.domain.Track
import com.phoebe.app.domain.UpNextDividerMarker
import com.phoebe.app.domain.canTogglePlexLike
import com.phoebe.app.platform.isDesktopPlatform
import com.phoebe.app.platform.prefersReducedArtworkEffects
import com.phoebe.app.player.CastState
import com.phoebe.app.player.StreamingPlaybackPolicyHolder
import com.phoebe.app.ui.AudioQualityBadge
import com.phoebe.app.ui.AutoScrollingText
import com.phoebe.app.ui.EmptyNowPlayingArtworkSlot
import com.phoebe.app.ui.FlippableSongArtwork
import com.phoebe.app.ui.LocalContinuousMotionEnabled
import com.phoebe.app.ui.LocalLikeActions
import com.phoebe.app.ui.LocalTrackNavigationActions
import com.phoebe.app.ui.PhoebeDesignSystem
import com.phoebe.app.ui.PhoebeIcon
import com.phoebe.app.ui.PhoebeIconView
import com.phoebe.app.ui.PhoebeUi
import com.phoebe.app.ui.PlatformBackHandler
import com.phoebe.app.ui.PlayButton
import com.phoebe.app.ui.ProgressLine
import com.phoebe.app.ui.RetainedLazyListStates
import com.phoebe.app.ui.SectionLabel
import com.phoebe.app.ui.TrackArtworkImage
import com.phoebe.app.ui.TransportIcon
import com.phoebe.app.ui.VolumeSlider
import com.phoebe.app.ui.phoebeClickable
import com.phoebe.app.ui.phoebeShellBackground
import com.phoebe.app.ui.playerHeroArtworkMaxDecodeDimension
import com.phoebe.app.ui.rememberTimelineBufferedPositionMs
import com.phoebe.app.ui.trackWaveformSeed
import com.phoebe.app.ui.windowTopPadding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val DesktopNowPlayingRootTag = "desktop-now-playing-root"
const val DesktopNowPlayingArtworkTag = "desktop-now-playing-artwork"
const val DesktopNowPlayingQueuePanelTag = "desktop-now-playing-queue-panel"
const val DesktopNowPlayingLyricsPanelTag = "desktop-now-playing-lyrics-panel"
const val DesktopNowPlayingVisualizerFullscreenTag = "desktop-now-playing-visualizer-fullscreen"

@Composable
fun DesktopNowPlayingView(
    track: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker? = null,
    keepPlayingEnabled: Boolean = false,
    previousTrack: Track? = null,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    positionMs: Long = 0L,
    bufferedPositionMs: Long = 0L,
    positionMsProvider: (() -> Long)? = null,
    bufferedPositionMsProvider: (() -> Long)? = null,
    currentIndex: Int = -1,
    castState: CastState = CastState(),
    remotePlaybackTarget: String? = null,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget = ListenBrainzFeedbackTarget(),
    equalizerProfile: EqualizerProfile = EqualizerProfile.Default,
    persistEqualizerSettings: Boolean = false,
    equalizerRemoteUnavailable: Boolean = false,
    visualizerPreset: NowPlayingVisualizerPreset = NowPlayingVisualizerPreset.Default,
    visualizerFullscreenAvailable: Boolean = isVisualizerFullscreenAvailable(visualizerPreset),
    showUltimateGuitarButton: Boolean = true,
    blurredArtworkAppearance: Boolean = true,
    tintedBackgroundGradient: Boolean = false,
    effectiveStreamingQuality: StreamingQuality = StreamingQuality.Original,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipQueueBy: (Int) -> Unit = {},
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit = {},
    onSeek: (Long) -> Unit,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit = {},
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    onOpenSongDetail: (Track) -> Unit = {},
    onCast: () -> Unit = {},
    onLyrics: () -> Unit = {},
    onUltimateGuitar: (Track) -> Unit = {},
    onEqualizerEnabled: (Boolean) -> Unit = {},
    onEqualizerBandCount: (Int) -> Unit = {},
    onEqualizerGain: (Int, Float) -> Unit = { _, _ -> },
    onEqualizerReset: () -> Unit = {},
    onPersistEqualizerSettings: (Boolean) -> Unit = {},
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit = {},
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit = {},
    onBack: () -> Unit,
    panelState: DesktopNowPlayingPanelState = DesktopNowPlayingPanelState(),
    onPanelStateChange: (DesktopNowPlayingPanelState) -> Unit = {},
    modifier: Modifier = Modifier,
    lyricsContent: (@Composable (Modifier) -> Unit)? = null,
) {
    val readPositionMs = positionMsProvider ?: { positionMs }
    val readBufferedPositionMs = bufferedPositionMsProvider ?: { bufferedPositionMs }
    val isRadio = track?.id?.startsWith("radio:") == true
    val hasEmbeddedLyrics = lyricsContent != null && !isRadio

    var equalizerOpen by remember { mutableStateOf(false) }
    var companionTab by remember { mutableStateOf(panelState.companionTab) }
    var companionRailVisible by remember { mutableStateOf(panelState.companionRailVisible) }
    var widescreenLyricsVisible by remember { mutableStateOf(panelState.lyricsVisible) }
    var widescreenQueueVisible by remember { mutableStateOf(panelState.queueVisible) }
    var portraitCompanionExpanded by remember { mutableStateOf(false) }
    var artworkAspectFit by remember { mutableStateOf(false) }
    var visualizerFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(visualizerFullscreenAvailable) {
        if (!visualizerFullscreenAvailable) {
            visualizerFullscreen = false
        }
    }

    fun updatePanelState(transform: (DesktopNowPlayingPanelState) -> DesktopNowPlayingPanelState) {
        val current = DesktopNowPlayingPanelState(
            companionTab = companionTab,
            companionRailVisible = companionRailVisible,
            lyricsVisible = widescreenLyricsVisible,
            queueVisible = widescreenQueueVisible,
        )
        val next = transform(current)
        if (next == current) return
        companionTab = next.companionTab
        companionRailVisible = next.companionRailVisible
        widescreenLyricsVisible = next.lyricsVisible
        widescreenQueueVisible = next.queueVisible
        onPanelStateChange(next)
    }

    // Radio has no lyrics rail; render Up Next without replacing the remembered tab so the
    // user's Lyrics selection comes back when regular playback resumes.
    val activeCompanionTab = if (isRadio) {
        DesktopNowPlayingCompanionTab.UpNext
    } else {
        companionTab
    }

    PlatformBackHandler(
        enabled = true,
        onBack = {
            if (visualizerFullscreen && visualizerFullscreenAvailable) {
                visualizerFullscreen = false
            } else if (portraitCompanionExpanded) {
                portraitCompanionExpanded = false
            } else {
                onBack()
            }
        },
    )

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

    val likeActions = LocalLikeActions.current
    val trackNavigationActions = LocalTrackNavigationActions.current
    val queueListState = RetainedLazyListStates.remember("desktop-now-playing-up-next-list")

    val canLike = track != null && (isRadio || (likeActions.likesEnabled && track.canTogglePlexLike()))
    val liked = track != null && likeActions.isLiked(track)
    val showListenBrainzFeedback = track != null &&
        !isRadio &&
        listenBrainzFeedbackTarget.enabled &&
        listenBrainzFeedbackTarget.trackId == track.id
    val ultimateGuitarTrack = track?.takeIf {
        !isRadio && showUltimateGuitarButton && it.title.isNotBlank()
    }
    val playingQuality = track?.let {
        StreamingPlaybackPolicyHolder.artworkQuality(it.id, effectiveStreamingQuality)
    } ?: effectiveStreamingQuality

    BoxWithConstraints(
        modifier = modifier
            .testTag(DesktopNowPlayingRootTag)
            .phoebeShellBackground(
                tintedGradient = tintedBackgroundGradient,
                center = Offset(520f, 120f),
                radius = 1200f,
                radialTintStrength = 0.85f,
            )
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    if (visualizerFullscreen && visualizerFullscreenAvailable) {
                        visualizerFullscreen = false
                    } else if (portraitCompanionExpanded) {
                        portraitCompanionExpanded = false
                    } else {
                        onBack()
                    }
                    true
                } else {
                    false
                }
            },
    ) {
        val spec = remember(
            maxWidth,
            maxHeight,
            companionRailVisible,
            widescreenQueueVisible,
            widescreenLyricsVisible,
            hasEmbeddedLyrics,
        ) {
            val isWidescreen = classifyDesktopNowPlayingMode(maxWidth, maxHeight) ==
                DesktopNowPlayingLayoutMode.WidescreenDesktop
            computeDesktopNowPlayingLayoutSpec(
                width = maxWidth,
                height = maxHeight,
                showQueueRail = if (isWidescreen) widescreenQueueVisible else companionRailVisible,
                showLyricsRail = if (isWidescreen) widescreenLyricsVisible else false,
                hasLyrics = hasEmbeddedLyrics,
            )
        }

        // Layer 0: Living full-viewport blurred artwork atmosphere spanning the entire window
        if (
            track != null &&
            blurredArtworkAppearance &&
            !prefersReducedArtworkEffects() &&
            PhoebeUi.design != PhoebeDesignSystem.Brutalist
        ) {
            LivingAmbientArtworkBackdrop(
                track = track,
                isPlaying = isPlaying,
                modifier = Modifier.fillMaxSize(),
            )
        }

        fun handleLyricsToggle() {
            if (!hasEmbeddedLyrics) {
                onLyrics()
                return
            }
            when (spec.mode) {
                DesktopNowPlayingLayoutMode.WidescreenDesktop -> {
                    updatePanelState { it.copy(lyricsVisible = !it.lyricsVisible) }
                }
                DesktopNowPlayingLayoutMode.TabletPortrait -> {
                    if (portraitCompanionExpanded && activeCompanionTab == DesktopNowPlayingCompanionTab.Lyrics) {
                        portraitCompanionExpanded = false
                    } else {
                        updatePanelState { it.copy(companionTab = DesktopNowPlayingCompanionTab.Lyrics) }
                        portraitCompanionExpanded = true
                    }
                }
                DesktopNowPlayingLayoutMode.TabletLandscape,
                DesktopNowPlayingLayoutMode.Desktop,
                -> {
                    if (companionRailVisible && activeCompanionTab == DesktopNowPlayingCompanionTab.Lyrics) {
                        updatePanelState { it.copy(companionRailVisible = false) }
                    } else {
                        updatePanelState {
                            it.copy(
                                companionTab = DesktopNowPlayingCompanionTab.Lyrics,
                                companionRailVisible = true,
                            )
                        }
                    }
                }
            }
        }

        fun handleUpNextToggle() {
            when (spec.mode) {
                DesktopNowPlayingLayoutMode.WidescreenDesktop -> {
                    updatePanelState { it.copy(queueVisible = !it.queueVisible) }
                }
                DesktopNowPlayingLayoutMode.TabletPortrait -> {
                    if (portraitCompanionExpanded && activeCompanionTab == DesktopNowPlayingCompanionTab.UpNext) {
                        portraitCompanionExpanded = false
                    } else {
                        updatePanelState { it.copy(companionTab = DesktopNowPlayingCompanionTab.UpNext) }
                        portraitCompanionExpanded = true
                    }
                }
                DesktopNowPlayingLayoutMode.TabletLandscape,
                DesktopNowPlayingLayoutMode.Desktop,
                -> {
                    if (companionRailVisible && activeCompanionTab == DesktopNowPlayingCompanionTab.UpNext) {
                        updatePanelState { it.copy(companionRailVisible = false) }
                    } else {
                        updatePanelState {
                            it.copy(
                                companionTab = DesktopNowPlayingCompanionTab.UpNext,
                                companionRailVisible = true,
                            )
                        }
                    }
                }
            }
        }

        val lyricsActive = when {
            !hasEmbeddedLyrics -> false
            spec.mode == DesktopNowPlayingLayoutMode.WidescreenDesktop -> widescreenLyricsVisible
            spec.mode == DesktopNowPlayingLayoutMode.TabletPortrait ->
                portraitCompanionExpanded && activeCompanionTab == DesktopNowPlayingCompanionTab.Lyrics
            else -> companionRailVisible && activeCompanionTab == DesktopNowPlayingCompanionTab.Lyrics
        }
        val upNextActive = when (spec.mode) {
            DesktopNowPlayingLayoutMode.WidescreenDesktop -> widescreenQueueVisible
            DesktopNowPlayingLayoutMode.TabletPortrait ->
                portraitCompanionExpanded && activeCompanionTab == DesktopNowPlayingCompanionTab.UpNext
            else -> companionRailVisible && activeCompanionTab == DesktopNowPlayingCompanionTab.UpNext
        }

        val showingVisualizerFullscreen = visualizerFullscreen &&
            visualizerFullscreenAvailable &&
            track != null
        if (showingVisualizerFullscreen) {
            NowPlayingVisualizerFullscreen(
                preset = visualizerPreset,
                track = track,
                isPlaying = isPlaying,
                positionMs = readPositionMs(),
                onDismissRequest = { visualizerFullscreen = false },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(DesktopNowPlayingVisualizerFullscreenTag),
            )
        } else if (track == null) {
            Box(Modifier.fillMaxSize()) {
                DesktopNowPlayingEmptyStage(
                    onBack = onBack,
                    modifier = Modifier.fillMaxSize(),
                )
                FloatingTopChromeBar(
                    track = null,
                    playingQuality = playingQuality,
                    spec = spec,
                    castState = castState,
                    remotePlaybackTarget = remotePlaybackTarget,
                    hasEmbeddedLyrics = false,
                    widescreenLyricsVisible = false,
                    widescreenQueueVisible = false,
                    companionRailVisible = false,
                    onCollapse = onBack,
                    onCast = onCast,
                    onToggleWidescreenLyrics = {},
                    onToggleWidescreenQueue = {},
                    onToggleCompanionRail = {},
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        } else {
            when (spec.mode) {
                DesktopNowPlayingLayoutMode.TabletPortrait -> {
                    TabletPortraitCinemaExperience(
                        track = track,
                        previousTrack = previousTrack,
                        upNext = upNext,
                        upNextDivider = upNextDivider,
                        keepPlayingEnabled = keepPlayingEnabled,
                        currentIndex = currentIndex,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        shuffle = shuffle,
                        repeat = repeat,
                        volume = volume,
                        positionMsProvider = readPositionMs,
                        bufferedPositionMsProvider = readBufferedPositionMs,
                        playingQuality = playingQuality,
                        castState = castState,
                        remotePlaybackTarget = remotePlaybackTarget,
                        canLike = canLike,
                        liked = liked,
                        showListenBrainzFeedback = showListenBrainzFeedback,
                        listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                        equalizerActive = equalizerProfile.enabled,
                        visualizerPreset = visualizerPreset,
                        ultimateGuitarTrack = ultimateGuitarTrack,
                        hasEmbeddedLyrics = hasEmbeddedLyrics,
                        lyricsActive = lyricsActive,
                        upNextActive = upNextActive,
                        artworkAspectFit = artworkAspectFit,
                        companionExpanded = portraitCompanionExpanded,
                        companionTab = activeCompanionTab,
                        spec = spec,
                        queueListState = queueListState,
                        onCollapse = onBack,
                        onToggleArtworkFit = { artworkAspectFit = !artworkAspectFit },
                        onToggleLiked = { likeActions.onToggleLiked(track) },
                        onListenBrainzFeedback = onListenBrainzFeedback,
                        onLyricsClick = ::handleLyricsToggle,
                        onUpNextClick = ::handleUpNextToggle,
                        onEqualizer = { equalizerOpen = true },
                        onUltimateGuitar = onUltimateGuitar,
                        onVisualizerPreset = onVisualizerPreset,
                        onCast = onCast,
                        onToggle = onToggle,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onSkipQueueBy = onSkipQueueBy,
                        onShuffle = onShuffle,
                        onRepeat = onRepeat,
                        onVolume = onVolume,
                        onSeek = onSeek,
                        onOpenSongDetail = onOpenSongDetail,
                        onOpenArtist = { trackNavigationActions.onOpenArtistForTrack(track) },
                        onOpenAlbum = { trackNavigationActions.onOpenAlbumForTrack(track) },
                        onCompanionExpandedChange = { portraitCompanionExpanded = it },
                        onCompanionTabChange = { tab -> updatePanelState { it.copy(companionTab = tab) } },
                        onPlayQueue = onPlayQueue,
                        onClearQueue = onClearQueue,
                        onKeepPlayingEnabled = onKeepPlayingEnabled,
                        onMoveUpNext = onMoveUpNext,
                        onRemoveUpNext = onRemoveUpNext,
                        lyricsContent = lyricsContent,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                DesktopNowPlayingLayoutMode.TabletLandscape,
                DesktopNowPlayingLayoutMode.Desktop,
                DesktopNowPlayingLayoutMode.WidescreenDesktop,
                -> {
                    LandscapeCinemaExperience(
                        track = track,
                        previousTrack = previousTrack,
                        upNext = upNext,
                        upNextDivider = upNextDivider,
                        keepPlayingEnabled = keepPlayingEnabled,
                        currentIndex = currentIndex,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        shuffle = shuffle,
                        repeat = repeat,
                        volume = volume,
                        positionMsProvider = readPositionMs,
                        bufferedPositionMsProvider = readBufferedPositionMs,
                        playingQuality = playingQuality,
                        castState = castState,
                        remotePlaybackTarget = remotePlaybackTarget,
                        canLike = canLike,
                        liked = liked,
                        showListenBrainzFeedback = showListenBrainzFeedback,
                        listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                        equalizerActive = equalizerProfile.enabled,
                        visualizerPreset = visualizerPreset,
                        ultimateGuitarTrack = ultimateGuitarTrack,
                        hasEmbeddedLyrics = hasEmbeddedLyrics,
                        lyricsActive = lyricsActive,
                        upNextActive = upNextActive,
                        widescreenLyricsVisible = widescreenLyricsVisible,
                        widescreenQueueVisible = widescreenQueueVisible,
                        companionRailVisible = companionRailVisible,
                        artworkAspectFit = artworkAspectFit,
                        companionTab = activeCompanionTab,
                        spec = spec,
                        queueListState = queueListState,
                        showVisualizerFullscreen = visualizerFullscreenAvailable,
                        onOpenVisualizerFullscreen = { visualizerFullscreen = true },
                        onCollapse = onBack,
                        onToggleArtworkFit = { artworkAspectFit = !artworkAspectFit },
                        onToggleLiked = { likeActions.onToggleLiked(track) },
                        onListenBrainzFeedback = onListenBrainzFeedback,
                        onLyricsClick = ::handleLyricsToggle,
                        onUpNextClick = ::handleUpNextToggle,
                        onToggleWidescreenLyrics = { updatePanelState { it.copy(lyricsVisible = !it.lyricsVisible) } },
                        onToggleWidescreenQueue = { updatePanelState { it.copy(queueVisible = !it.queueVisible) } },
                        onToggleCompanionRail = { updatePanelState { it.copy(companionRailVisible = !it.companionRailVisible) } },
                        onEqualizer = { equalizerOpen = true },
                        onUltimateGuitar = onUltimateGuitar,
                        onVisualizerPreset = onVisualizerPreset,
                        onCast = onCast,
                        onToggle = onToggle,
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onSkipQueueBy = onSkipQueueBy,
                        onShuffle = onShuffle,
                        onRepeat = onRepeat,
                        onVolume = onVolume,
                        onSeek = onSeek,
                        onOpenSongDetail = onOpenSongDetail,
                        onOpenArtist = { trackNavigationActions.onOpenArtistForTrack(track) },
                        onOpenAlbum = { trackNavigationActions.onOpenAlbumForTrack(track) },
                        onCompanionTabChange = { tab -> updatePanelState { it.copy(companionTab = tab) } },
                        onPlayQueue = onPlayQueue,
                        onClearQueue = onClearQueue,
                        onKeepPlayingEnabled = onKeepPlayingEnabled,
                        onMoveUpNext = onMoveUpNext,
                        onRemoveUpNext = onRemoveUpNext,
                        lyricsContent = lyricsContent,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/**
 * Full-viewport slowly breathing blurred artwork wash that unifies the hero artwork
 * stage and translucent Lyrics / Up Next columns in one continuous color atmosphere.
 */
@Composable
private fun LivingAmbientArtworkBackdrop(
    track: Track,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalContinuousMotionEnabled.current
    val canvasColor = PhoebeUi.canvasBackground
    val animateAmbient = motionEnabled && isPlaying
    val breathScaleProvider: () -> Float
    val driftXProvider: () -> Float
    if (animateAmbient) {
        val infiniteTransition = rememberInfiniteTransition(label = "ambient-artwork-breath")
        val breathScaleState = infiniteTransition.animateFloat(
            initialValue = 1.18f,
            targetValue = 1.27f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Reverse,
            ),
            label = "ambient-breath-scale",
        )
        val driftXState = infiniteTransition.animateFloat(
            initialValue = -18f,
            targetValue = 18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = AnimRepeatMode.Reverse,
            ),
            label = "ambient-drift-x",
        )
        breathScaleProvider = { breathScaleState.value }
        driftXProvider = { driftXState.value }
    } else {
        breathScaleProvider = { 1.20f }
        driftXProvider = { 0f }
    }

    Box(modifier = modifier.clipToBounds()) {
        Crossfade(
            targetState = track,
            animationSpec = tween(durationMillis = if (motionEnabled) 680 else 0),
            label = "ambient-track-crossfade",
            modifier = Modifier.fillMaxSize(),
        ) { ambientTrack ->
            TrackArtworkImage(
                track = ambientTrack,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = breathScaleProvider()
                        scaleX = s
                        scaleY = s
                        translationX = driftXProvider()
                        alpha = 0.44f
                    }
                    .blur(72.dp),
                radius = 0.dp,
                elevated = false,
                maxDecodeDimension = 128,
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to canvasColor.copy(alpha = 0.56f),
                                0.50f to canvasColor.copy(alpha = 0.68f),
                                1.00f to canvasColor.copy(alpha = 0.86f),
                            ),
                        ),
                    )
                },
        )
    }
}

/**
 * Top clearance for the Now Playing chrome. Only desktop windows merge their title bar
 * into the app content (macOS draws its traffic lights over the full-bleed overlay), so
 * only there does the collapse control need to sit below the system buttons -- and even
 * then tighter than the sidebar's full title-bar clearance. Tablets and phones have no
 * native window buttons, so the chevron stays top-aligned with the quality indicator.
 */
@Composable
private fun nowPlayingTopChromeInset(): Dp {
    if (!isDesktopPlatform()) return 0.dp
    return (windowTopPadding() - 16.dp).coerceAtLeast(0.dp)
}

@Composable
private fun FloatingTopChromeBar(
    track: Track?,
    playingQuality: StreamingQuality,
    spec: DesktopNowPlayingLayoutSpec,
    castState: CastState,
    remotePlaybackTarget: String?,
    hasEmbeddedLyrics: Boolean,
    widescreenLyricsVisible: Boolean,
    widescreenQueueVisible: Boolean,
    companionRailVisible: Boolean,
    onCollapse: () -> Unit,
    onCast: () -> Unit,
    onToggleWidescreenLyrics: () -> Unit,
    onToggleWidescreenQueue: () -> Unit,
    onToggleCompanionRail: () -> Unit,
    showVisualizerFullscreen: Boolean = false,
    onOpenVisualizerFullscreen: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        // The collapse control has to clear the macOS traffic lights in the top-left.
        FloatingArtworkIconButton(
            icon = PhoebeIcon.ChevronDown,
            description = "Collapse player",
            onClick = onCollapse,
            modifier = Modifier.padding(
                start = 20.dp,
                top = nowPlayingTopChromeInset() + 8.dp,
            ),
        )
        Spacer(Modifier.weight(1f))
        if (track != null) {
            // Quality badge and panel pills stay pinned to the top-right edge of the stage.
            Row(
                modifier = Modifier.padding(top = 8.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FloatingCastIconButton(
                    castState = castState,
                    remotePlaybackTarget = remotePlaybackTarget,
                    onCast = onCast,
                )
                AudioQualityBadge(
                    track = track,
                    onArtwork = true,
                    playingQuality = playingQuality,
                )
                if (spec.mode == DesktopNowPlayingLayoutMode.WidescreenDesktop) {
                    if (hasEmbeddedLyrics) {
                        FloatingArtworkTogglePill(
                            icon = PhoebeIcon.Lyrics,
                            label = "Lyrics",
                            active = widescreenLyricsVisible,
                            description = if (widescreenLyricsVisible) "Hide Lyrics column" else "Show Lyrics column",
                            onClick = onToggleWidescreenLyrics,
                        )
                    }
                    FloatingArtworkTogglePill(
                        icon = PhoebeIcon.Queue,
                        label = "Up Next",
                        active = widescreenQueueVisible,
                        description = if (widescreenQueueVisible) "Hide Up Next column" else "Show Up Next column",
                        onClick = onToggleWidescreenQueue,
                    )
                } else if (
                    spec.mode == DesktopNowPlayingLayoutMode.TabletLandscape ||
                    spec.mode == DesktopNowPlayingLayoutMode.Desktop
                ) {
                    FloatingArtworkTogglePill(
                        icon = PhoebeIcon.Queue,
                        label = if (companionRailVisible) "Panel" else "Cinema",
                        active = companionRailVisible,
                        description = if (companionRailVisible) "Hide companion panel" else "Show companion panel",
                        onClick = onToggleCompanionRail,
                    )
                }
                if (showVisualizerFullscreen) {
                    FloatingArtworkTogglePill(
                        icon = PhoebeIcon.Fullscreen,
                        label = "Full Screen",
                        active = false,
                        description = "Open visualizer full screen",
                        onClick = onOpenVisualizerFullscreen,
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingArtworkIconButton(
    icon: PhoebeIcon,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) PhoebeUi.accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.34f)
    val border = if (active) PhoebeUi.accentLight.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .border(BorderStroke(1.dp, border), CircleShape)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
            filled = filled,
        )
    }
}

@Composable
private fun FloatingCastIconButton(
    castState: CastState,
    remotePlaybackTarget: String?,
    onCast: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = castState.isConnected || remotePlaybackTarget != null
    val loading = castState.isBuffering
    val bg = if (active || loading) PhoebeUi.accent.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.34f)
    val border = if (active || loading) PhoebeUi.accentLight.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bg)
            .border(BorderStroke(1.dp, border), CircleShape)
            .phoebeClickable(enabled = !loading, onClick = onCast)
            .semantics {
                contentDescription = when {
                    loading -> "Connecting to Chromecast"
                    active -> "Casting"
                    else -> "Cast"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            PhoebeIconView(
                icon = PhoebeIcon.Cast,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FloatingArtworkTogglePill(
    icon: PhoebeIcon,
    label: String,
    active: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
    val bg = if (active) PhoebeUi.accent.copy(alpha = 0.84f) else Color.Black.copy(alpha = 0.34f)
    val border = if (active) PhoebeUi.accentLight.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.16f)
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, border), shape)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = Color.White,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Full-bleed edge-to-edge cinema artwork stage with smooth bottom melt, optional right-edge
 * feather into companion rails, spring tap-to-fit gallery toggle, horizontal swipe-to-skip,
 * 3D metadata flip on long press, and live MilkDrop/projectM visualizer swap.
 */
@Composable
private fun FullBleedCinemaHeroStage(
    track: Track,
    previousTrack: Track?,
    nextTrack: Track?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    playingQuality: StreamingQuality,
    castState: CastState,
    remotePlaybackTarget: String?,
    canLike: Boolean,
    liked: Boolean,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    showLyricsControl: Boolean,
    lyricsActive: Boolean,
    upNextActive: Boolean,
    artworkAspectFit: Boolean,
    featherRightEdge: Boolean,
    spec: DesktopNowPlayingLayoutSpec,
    onToggleArtworkFit: () -> Unit,
    onToggleLiked: () -> Unit,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    onLyricsClick: () -> Unit,
    onUpNextClick: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onCast: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipQueueBy: (Int) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSongDetail: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAlbum: () -> Unit,
    topOverlayBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val motionEnabled = LocalContinuousMotionEnabled.current
    val canvasColor = PhoebeUi.canvasBackground
    val swipeThresholdPx = with(density) { 64.dp.toPx() }
    val horizontalSettleOffset = remember { Animatable(0f) }
    var horizontalDragOffset by remember { mutableFloatStateOf(0f) }
    var horizontalIsDragging by remember { mutableStateOf(false) }
    var horizontalSettleJob by remember { mutableStateOf<Job?>(null) }
    var flipRotation by remember(track.id) { mutableFloatStateOf(0f) }
    var lastTrackId by remember { mutableStateOf(track.id) }
    var synchronousSwipeOffsetReset by remember { mutableStateOf(false) }

    // Synchronously zero out the swipe offset on the exact composition frame that [track]
    // advances so the newly centered page never renders for 1 frame at the previous settle
    // offset before LaunchedEffect runs.
    if (track.id != lastTrackId) {
        lastTrackId = track.id
        horizontalDragOffset = 0f
        horizontalIsDragging = false
        synchronousSwipeOffsetReset = true
        horizontalSettleJob?.cancel()
    }

    LaunchedEffect(track.id) {
        horizontalSettleOffset.snapTo(0f)
        synchronousSwipeOffsetReset = false
    }

    val readSwipeOffset: () -> Float = remember {
        {
            when {
                synchronousSwipeOffsetReset -> 0f
                horizontalIsDragging -> horizontalDragOffset
                else -> horizontalSettleOffset.value
            }
        }
    }

    val fitProgressState = animateFloatAsState(
        targetValue = if (artworkAspectFit) 1f else 0f,
        animationSpec = if (motionEnabled) {
            spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            tween(0)
        },
        label = "fullbleed-aspect-fit",
    )

    fun settleOrCommit(releaseOffset: Float, pageWidthPx: Float) {
        val safePageWidthPx = pageWidthPx.coerceAtLeast(1f)
        horizontalSettleJob?.cancel()
        horizontalSettleJob = scope.launch {
            horizontalSettleOffset.snapTo(releaseOffset)
            when {
                releaseOffset < -swipeThresholdPx && nextTrack != null -> {
                    horizontalSettleOffset.animateTo(
                        targetValue = -safePageWidthPx,
                        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                    )
                    onSkipQueueBy(1)
                    // Hold the incoming track centered until [track.id] updates; fall back if skipped request is ignored.
                    delay(650L)
                    horizontalSettleOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = Spring.DampingRatioNoBouncy,
                        ),
                    )
                }
                releaseOffset > swipeThresholdPx && previousTrack != null -> {
                    horizontalSettleOffset.animateTo(
                        targetValue = safePageWidthPx,
                        animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
                    )
                    onSkipQueueBy(-1)
                    delay(650L)
                    horizontalSettleOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = Spring.DampingRatioNoBouncy,
                        ),
                    )
                }
                else -> {
                    horizontalSettleOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = Spring.DampingRatioNoBouncy,
                        ),
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val stageWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        var artworkViewportWidthPx by remember { mutableFloatStateOf(0f) }
        val isPortraitMode = spec.mode == DesktopNowPlayingLayoutMode.TabletPortrait
        var deckHeightPx by remember { mutableIntStateOf(0) }
        val measuredDeckHeightDp = with(density) { deckHeightPx.toDp() }
        val deckClearance = if (deckHeightPx > 0) {
            measuredDeckHeightDp + 18.dp
        } else {
            if (isPortraitMode) 372.dp else 348.dp
        }
        val fitTopBase = nowPlayingTopChromeInset() + spec.topBarHeight + 12.dp
        val fitAvailableHeight = (maxHeight - fitTopBase - deckClearance).coerceAtLeast(120.dp)
        val fitAvailableWidth = (maxWidth - spec.stagePaddingHorizontal * 2).coerceAtLeast(120.dp)
        val fitSquareSide = minOf(fitAvailableWidth, fitAvailableHeight)
        val fitSideTarget = ((maxWidth - fitSquareSide) / 2f).coerceAtLeast(spec.stagePaddingHorizontal)
        val fitVerticalSlack = ((fitAvailableHeight - fitSquareSide) / 2f).coerceAtLeast(0.dp)

        val fitDpSpring = if (motionEnabled) {
            spring<Dp>(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            tween(0)
        }
        val artworkAreaBottomPadding by animateDpAsState(
            targetValue = if (artworkAspectFit) deckClearance + fitVerticalSlack else 0.dp,
            animationSpec = fitDpSpring,
            label = "artwork-fit-bottom-pad",
        )
        val artworkAreaTopPadding by animateDpAsState(
            targetValue = if (artworkAspectFit) fitTopBase + fitVerticalSlack else 0.dp,
            animationSpec = fitDpSpring,
            label = "artwork-fit-top-pad",
        )
        val artworkAreaSidePadding by animateDpAsState(
            targetValue = if (artworkAspectFit) fitSideTarget else 0.dp,
            animationSpec = fitDpSpring,
            label = "artwork-fit-side-pad",
        )
        val artworkRadius by animateDpAsState(
            targetValue = if (artworkAspectFit) PhoebeUi.shapes.mediaRadius.coerceAtLeast(12.dp) else 0.dp,
            animationSpec = fitDpSpring,
            label = "artwork-fit-radius",
        )
        val artworkShape = if (artworkRadius > 0.5.dp) RoundedCornerShape(artworkRadius) else RectangleShape
        val backHorizontalPadding = ((maxWidth - spec.controlsMaxWidth) / 2f)
            .coerceAtLeast(spec.stagePaddingHorizontal)
        val backPadding = PaddingValues(
            top = spec.topBarHeight + 14.dp,
            bottom = deckClearance,
            start = backHorizontalPadding,
            end = backHorizontalPadding,
        )

        val swipeModifier = if (!visualizerPreset.isVisualizer) {
            Modifier.pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        horizontalSettleJob?.cancel()
                        horizontalDragOffset = if (synchronousSwipeOffsetReset) 0f else horizontalSettleOffset.value
                        horizontalIsDragging = true
                        scope.launch { horizontalSettleOffset.stop() }
                    },
                    onDragEnd = {
                        val releaseOffset = horizontalDragOffset
                        horizontalIsDragging = false
                        horizontalDragOffset = 0f
                        val effectivePageWidthPx = artworkViewportWidthPx.takeIf { it > 1f } ?: stageWidthPx
                        settleOrCommit(releaseOffset, effectivePageWidthPx)
                    },
                    onDragCancel = {
                        horizontalIsDragging = false
                        horizontalDragOffset = 0f
                        val effectivePageWidthPx = artworkViewportWidthPx.takeIf { it > 1f } ?: stageWidthPx
                        settleOrCommit(0f, effectivePageWidthPx)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        horizontalDragOffset += dragAmount
                    },
                )
            }
        } else {
            Modifier
        }

        // Layer 1: Full-Bleed Edge-to-Edge Artwork (or Live Visualizer)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = artworkAreaTopPadding,
                    bottom = artworkAreaBottomPadding,
                    start = artworkAreaSidePadding,
                    end = artworkAreaSidePadding,
                )
                .onSizeChanged { measured ->
                    val w = measured.width.toFloat()
                    if (w != artworkViewportWidthPx) {
                        artworkViewportWidthPx = w
                    }
                }
                .testTag(DesktopNowPlayingArtworkTag)
                .drawWithContent {
                    drawContent()
                    val fitFade = (1f - fitProgressState.value * 1.4f).coerceIn(0f, 1f)
                    val flipFade = (1f - (flipRotation / 75f)).coerceIn(0f, 1f)
                    val scrimAlpha = fitFade * flipFade
                    if (scrimAlpha > 0.005f && size.height > 0f) {
                        // Top subtle scrim behind floating top bar
                        val topBand = size.height * 0.20f
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Black.copy(alpha = 0.44f * scrimAlpha),
                                    0.55f to Color.Black.copy(alpha = 0.14f * scrimAlpha),
                                    1.00f to Color.Transparent,
                                ),
                                startY = 0f,
                                endY = topBand,
                            ),
                            topLeft = Offset.Zero,
                            size = Size(size.width, topBand),
                        )

                        // Bottom atmospheric melt anchored cleanly to the measured playback deck height
                        val deckTopY = (size.height - deckClearance.toPx()).coerceIn(size.height * 0.25f, size.height * 0.80f)
                        val bottomStart = (deckTopY - 88.dp.toPx()).coerceAtLeast(size.height * 0.22f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.22f to canvasColor.copy(alpha = 0.54f * scrimAlpha),
                                    0.44f to canvasColor.copy(alpha = 0.86f * scrimAlpha),
                                    0.72f to canvasColor.copy(alpha = 0.95f * scrimAlpha),
                                    1.00f to canvasColor.copy(alpha = 0.98f * scrimAlpha),
                                ),
                                startY = bottomStart,
                                endY = size.height,
                            ),
                            topLeft = Offset(0f, bottomStart),
                            size = Size(size.width, size.height - bottomStart),
                        )

                        // Optional right-edge soft feather when companion glass rails sit beside artwork
                        if (featherRightEdge && size.width > 96f) {
                            val featherWidth = (size.width * 0.11f).coerceIn(40f, 96f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        0.65f to canvasColor.copy(alpha = 0.28f * scrimAlpha),
                                        1.00f to canvasColor.copy(alpha = 0.56f * scrimAlpha),
                                    ),
                                    startX = size.width - featherWidth,
                                    endX = size.width,
                                ),
                                topLeft = Offset(size.width - featherWidth, 0f),
                                size = Size(featherWidth, size.height),
                            )
                        }
                    }
                },
        ) {
            if (visualizerPreset.isVisualizer) {
                NowPlayingVisualizerSurface(
                    preset = visualizerPreset,
                    track = track,
                    isPlaying = isPlaying,
                    positionMs = positionMsProvider(),
                    modifier = Modifier.fillMaxSize(),
                    showFullscreenButton = spec.mode == DesktopNowPlayingLayoutMode.TabletPortrait,
                    fullscreenButtonAlpha = 1f,
                    suspendRendering = false,
                )
            } else {
                SwipeableMobileArtwork(
                    track = track,
                    nextTrack = nextTrack,
                    previousTrack = previousTrack,
                    swipeOffsetProvider = readSwipeOffset,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(swipeModifier),
                ) { pageTrack ->
                    FlippableSongArtwork(
                        track = pageTrack,
                        modifier = Modifier.fillMaxSize(),
                        maxDecodeDimension = playerHeroArtworkMaxDecodeDimension(),
                        radius = artworkRadius,
                        shape = artworkShape,
                        elevated = false,
                        forceSquare = false,
                        contentScale = if (artworkAspectFit) ContentScale.Fit else ContentScale.Crop,
                        allowFlip = !artworkAspectFit,
                        backOuterPadding = backPadding,
                        backShape = RoundedCornerShape(16.dp),
                        onFrontClick = onToggleArtworkFit,
                        onFlipRotationChange = { rot ->
                            if (pageTrack.id == track.id) {
                                flipRotation = rot
                            }
                        },
                    )
                }
            }
        }

        // Layer 2: Floating Editorial Playback Deck anchored in the melted lower atmosphere
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { measuredSize ->
                    if (measuredSize.height != deckHeightPx) {
                        deckHeightPx = measuredSize.height
                    }
                }
                .padding(
                    start = spec.stagePaddingHorizontal,
                    end = spec.stagePaddingHorizontal,
                    bottom = spec.stagePaddingBottom,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            FloatingCinemaPlaybackDeck(
                track = track,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                shuffle = shuffle,
                repeat = repeat,
                volume = volume,
                positionMsProvider = positionMsProvider,
                bufferedPositionMsProvider = bufferedPositionMsProvider,
                playingQuality = playingQuality,
                remotePlaybackTarget = remotePlaybackTarget,
                canLike = canLike,
                liked = liked,
                showListenBrainzFeedback = showListenBrainzFeedback,
                listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                equalizerActive = equalizerActive,
                visualizerPreset = visualizerPreset,
                ultimateGuitarTrack = ultimateGuitarTrack,
                showLyricsControl = showLyricsControl,
                lyricsActive = lyricsActive,
                upNextActive = upNextActive,
                spec = spec,
                onToggleLiked = onToggleLiked,
                onListenBrainzFeedback = onListenBrainzFeedback,
                onLyricsClick = onLyricsClick,
                onUpNextClick = onUpNextClick,
                onEqualizer = onEqualizer,
                onUltimateGuitar = onUltimateGuitar,
                onVisualizerPreset = onVisualizerPreset,
                onToggle = onToggle,
                onPrevious = onPrevious,
                onNext = onNext,
                onShuffle = onShuffle,
                onRepeat = onRepeat,
                onVolume = onVolume,
                onSeek = onSeek,
                onOpenSongDetail = onOpenSongDetail,
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                modifier = Modifier.widthIn(max = spec.controlsMaxWidth),
            )
        }

        // Layer 3: Floating Top Chrome over the top edge of the full-bleed artwork
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            topOverlayBar()
        }
    }
}

@Composable
private fun FloatingCinemaPlaybackDeck(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    playingQuality: StreamingQuality,
    remotePlaybackTarget: String?,
    canLike: Boolean,
    liked: Boolean,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    showLyricsControl: Boolean,
    lyricsActive: Boolean,
    upNextActive: Boolean,
    spec: DesktopNowPlayingLayoutSpec,
    onToggleLiked: () -> Unit,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    onLyricsClick: () -> Unit,
    onUpNextClick: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSongDetail: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAlbum: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spec.sectionGap),
    ) {
        // Row 1: Editorial Track Identity left + Like / ListenBrainz / More right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackMetadataBlock(
                track = track,
                remotePlaybackTarget = remotePlaybackTarget,
                titleFontSize = spec.titleFontSize,
                artistFontSize = spec.artistFontSize,
                onOpenSongDetail = onOpenSongDetail,
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                modifier = Modifier.weight(1f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canLike) {
                    CinemaQuickIconButton(
                        icon = PhoebeIcon.Heart,
                        description = if (liked) "Remove from Liked Songs" else "Add to Liked Songs",
                        active = liked,
                        filled = liked,
                        onClick = onToggleLiked,
                    )
                }
                if (showListenBrainzFeedback) {
                    val lbShape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(lbShape)
                            .background(PhoebeUi.subtleFill)
                            .border(BorderStroke(1.dp, PhoebeUi.border), lbShape)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ListenBrainzFeedbackControls(
                            target = listenBrainzFeedbackTarget,
                            onFeedback = onListenBrainzFeedback,
                            horizontalVotes = true,
                            showVoteBorders = false,
                        )
                    }
                }
                CinemaQuickIconButton(
                    icon = PhoebeIcon.More,
                    description = "More options",
                    onClick = onOpenSongDetail,
                )
            }
        }

        // Row 2: Waveform Scrubber
        DesktopNowPlayingTimeline(
            track = track,
            positionMsProvider = positionMsProvider,
            bufferedPositionMsProvider = bufferedPositionMsProvider,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            barHeight = spec.waveformHeight,
            maxBarSlots = spec.maxWaveformBarSlots,
            onSeek = onSeek,
            modifier = Modifier.fillMaxWidth(),
        )

        // Row 3: Generous Floating Transport Controls
        NowPlayingTransportRow(
            hasTrack = true,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            shuffle = shuffle,
            repeat = repeat,
            playButtonSize = spec.playButtonSize,
            controlButtonSize = spec.controlButtonSize,
            onShuffle = onShuffle,
            onPrevious = onPrevious,
            onToggle = onToggle,
            onNext = onNext,
            onRepeat = onRepeat,
            modifier = Modifier.fillMaxWidth(),
        )

        // Row 4: Quiet Floating Bottom Utility Dock (Lyrics, EQ, Tabs, Visualizer, Up Next, Volume)
        FloatingUtilityDock(
            showLyricsControl = showLyricsControl,
            lyricsActive = lyricsActive,
            upNextActive = upNextActive,
            equalizerActive = equalizerActive,
            visualizerPreset = visualizerPreset,
            ultimateGuitarTrack = ultimateGuitarTrack,
            volume = volume,
            onLyrics = onLyricsClick,
            onEqualizer = onEqualizer,
            onUltimateGuitar = onUltimateGuitar,
            onVisualizerPreset = onVisualizerPreset,
            onUpNext = onUpNextClick,
            onVolume = onVolume,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CinemaQuickIconButton(
    icon: PhoebeIcon,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    val bg = if (active) PhoebeUi.accent.copy(alpha = 0.20f) else PhoebeUi.subtleFill
    val border = if (active) PhoebeUi.accent.copy(alpha = 0.45f) else PhoebeUi.border
    val tint = if (active) PhoebeUi.accentLight else PhoebeUi.primaryText
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, border), shape)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = tint,
            modifier = Modifier.size(18.dp),
            filled = filled,
        )
    }
}

@Composable
private fun FloatingUtilityDock(
    showLyricsControl: Boolean,
    lyricsActive: Boolean,
    upNextActive: Boolean,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    volume: Float,
    onLyrics: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onUpNext: () -> Unit,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalContinuousMotionEnabled.current
    var volumeSliderOpen by remember { mutableStateOf(false) }
    val pillShape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = volumeSliderOpen,
            enter = if (motionEnabled) {
                fadeIn(tween(140)) + expandVertically(tween(200, easing = FastOutSlowInEasing))
            } else {
                fadeIn(tween(0))
            },
            exit = if (motionEnabled) {
                fadeOut(tween(100)) + shrinkVertically(tween(160, easing = FastOutSlowInEasing))
            } else {
                fadeOut(tween(0))
            },
        ) {
            NowPlayingVolumePanel(
                volume = volume,
                onVolume = onVolume,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showLyricsControl) {
                NowPlayingDockPill(
                    icon = PhoebeIcon.Lyrics,
                    label = "Lyrics",
                    description = "Lyrics",
                    active = lyricsActive,
                    onClick = onLyrics,
                )
            }
            NowPlayingDockPill(
                icon = PhoebeIcon.Equalizer,
                label = "EQ",
                description = "Equalizer",
                active = equalizerActive,
                onClick = onEqualizer,
            )
            if (ultimateGuitarTrack != null) {
                NowPlayingDockPill(
                    icon = PhoebeIcon.Guitar,
                    label = "Tabs",
                    description = "Open Ultimate Guitar",
                    onClick = { onUltimateGuitar(ultimateGuitarTrack) },
                )
            }
            val visualizerActive = visualizerPreset.isVisualizer
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(pillShape)
                    .background(
                        if (visualizerActive) PhoebeUi.accent.copy(alpha = 0.20f) else PhoebeUi.subtleFill,
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (visualizerActive) PhoebeUi.accent.copy(alpha = 0.45f) else PhoebeUi.border,
                        ),
                        pillShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                VisualizerPresetButton(
                    selected = visualizerPreset,
                    onSelected = onVisualizerPreset,
                    label = "Visualizer",
                )
            }
            NowPlayingDockPill(
                icon = PhoebeIcon.Queue,
                label = "Up Next",
                description = if (upNextActive) "Hide Up Next" else "Show Up Next",
                active = upNextActive,
                onClick = onUpNext,
            )
            NowPlayingDockPill(
                icon = PhoebeIcon.Volume,
                label = "Volume",
                description = if (volumeSliderOpen) "Hide volume slider" else "Show volume slider",
                active = volumeSliderOpen,
                onClick = { volumeSliderOpen = !volumeSliderOpen },
            )
        }
    }
}

@Composable
private fun NowPlayingDockPill(
    icon: PhoebeIcon,
    label: String,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
    val bg = if (active) PhoebeUi.accent.copy(alpha = 0.20f) else PhoebeUi.subtleFill
    val border = if (active) PhoebeUi.accent.copy(alpha = 0.45f) else PhoebeUi.border
    val tint = if (active) PhoebeUi.accentLight else PhoebeUi.primaryText

    Row(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, border), shape)
            .phoebeClickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = tint,
            modifier = Modifier.size(15.dp),
            filled = filled,
        )
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun LandscapeCinemaExperience(
    track: Track,
    previousTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker?,
    keepPlayingEnabled: Boolean,
    currentIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    playingQuality: StreamingQuality,
    castState: CastState,
    remotePlaybackTarget: String?,
    canLike: Boolean,
    liked: Boolean,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    hasEmbeddedLyrics: Boolean,
    lyricsActive: Boolean,
    upNextActive: Boolean,
    widescreenLyricsVisible: Boolean,
    widescreenQueueVisible: Boolean,
    companionRailVisible: Boolean,
    artworkAspectFit: Boolean,
    companionTab: DesktopNowPlayingCompanionTab,
    spec: DesktopNowPlayingLayoutSpec,
    queueListState: LazyListState,
    showVisualizerFullscreen: Boolean,
    onOpenVisualizerFullscreen: () -> Unit,
    onCollapse: () -> Unit,
    onToggleArtworkFit: () -> Unit,
    onToggleLiked: () -> Unit,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    onLyricsClick: () -> Unit,
    onUpNextClick: () -> Unit,
    onToggleWidescreenLyrics: () -> Unit,
    onToggleWidescreenQueue: () -> Unit,
    onToggleCompanionRail: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onCast: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipQueueBy: (Int) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSongDetail: (Track) -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAlbum: () -> Unit,
    onCompanionTabChange: (DesktopNowPlayingCompanionTab) -> Unit,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit,
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    lyricsContent: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalContinuousMotionEnabled.current
    val anyRailOpen = if (spec.dualCompanionRails) {
        (spec.showLyricsRail && lyricsContent != null) || spec.showQueueRail
    } else {
        spec.showQueueRail
    }
    val railSpring = spring<androidx.compose.ui.unit.IntSize>(
        stiffness = Spring.StiffnessMediumLow,
        dampingRatio = Spring.DampingRatioNoBouncy,
    )

    Row(modifier = modifier) {
        // Left / Fullscreen Full-Bleed Cinema Hero Artwork Stage
        FullBleedCinemaHeroStage(
            track = track,
            previousTrack = previousTrack,
            nextTrack = upNext.firstOrNull(),
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            shuffle = shuffle,
            repeat = repeat,
            volume = volume,
            positionMsProvider = positionMsProvider,
            bufferedPositionMsProvider = bufferedPositionMsProvider,
            playingQuality = playingQuality,
            castState = castState,
            remotePlaybackTarget = remotePlaybackTarget,
            canLike = canLike,
            liked = liked,
            showListenBrainzFeedback = showListenBrainzFeedback,
            listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
            equalizerActive = equalizerActive,
            visualizerPreset = visualizerPreset,
            ultimateGuitarTrack = ultimateGuitarTrack,
            showLyricsControl = !track.id.startsWith("radio:"),
            lyricsActive = lyricsActive,
            upNextActive = upNextActive,
            artworkAspectFit = artworkAspectFit,
            featherRightEdge = anyRailOpen,
            spec = spec,
            onToggleArtworkFit = onToggleArtworkFit,
            onToggleLiked = onToggleLiked,
            onListenBrainzFeedback = onListenBrainzFeedback,
            onLyricsClick = onLyricsClick,
            onUpNextClick = onUpNextClick,
            onEqualizer = onEqualizer,
            onUltimateGuitar = onUltimateGuitar,
            onVisualizerPreset = onVisualizerPreset,
            onCast = onCast,
            onToggle = onToggle,
            onPrevious = onPrevious,
            onNext = onNext,
            onSkipQueueBy = onSkipQueueBy,
            onShuffle = onShuffle,
            onRepeat = onRepeat,
            onVolume = onVolume,
            onSeek = onSeek,
            onOpenSongDetail = { onOpenSongDetail(track) },
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            topOverlayBar = {
                FloatingTopChromeBar(
                    track = track,
                    playingQuality = playingQuality,
                    spec = spec,
                    castState = castState,
                    remotePlaybackTarget = remotePlaybackTarget,
                    hasEmbeddedLyrics = hasEmbeddedLyrics,
                    widescreenLyricsVisible = widescreenLyricsVisible,
                    widescreenQueueVisible = widescreenQueueVisible,
                    companionRailVisible = companionRailVisible,
                    onCollapse = onCollapse,
                    onCast = onCast,
                    onToggleWidescreenLyrics = onToggleWidescreenLyrics,
                    onToggleWidescreenQueue = onToggleWidescreenQueue,
                    onToggleCompanionRail = onToggleCompanionRail,
                    showVisualizerFullscreen = showVisualizerFullscreen,
                    onOpenVisualizerFullscreen = onOpenVisualizerFullscreen,
                )
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )

        // Widescreen Dual Glass Rails: Simultaneous Lyrics + Up Next side-by-side
        if (spec.dualCompanionRails) {
            AnimatedVisibility(
                visible = spec.showLyricsRail && lyricsContent != null,
                enter = if (motionEnabled) fadeIn(tween(240)) + expandHorizontally(railSpring) else fadeIn(tween(0)),
                exit = if (motionEnabled) fadeOut(tween(180)) + shrinkHorizontally(railSpring) else fadeOut(tween(0)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(PhoebeUi.canvasBackground.copy(alpha = 0.50f)),
                ) {
                    RailHairlineDivider()
                    WidescreenLyricsRail(
                        lyricsContent = lyricsContent,
                        modifier = Modifier
                            .testTag(DesktopNowPlayingLyricsPanelTag)
                            .width(spec.lyricsRailWidth)
                            .fillMaxHeight()
                            .padding(top = 20.dp, bottom = 20.dp, start = 18.dp, end = 18.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = spec.showQueueRail,
                enter = if (motionEnabled) fadeIn(tween(240)) + expandHorizontally(railSpring) else fadeIn(tween(0)),
                exit = if (motionEnabled) fadeOut(tween(180)) + shrinkHorizontally(railSpring) else fadeOut(tween(0)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(PhoebeUi.canvasBackground.copy(alpha = 0.58f)),
                ) {
                    RailHairlineDivider()
                    UpNextCompanionPane(
                        currentTrack = track,
                        upNext = upNext,
                        upNextDivider = upNextDivider,
                        keepPlayingEnabled = keepPlayingEnabled,
                        currentIndex = currentIndex,
                        repeat = repeat,
                        listState = queueListState,
                        showHeading = true,
                        onPlayQueue = onPlayQueue,
                        onClearQueue = onClearQueue,
                        onKeepPlayingEnabled = onKeepPlayingEnabled,
                        onMoveUpNext = onMoveUpNext,
                        onRemoveUpNext = onRemoveUpNext,
                        onOpenTrackDetail = onOpenSongDetail,
                        modifier = Modifier
                            .testTag(DesktopNowPlayingQueuePanelTag)
                            .width(spec.queueRailWidth)
                            .fillMaxHeight()
                            .padding(top = 20.dp, bottom = 20.dp, start = 18.dp, end = 22.dp),
                    )
                }
            }
        } else {
            // Tablet Landscape / Desktop Single Translucent Companion Rail (Up Next | Lyrics)
            AnimatedVisibility(
                visible = spec.showQueueRail,
                enter = if (motionEnabled) fadeIn(tween(240)) + expandHorizontally(railSpring) else fadeIn(tween(0)),
                exit = if (motionEnabled) fadeOut(tween(180)) + shrinkHorizontally(railSpring) else fadeOut(tween(0)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(PhoebeUi.canvasBackground.copy(alpha = 0.56f)),
                ) {
                    RailHairlineDivider()
                    TabbedCompanionRail(
                        activeTab = companionTab,
                        hasEmbeddedLyrics = hasEmbeddedLyrics,
                        currentTrack = track,
                        upNext = upNext,
                        upNextDivider = upNextDivider,
                        keepPlayingEnabled = keepPlayingEnabled,
                        currentIndex = currentIndex,
                        repeat = repeat,
                        listState = queueListState,
                        onTabSelected = onCompanionTabChange,
                        onPlayQueue = onPlayQueue,
                        onClearQueue = onClearQueue,
                        onKeepPlayingEnabled = onKeepPlayingEnabled,
                        onMoveUpNext = onMoveUpNext,
                        onRemoveUpNext = onRemoveUpNext,
                        onOpenTrackDetail = onOpenSongDetail,
                        lyricsContent = lyricsContent,
                        modifier = Modifier
                            .width(spec.queueRailWidth)
                            .fillMaxHeight()
                            .padding(top = 20.dp, bottom = 20.dp, start = 18.dp, end = 22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabletPortraitCinemaExperience(
    track: Track,
    previousTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker?,
    keepPlayingEnabled: Boolean,
    currentIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    volume: Float,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    playingQuality: StreamingQuality,
    castState: CastState,
    remotePlaybackTarget: String?,
    canLike: Boolean,
    liked: Boolean,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    hasEmbeddedLyrics: Boolean,
    lyricsActive: Boolean,
    upNextActive: Boolean,
    artworkAspectFit: Boolean,
    companionExpanded: Boolean,
    companionTab: DesktopNowPlayingCompanionTab,
    spec: DesktopNowPlayingLayoutSpec,
    queueListState: LazyListState,
    onCollapse: () -> Unit,
    onToggleArtworkFit: () -> Unit,
    onToggleLiked: () -> Unit,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    onLyricsClick: () -> Unit,
    onUpNextClick: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    onCast: () -> Unit,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipQueueBy: (Int) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onVolume: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onOpenSongDetail: (Track) -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAlbum: () -> Unit,
    onCompanionExpandedChange: (Boolean) -> Unit,
    onCompanionTabChange: (DesktopNowPlayingCompanionTab) -> Unit,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit,
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    lyricsContent: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val motionEnabled = LocalContinuousMotionEnabled.current

    AnimatedContent(
        targetState = companionExpanded,
        transitionSpec = {
            if (motionEnabled) {
                (fadeIn(tween(240)) + slideInVertically(
                    spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
                ) { if (targetState) it / 8 else -it / 10 }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(200)) { if (targetState) -it / 12 else it / 10 })
            } else {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            }
        },
        label = "portrait-cinema-morph",
        modifier = modifier,
    ) { expanded ->
        if (!expanded) {
            // Default Tablet Portrait: 100% Full-Screen Edge-to-Edge Artwork + Floating Lower Deck
            FullBleedCinemaHeroStage(
                track = track,
                previousTrack = previousTrack,
                nextTrack = upNext.firstOrNull(),
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                shuffle = shuffle,
                repeat = repeat,
                volume = volume,
                positionMsProvider = positionMsProvider,
                bufferedPositionMsProvider = bufferedPositionMsProvider,
                playingQuality = playingQuality,
                castState = castState,
                remotePlaybackTarget = remotePlaybackTarget,
                canLike = canLike,
                liked = liked,
                showListenBrainzFeedback = showListenBrainzFeedback,
                listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                equalizerActive = equalizerActive,
                visualizerPreset = visualizerPreset,
                ultimateGuitarTrack = ultimateGuitarTrack,
                showLyricsControl = !track.id.startsWith("radio:"),
                lyricsActive = lyricsActive,
                upNextActive = upNextActive,
                artworkAspectFit = artworkAspectFit,
                featherRightEdge = false,
                spec = spec,
                onToggleArtworkFit = onToggleArtworkFit,
                onToggleLiked = onToggleLiked,
                onListenBrainzFeedback = onListenBrainzFeedback,
                onLyricsClick = onLyricsClick,
                onUpNextClick = onUpNextClick,
                onEqualizer = onEqualizer,
                onUltimateGuitar = onUltimateGuitar,
                onVisualizerPreset = onVisualizerPreset,
                onCast = onCast,
                onToggle = onToggle,
                onPrevious = onPrevious,
                onNext = onNext,
                onSkipQueueBy = onSkipQueueBy,
                onShuffle = onShuffle,
                onRepeat = onRepeat,
                onVolume = onVolume,
                onSeek = onSeek,
                onOpenSongDetail = { onOpenSongDetail(track) },
                onOpenArtist = onOpenArtist,
                onOpenAlbum = onOpenAlbum,
                topOverlayBar = {
                    FloatingTopChromeBar(
                        track = track,
                        playingQuality = playingQuality,
                        spec = spec,
                        castState = castState,
                        remotePlaybackTarget = remotePlaybackTarget,
                        hasEmbeddedLyrics = hasEmbeddedLyrics,
                        widescreenLyricsVisible = false,
                        widescreenQueueVisible = false,
                        companionRailVisible = false,
                        onCollapse = onCollapse,
                        onCast = onCast,
                        onToggleWidescreenLyrics = {},
                        onToggleWidescreenQueue = {},
                        onToggleCompanionRail = {},
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Split Portrait Companion Mode: Compact hero header above translucent Up Next / Lyrics sheet
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FloatingTopChromeBar(
                    track = track,
                    playingQuality = playingQuality,
                    spec = spec,
                    castState = castState,
                    remotePlaybackTarget = remotePlaybackTarget,
                    hasEmbeddedLyrics = hasEmbeddedLyrics,
                    widescreenLyricsVisible = false,
                    widescreenQueueVisible = false,
                    companionRailVisible = false,
                    onCollapse = onCollapse,
                    onCast = onCast,
                    onToggleWidescreenLyrics = {},
                    onToggleWidescreenQueue = {},
                    onToggleCompanionRail = {},
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = spec.controlsMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spec.stagePaddingHorizontal, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val artShape = RoundedCornerShape(PhoebeUi.shapes.mediaRadius)
                        Box(
                            modifier = Modifier
                                .testTag(DesktopNowPlayingArtworkTag)
                                .size(spec.portraitCompactArtworkSize)
                                .clip(artShape)
                                .border(BorderStroke(1.dp, PhoebeUi.border), artShape)
                                .phoebeClickable(onClick = { onCompanionExpandedChange(false) }),
                        ) {
                            TrackArtworkImage(
                                track = track,
                                modifier = Modifier.fillMaxSize(),
                                radius = PhoebeUi.shapes.mediaRadius,
                                elevated = false,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TrackMetadataBlock(
                                track = track,
                                remotePlaybackTarget = remotePlaybackTarget,
                                titleFontSize = 22.sp,
                                artistFontSize = 14.sp,
                                onOpenSongDetail = { onOpenSongDetail(track) },
                                onOpenArtist = onOpenArtist,
                                onOpenAlbum = onOpenAlbum,
                            )
                            NowPlayingTransportRow(
                                hasTrack = true,
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                shuffle = shuffle,
                                repeat = repeat,
                                playButtonSize = 48.dp,
                                controlButtonSize = 40.dp,
                                onShuffle = onShuffle,
                                onPrevious = onPrevious,
                                onToggle = onToggle,
                                onNext = onNext,
                                onRepeat = onRepeat,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    DesktopNowPlayingTimeline(
                        track = track,
                        positionMsProvider = positionMsProvider,
                        bufferedPositionMsProvider = bufferedPositionMsProvider,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        barHeight = 20.dp,
                        maxBarSlots = spec.maxWaveformBarSlots,
                        onSeek = onSeek,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Translucent rising companion sheet for Up Next & Lyrics
                val sheetShape = RoundedCornerShape(
                    topStart = PhoebeUi.shapes.sheetTopRadius,
                    topEnd = PhoebeUi.shapes.sheetTopRadius,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(sheetShape)
                        .background(PhoebeUi.canvasBackground.copy(alpha = 0.68f))
                        .border(BorderStroke(1.dp, PhoebeUi.border), sheetShape),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    TabbedCompanionRail(
                        activeTab = companionTab,
                        hasEmbeddedLyrics = hasEmbeddedLyrics,
                        currentTrack = track,
                        upNext = upNext,
                        upNextDivider = upNextDivider,
                        keepPlayingEnabled = keepPlayingEnabled,
                        currentIndex = currentIndex,
                        repeat = repeat,
                        listState = queueListState,
                        onTabSelected = onCompanionTabChange,
                        onPlayQueue = onPlayQueue,
                        onClearQueue = onClearQueue,
                        onKeepPlayingEnabled = onKeepPlayingEnabled,
                        onMoveUpNext = onMoveUpNext,
                        onRemoveUpNext = onRemoveUpNext,
                        onOpenTrackDetail = onOpenSongDetail,
                        lyricsContent = lyricsContent,
                        onCollapseCompanion = { onCompanionExpandedChange(false) },
                        modifier = Modifier
                            .widthIn(max = spec.controlsMaxWidth)
                            .fillMaxSize()
                            .padding(
                                horizontal = spec.stagePaddingHorizontal,
                                vertical = 18.dp,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackMetadataBlock(
    track: Track,
    remotePlaybackTarget: String?,
    titleFontSize: TextUnit,
    artistFontSize: TextUnit,
    onOpenSongDetail: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenAlbum: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayFamily = if (PhoebeUi.design == PhoebeDesignSystem.Default) {
        null
    } else {
        MaterialTheme.typography.headlineLarge.fontFamily
    }
    val titleWeight = when (PhoebeUi.design) {
        PhoebeDesignSystem.Default -> FontWeight.Black
        PhoebeDesignSystem.Brutalist -> FontWeight.ExtraBold
        else -> FontWeight.Normal
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AutoScrollingText(
            text = track.title,
            color = PhoebeUi.primaryText,
            fontSize = titleFontSize,
            fontWeight = titleWeight,
            lineHeight = titleFontSize * 1.15f,
            fontFamily = displayFamily,
            modifier = Modifier
                .fillMaxWidth()
                .phoebeClickable(onClick = onOpenSongDetail),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (track.artist.isNotBlank()) {
                Text(
                    text = track.artist,
                    color = PhoebeUi.secondaryText,
                    fontSize = artistFontSize,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .phoebeClickable(onClick = onOpenArtist),
                )
            }
            if (track.artist.isNotBlank() && track.album.isNotBlank()) {
                Text(
                    text = "·",
                    color = PhoebeUi.mutedText,
                    fontSize = artistFontSize,
                )
            }
            if (track.album.isNotBlank()) {
                Text(
                    text = track.album,
                    color = PhoebeUi.mutedText,
                    fontSize = (artistFontSize.value - 1f).coerceAtLeast(12f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .phoebeClickable(onClick = onOpenAlbum),
                )
            }
        }
        if (remotePlaybackTarget != null) {
            val label = if (
                remotePlaybackTarget.startsWith("Music Assistant:") ||
                remotePlaybackTarget.startsWith("Controlling ")
            ) {
                remotePlaybackTarget
            } else {
                "Controlling $remotePlaybackTarget"
            }
            Text(
                text = label,
                color = PhoebeUi.accentLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * Isolates playback-tick recompositions to the waveform bar so artwork, ambient backdrop,
 * metadata, and queue rows stay idle while the playhead advances.
 */
@Composable
private fun DesktopNowPlayingTimeline(
    track: Track,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    barHeight: Dp,
    maxBarSlots: Int,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs = positionMsProvider()
    val bufferedPositionMs = bufferedPositionMsProvider()
    val timelineBufferedPositionMs = rememberTimelineBufferedPositionMs(
        track = track,
        positionMs = positionMs,
        bufferedPositionMs = bufferedPositionMs,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
    )
    ProgressLine(
        positionMs = positionMs,
        bufferedPositionMs = timelineBufferedPositionMs,
        durationMs = track.durationMs,
        waveformSeed = trackWaveformSeed(track),
        modifier = modifier,
        onSeek = onSeek,
        barHeight = barHeight,
        labelFontSize = 12.sp,
        labelSpacing = 6.dp,
        maxBarSlots = maxBarSlots,
    )
}

@Composable
private fun NowPlayingTransportRow(
    hasTrack: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    shuffle: Boolean,
    repeat: RepeatMode,
    playButtonSize: Dp,
    controlButtonSize: Dp,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.height(playButtonSize),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShuffleIcon(active = shuffle, onClick = onShuffle, buttonSize = controlButtonSize)
        TransportIcon(
            icon = PhoebeIcon.Previous,
            description = "Previous Track",
            onClick = onPrevious,
            iconSize = 20.dp,
            buttonSize = controlButtonSize,
        )
        PlayButton(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            size = playButtonSize,
            onClick = onToggle,
            enabled = hasTrack,
        )
        TransportIcon(
            icon = PhoebeIcon.Next,
            description = "Next Track",
            onClick = onNext,
            iconSize = 20.dp,
            buttonSize = controlButtonSize,
        )
        RepeatIcon(mode = repeat, onClick = onRepeat, buttonSize = controlButtonSize)
    }
}

@Composable
private fun NowPlayingVolumePanel(
    volume: Float,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
    Row(
        modifier = modifier
            .widthIn(max = 300.dp)
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .background(PhoebeUi.subtleFill)
            .border(BorderStroke(1.dp, PhoebeUi.border), shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VolumeSlider(
            volume = volume,
            onVolume = onVolume,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RailHairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(PhoebeUi.border),
    )
}

@Composable
private fun WidescreenLyricsRail(
    lyricsContent: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel("Lyrics", PhoebeUi.primaryText)
        }
        if (lyricsContent != null) {
            lyricsContent(
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TabbedCompanionRail(
    activeTab: DesktopNowPlayingCompanionTab,
    hasEmbeddedLyrics: Boolean,
    currentTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker?,
    keepPlayingEnabled: Boolean,
    currentIndex: Int,
    repeat: RepeatMode,
    listState: LazyListState,
    onTabSelected: (DesktopNowPlayingCompanionTab) -> Unit,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit,
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    onOpenTrackDetail: (Track) -> Unit,
    lyricsContent: (@Composable (Modifier) -> Unit)?,
    onCollapseCompanion: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val effectiveTab = if (hasEmbeddedLyrics) activeTab else DesktopNowPlayingCompanionTab.UpNext
    val motionEnabled = LocalContinuousMotionEnabled.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasEmbeddedLyrics) {
                CompanionTabSwitcher(
                    activeTab = effectiveTab,
                    onTabSelected = onTabSelected,
                    modifier = Modifier.weight(1f),
                )
            } else {
                SectionLabel("Up Next", PhoebeUi.primaryText)
                Spacer(Modifier.weight(1f))
            }
            if (onCollapseCompanion != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(PhoebeUi.subtleFill)
                        .phoebeClickable(onClick = onCollapseCompanion)
                        .semantics { contentDescription = "Collapse companion panel" },
                    contentAlignment = Alignment.Center,
                ) {
                    PhoebeIconView(
                        icon = PhoebeIcon.ChevronDown,
                        tint = PhoebeUi.secondaryText,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        if (motionEnabled) {
            AnimatedContent(
                targetState = effectiveTab,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "now-playing-companion-tab",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { tab ->
                CompanionTabBody(
                    tab = tab,
                    currentTrack = currentTrack,
                    upNext = upNext,
                    upNextDivider = upNextDivider,
                    keepPlayingEnabled = keepPlayingEnabled,
                    currentIndex = currentIndex,
                    repeat = repeat,
                    listState = listState,
                    onPlayQueue = onPlayQueue,
                    onClearQueue = onClearQueue,
                    onKeepPlayingEnabled = onKeepPlayingEnabled,
                    onMoveUpNext = onMoveUpNext,
                    onRemoveUpNext = onRemoveUpNext,
                    onOpenTrackDetail = onOpenTrackDetail,
                    lyricsContent = lyricsContent,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            CompanionTabBody(
                tab = effectiveTab,
                currentTrack = currentTrack,
                upNext = upNext,
                upNextDivider = upNextDivider,
                keepPlayingEnabled = keepPlayingEnabled,
                currentIndex = currentIndex,
                repeat = repeat,
                listState = listState,
                onPlayQueue = onPlayQueue,
                onClearQueue = onClearQueue,
                onKeepPlayingEnabled = onKeepPlayingEnabled,
                onMoveUpNext = onMoveUpNext,
                onRemoveUpNext = onRemoveUpNext,
                onOpenTrackDetail = onOpenTrackDetail,
                lyricsContent = lyricsContent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CompanionTabBody(
    tab: DesktopNowPlayingCompanionTab,
    currentTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker?,
    keepPlayingEnabled: Boolean,
    currentIndex: Int,
    repeat: RepeatMode,
    listState: LazyListState,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit,
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    onOpenTrackDetail: (Track) -> Unit,
    lyricsContent: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        DesktopNowPlayingCompanionTab.UpNext -> UpNextCompanionPane(
            currentTrack = currentTrack,
            upNext = upNext,
            upNextDivider = upNextDivider,
            keepPlayingEnabled = keepPlayingEnabled,
            currentIndex = currentIndex,
            repeat = repeat,
            listState = listState,
            showHeading = false,
            onPlayQueue = onPlayQueue,
            onClearQueue = onClearQueue,
            onKeepPlayingEnabled = onKeepPlayingEnabled,
            onMoveUpNext = onMoveUpNext,
            onRemoveUpNext = onRemoveUpNext,
            onOpenTrackDetail = onOpenTrackDetail,
            modifier = modifier.testTag(DesktopNowPlayingQueuePanelTag),
        )
        DesktopNowPlayingCompanionTab.Lyrics -> {
            if (lyricsContent != null) {
                lyricsContent(modifier.testTag(DesktopNowPlayingLyricsPanelTag))
            }
        }
    }
}

@Composable
private fun CompanionTabSwitcher(
    activeTab: DesktopNowPlayingCompanionTab,
    onTabSelected: (DesktopNowPlayingCompanionTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerShape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    val itemShape = RoundedCornerShape((PhoebeUi.shapes.controlRadius - 2.dp).coerceAtLeast(0.dp))
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(containerShape)
            .background(PhoebeUi.subtleFill)
            .border(BorderStroke(1.dp, PhoebeUi.border), containerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CompanionTabButton(
            label = "Up Next",
            selected = activeTab == DesktopNowPlayingCompanionTab.UpNext,
            shape = itemShape,
            onClick = { onTabSelected(DesktopNowPlayingCompanionTab.UpNext) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        CompanionTabButton(
            label = "Lyrics",
            selected = activeTab == DesktopNowPlayingCompanionTab.Lyrics,
            shape = itemShape,
            onClick = { onTabSelected(DesktopNowPlayingCompanionTab.Lyrics) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun CompanionTabButton(
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) PhoebeUi.accent.copy(alpha = 0.20f) else Color.Transparent)
            .phoebeClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) PhoebeUi.accentLight else PhoebeUi.secondaryText,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun UpNextCompanionPane(
    currentTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker?,
    keepPlayingEnabled: Boolean,
    currentIndex: Int,
    repeat: RepeatMode,
    listState: LazyListState,
    showHeading: Boolean,
    onPlayQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit,
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    onOpenTrackDetail: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showHeading) {
                SectionLabel("Up Next", PhoebeUi.primaryText)
                Spacer(Modifier.width(8.dp))
            }
            if (repeat != RepeatMode.Off) {
                RepeatBadge(mode = repeat)
                Spacer(Modifier.width(8.dp))
            }
            KeepPlayingQueueToggle(
                enabled = keepPlayingEnabled,
                onEnabledChange = onKeepPlayingEnabled,
            )
            Spacer(Modifier.weight(1f))
            if (upNext.isNotEmpty()) {
                Text(
                    text = "Clear",
                    color = PhoebeUi.mutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(PhoebeUi.shapes.controlRadius))
                        .clickable(onClick = onClearQueue)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }
        if (currentTrack == null && upNext.isEmpty()) {
            Text(
                text = "Pick a song to start a queue.",
                color = PhoebeUi.mutedText,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        } else {
            UpNextList(
                currentTrack = currentTrack,
                upNext = upNext,
                upNextDivider = upNextDivider,
                currentIndex = currentIndex,
                repeat = repeat,
                onPlayQueue = onPlayQueue,
                onMoveUpNext = onMoveUpNext,
                onRemoveUpNext = onRemoveUpNext,
                onOpenTrackDetail = onOpenTrackDetail,
                currentTrackClickOpensDetail = true,
                listState = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DesktopNowPlayingEmptyStage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val buttonShape = RoundedCornerShape(PhoebeUi.shapes.buttonRadius)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        EmptyNowPlayingArtworkSlot(
            modifier = Modifier.size(280.dp),
            glyphSp = 64.sp,
        )
        Text(
            text = "Nothing playing",
            color = PhoebeUi.primaryText,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = "Choose a song from your library or search.",
            color = PhoebeUi.secondaryText,
            fontSize = 15.sp,
            lineHeight = 21.sp,
        )
        Box(
            modifier = Modifier
                .clip(buttonShape)
                .background(PhoebeUi.accent.copy(alpha = 0.16f))
                .border(BorderStroke(1.dp, PhoebeUi.accent.copy(alpha = 0.36f)), buttonShape)
                .phoebeClickable(onClick = onBack)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Browse Library",
                color = PhoebeUi.accentLight,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
