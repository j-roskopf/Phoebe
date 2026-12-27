package com.phoebe.app.feature.playback

import com.phoebe.app.ui.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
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
import com.phoebe.app.player.CastState
import com.phoebe.app.player.StreamingPlaybackPolicyHolder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val MobilePlayerContinuousMotionDelayMs = 240L

private enum class VerticalDragRoute {
    Undecided,
    PlayerExpansion,
    QueueSheet,
}

@Composable
fun MobilePlayer(
    track: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker? = null,
    keepPlayingEnabled: Boolean = false,
    previousTrack: Track? = null,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    shuffle: Boolean,
    repeat: RepeatMode,
    positionMs: Long,
    bufferedPositionMs: Long,
    positionMsProvider: (() -> Long)? = null,
    bufferedPositionMsProvider: (() -> Long)? = null,
    currentIndex: Int,
    castState: CastState = CastState(),
    remotePlaybackTarget: String? = null,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget = ListenBrainzFeedbackTarget(),
    equalizerProfile: EqualizerProfile = EqualizerProfile.Default,
    persistEqualizerSettings: Boolean = false,
    equalizerRemoteUnavailable: Boolean = false,
    visualizerPreset: NowPlayingVisualizerPreset = NowPlayingVisualizerPreset.Default,
    showUltimateGuitarButton: Boolean = true,
    blurredArtworkAppearance: Boolean = true,
    tintedBackgroundGradient: Boolean = false,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSkipQueueBy: (Int) -> Unit = {},
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit = {},
    onSeek: (Long) -> Unit,
    onPlayQueue: (Int) -> Unit,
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
    onSwipeDismiss: () -> Unit,
    onClick: () -> Unit = {},
    handleSystemBack: Boolean = true,
    initialUpNextExpanded: Boolean = false,
    initialQueueStage: MobilePlayerQueueStage? = null,
    expansionFraction: Float = 0f,
    expansionFractionProvider: (() -> Float)? = null,
    onDragStart: () -> Unit = {},
    onDrag: (Float) -> Unit = {},
    onDragEnd: (Float) -> Unit = {},
    effectiveStreamingQuality: StreamingQuality = StreamingQuality.Original,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val resolvedExpansionProvider = rememberUpdatedState(
        expansionFractionProvider ?: { expansionFraction },
    )
    val readExpansion: () -> Float = remember {
        { resolvedExpansionProvider.value().coerceIn(0f, 1f) }
    }
    val resolvedPositionProvider = rememberUpdatedState(
        positionMsProvider ?: { positionMs },
    )
    val resolvedBufferedPositionProvider = rememberUpdatedState(
        bufferedPositionMsProvider ?: { bufferedPositionMs },
    )
    val readPositionMs: () -> Long = remember { { resolvedPositionProvider.value() } }
    val readBufferedPositionMs: () -> Long = remember { { resolvedBufferedPositionProvider.value() } }
    val resolvedInitialStage = initialQueueStage ?: if (initialUpNextExpanded) {
        MobilePlayerQueueStage.Expanded
    } else {
        MobilePlayerQueueStage.Collapsed
    }

    val upNextListState = RetainedLazyListStates.remember("mobile-player-up-next-list")

    // Horizontal track-skip swipe state (active in State 1, State 2, and State 3)
    val horizontalSettleOffset = remember { Animatable(0f) }
    var horizontalDragOffset by remember { mutableFloatStateOf(0f) }
    var horizontalIsDragging by remember { mutableStateOf(false) }
    var horizontalSettleJob by remember { mutableStateOf<Job?>(null) }
    var horizontalSwipeCommitInProgress by remember { mutableStateOf(false) }

    val currentTrackId = track?.id
    var lastTrackId by remember { mutableStateOf(currentTrackId) }
    var synchronousSwipeOffsetReset by remember { mutableStateOf(false) }

    if (currentTrackId != lastTrackId) {
        lastTrackId = currentTrackId
        horizontalDragOffset = 0f
        if (!horizontalSwipeCommitInProgress) {
            synchronousSwipeOffsetReset = true
            horizontalSettleJob?.cancel()
        }
    }

    LaunchedEffect(currentTrackId, currentIndex) {
        horizontalSettleOffset.snapTo(0f)
        synchronousSwipeOffsetReset = false
        horizontalSwipeCommitInProgress = false
    }

    val inheritedContinuousMotionEnabled = LocalContinuousMotionEnabled.current
    var playerContinuousMotionEnabled by remember(track?.id) { mutableStateOf(false) }
    LaunchedEffect(track?.id, inheritedContinuousMotionEnabled) {
        playerContinuousMotionEnabled = false
        if (track != null && inheritedContinuousMotionEnabled) {
            delay(MobilePlayerContinuousMotionDelayMs)
            playerContinuousMotionEnabled = true
        }
    }

    var equalizerOpen by remember { mutableStateOf(false) }
    val trackNavigationActions = LocalTrackNavigationActions.current
    val likeActions = LocalLikeActions.current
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

    val navBarColor = PhoebeUi.navBar
    val shellRadialTint = PhoebeUi.shellRadialTint
    val shellTop = PhoebeUi.shellTop
    val canvasBackground = PhoebeUi.canvasBackground
    val borderColor = PhoebeUi.border
    val statusBarTop = if (isDesktopPlatform()) 0.dp else windowTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(modifier = modifier) {
        val screenWidth = maxWidth
        val screenHeight = maxHeight
        val showPinnedCast = castState.isAvailable || castState.isConnected
        val metrics = remember(
            screenWidth,
            screenHeight,
            statusBarTop,
            navBarBottom,
            track?.album?.isNotBlank(),
            remotePlaybackTarget != null,
            castState.isConnected,
            showPinnedCast,
        ) {
            computeMobilePlayerLayoutMetrics(
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                statusBarTop = statusBarTop,
                navBarBottom = navBarBottom,
                hasAlbum = track?.album?.isNotBlank() == true,
                hasRemoteTarget = remotePlaybackTarget != null,
                showMiniCast = castState.isConnected,
                showPinnedCast = showPinnedCast,
            )
        }
        val sheetRangePx = with(density) { metrics.sheetRange.toPx().coerceAtLeast(1f) }
        val metricsState = rememberUpdatedState(metrics)

        // Normalized queue sheet fraction: 0f = State 2, peekFraction = State 3, 1f = State 4.
        val sheetFractionAnimatable = remember(resolvedInitialStage) {
            Animatable(metrics.fractionForStage(resolvedInitialStage)).apply {
                updateBounds(lowerBound = 0f, upperBound = 1f)
            }
        }
        var isDraggingQueueSheet by remember { mutableStateOf(false) }
        var queueDragStartStage by remember { mutableStateOf(resolvedInitialStage) }
        val readSheetFraction: () -> Float = remember(sheetFractionAnimatable) {
            { sheetFractionAnimatable.value.coerceIn(0f, 1f) }
        }

        fun currentNearestQueueStage(): MobilePlayerQueueStage {
            val f = readSheetFraction()
            val peek = metricsState.value.peekFraction
            return when {
                f < peek * 0.5f -> MobilePlayerQueueStage.Collapsed
                f < (peek + 1f) * 0.5f -> MobilePlayerQueueStage.Peek
                else -> MobilePlayerQueueStage.Expanded
            }
        }

        fun animateQueueTo(stage: MobilePlayerQueueStage, initialVelocityPxPerSec: Float = 0f) {
            val target = metricsState.value.fractionForStage(stage)
            val initialFractionVelocity = (-initialVelocityPxPerSec / sheetRangePx).coerceIn(-18f, 18f)
            isDraggingQueueSheet = false
            scope.launch {
                sheetFractionAnimatable.animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = Spring.DampingRatioNoBouncy,
                    ),
                    initialVelocity = initialFractionVelocity,
                )
            }
        }

        fun beginQueueDrag() {
            isDraggingQueueSheet = true
            queueDragStartStage = currentNearestQueueStage()
            scope.launch { sheetFractionAnimatable.stop() }
        }

        fun dragQueueByPx(deltaYPx: Float) {
            val deltaFraction = -deltaYPx / sheetRangePx
            val next = (sheetFractionAnimatable.value + deltaFraction).coerceIn(0f, 1f)
            scope.launch {
                sheetFractionAnimatable.snapTo(next)
            }
        }

        fun endQueueDrag(velocityYPxPerSec: Float) {
            val targetStage = resolveMobileQueueSnapStage(
                currentFraction = sheetFractionAnimatable.value,
                peekFraction = metricsState.value.peekFraction,
                velocityYPxPerSec = velocityYPxPerSec,
                startStage = queueDragStartStage,
            )
            animateQueueTo(targetStage, initialVelocityPxPerSec = velocityYPxPerSec)
        }

        // Discrete phase states via derivedStateOf so dragging never recomposes every frame.
        val isCollapsedToMiniBar by remember {
            derivedStateOf { readExpansion() <= 0.01f }
        }
        val showExpandedContent by remember {
            derivedStateOf { readExpansion() > 0.04f }
        }
        // Keep expanded Now Playing subtrees mounted once opened so collapsing/re-expanding
        // and dragging the Up Next sheet never compose/destroy large hierarchies mid-gesture.
        // Hidden subtrees skip draw via drawWithContent when alpha <= 0.005f.
        var hasBeenExpanded by remember { mutableStateOf(showExpandedContent) }
        if (showExpandedContent) {
            hasBeenExpanded = true
        }
        val keepExpandedMounted = showExpandedContent || hasBeenExpanded
        val timelineVisible by remember {
            derivedStateOf {
                readExpansion() > 0.04f && metricsState.value.pinProgress(readSheetFraction()) < 0.70f
            }
        }
        val queueSheetInteractive by remember {
            derivedStateOf { readExpansion() > 0.50f }
        }
        val miniBarInteractive by remember {
            derivedStateOf { readExpansion() < 0.12f }
        }
        val fullHeroInteractive by remember {
            derivedStateOf {
                val e = readExpansion()
                val f = readSheetFraction()
                e > 0.85f && metricsState.value.pinProgress(f) < 0.35f
            }
        }
        val actionPillsInteractive by remember {
            derivedStateOf {
                val e = readExpansion()
                val f = readSheetFraction()
                e > 0.85f && metricsState.value.peekProgress(f) < 0.35f
            }
        }
        val pinnedTopBarInteractive by remember {
            derivedStateOf {
                val e = readExpansion()
                val f = readSheetFraction()
                e > 0.90f && metricsState.value.pinProgress(f) > 0.65f
            }
        }
        val queueOpenForBack by remember {
            derivedStateOf { readExpansion() > 0.90f && readSheetFraction() > 0.04f }
        }
        val metadataTextStable by remember {
            derivedStateOf {
                val e = readExpansion()
                val f = readSheetFraction()
                val peek = metricsState.value.peekFraction
                e < 0.05f || (
                    e > 0.96f && (
                        f < 0.04f ||
                            abs(f - peek) < 0.04f ||
                            f > 0.96f
                        )
                    )
            }
        }
        val showLiveVisualizer by remember(visualizerPreset, equalizerOpen) {
            derivedStateOf {
                visualizerPreset != NowPlayingVisualizerPreset.Artwork &&
                    !equalizerOpen &&
                    readExpansion() >= 0.96f &&
                    readSheetFraction() <= 0.04f
            }
        }
        val canFlipArtwork by remember {
            derivedStateOf {
                readExpansion() >= 0.96f && readSheetFraction() <= 0.04f
            }
        }
        val canToggleArtworkAspectFit by remember {
            derivedStateOf {
                val e = readExpansion()
                val f = readSheetFraction()
                e >= 0.96f && metricsState.value.pinProgress(f) <= 0.04f
            }
        }
        var artworkAspectFit by remember { mutableStateOf(false) }
        var artworkFlipRotation by remember(track?.id) { mutableFloatStateOf(0f) }
        val aspectFitAnimatable = remember { Animatable(0f) }
        LaunchedEffect(canToggleArtworkAspectFit) {
            if (!canToggleArtworkAspectFit && artworkAspectFit) {
                artworkAspectFit = false
            }
        }
        LaunchedEffect(artworkAspectFit) {
            aspectFitAnimatable.animateTo(
                targetValue = if (artworkAspectFit) 1f else 0f,
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            )
        }

        // When the player finishes collapsing back to State 1 (mini bar), reset queue sheet
        // so the next open always begins cleanly at State 2 (full-screen artwork).
        LaunchedEffect(isCollapsedToMiniBar) {
            if (isCollapsedToMiniBar && sheetFractionAnimatable.value > 0f) {
                sheetFractionAnimatable.snapTo(0f)
            }
        }

        // System Back inside States 3 & 4 collapses the Up Next sheet back to State 2 first;
        // in State 2, falls through to outer predictive-back / onBack to collapse to State 1.
        PlatformBackHandler(
            enabled = queueOpenForBack,
            onBack = { animateQueueTo(MobilePlayerQueueStage.Collapsed) },
        )
        PlatformBackHandler(
            enabled = handleSystemBack && !queueOpenForBack,
            onBack = onBack,
        )

        val onDragStartUpdated = rememberUpdatedState(onDragStart)
        val onDragUpdated = rememberUpdatedState(onDrag)
        val onDragEndUpdated = rememberUpdatedState(onDragEnd)

        val nextTrack = upNext.firstOrNull()
        val swipeThresholdPx = with(density) { 56.dp.toPx() }
        val readSwipeOffset: () -> Float = remember {
            {
                when {
                    synchronousSwipeOffsetReset -> 0f
                    horizontalSwipeCommitInProgress -> 0f
                    horizontalIsDragging -> horizontalDragOffset
                    else -> horizontalSettleOffset.value
                }
            }
        }

        fun settleHorizontalToCenter(fromOffset: Float) {
            horizontalSettleJob?.cancel()
            horizontalSettleJob = scope.launch {
                horizontalSettleOffset.snapTo(fromOffset)
                horizontalSettleOffset.animateTo(
                    0f,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessLow,
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                    ),
                )
            }
        }

        fun skipStepsForSwipe(releaseOffset: Float, artworkWidthPx: Float): Int {
            val rawSteps = (abs(releaseOffset) / artworkWidthPx.coerceAtLeast(1f)).toInt().coerceIn(1, 5)
            return if (readExpansion() < 0.1f) 1 else rawSteps
        }

        fun animateHorizontalSwipeCommit(releaseOffset: Float) {
            horizontalSettleJob?.cancel()
            horizontalSettleJob = scope.launch {
                horizontalSettleOffset.snapTo(releaseOffset)
                val artworkWidthPx = with(density) {
                    metricsState.value.artworkWidth(readExpansion(), readSheetFraction()).toPx()
                }
                when {
                    releaseOffset < -swipeThresholdPx && nextTrack != null -> {
                        horizontalSettleOffset.animateTo(
                            targetValue = -artworkWidthPx,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        )
                        horizontalSwipeCommitInProgress = true
                        onSkipQueueBy(skipStepsForSwipe(releaseOffset, artworkWidthPx))
                    }
                    releaseOffset > swipeThresholdPx && previousTrack != null -> {
                        horizontalSettleOffset.animateTo(
                            targetValue = artworkWidthPx,
                            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                        )
                        horizontalSwipeCommitInProgress = true
                        onSkipQueueBy(-skipStepsForSwipe(releaseOffset, artworkWidthPx))
                    }
                    else -> {
                        horizontalSettleOffset.animateTo(
                            0f,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessLow,
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                            ),
                        )
                    }
                }
            }
        }

        val horizontalDragModifier = if (track != null) {
            Modifier.pointerInput(track.id, swipeThresholdPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        horizontalSettleJob?.cancel()
                        horizontalDragOffset = horizontalSettleOffset.value
                        horizontalIsDragging = true
                        scope.launch { horizontalSettleOffset.stop() }
                    },
                    onDragEnd = {
                        val releaseOffset = horizontalDragOffset
                        horizontalIsDragging = false
                        horizontalDragOffset = 0f
                        animateHorizontalSwipeCommit(releaseOffset)
                    },
                    onDragCancel = {
                        val releaseOffset = horizontalDragOffset
                        horizontalIsDragging = false
                        horizontalDragOffset = 0f
                        settleHorizontalToCenter(releaseOffset)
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

        // Unified vertical drag router covering all 4 states seamlessly.
        val unifiedVerticalDragModifier = Modifier.pointerInput(sheetRangePx) {
            var velocityTracker = VelocityTracker()
            var accumulatedY = 0f
            var route = VerticalDragRoute.Undecided
            detectVerticalDragGestures(
                onDragStart = {
                    velocityTracker = VelocityTracker()
                    accumulatedY = 0f
                    val exp = readExpansion()
                    val queueFrac = readSheetFraction()
                    route = when {
                        exp < 0.99f -> {
                            onDragStartUpdated.value()
                            VerticalDragRoute.PlayerExpansion
                        }
                        queueFrac > 0.01f -> {
                            beginQueueDrag()
                            VerticalDragRoute.QueueSheet
                        }
                        else -> VerticalDragRoute.Undecided
                    }
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    accumulatedY += dragAmount
                    velocityTracker.addPosition(change.uptimeMillis, Offset(0f, accumulatedY))
                    if (route == VerticalDragRoute.Undecided && abs(dragAmount) > 0.5f) {
                        route = if (dragAmount < 0f) {
                            beginQueueDrag()
                            VerticalDragRoute.QueueSheet
                        } else {
                            onDragStartUpdated.value()
                            VerticalDragRoute.PlayerExpansion
                        }
                    }
                    when (route) {
                        VerticalDragRoute.PlayerExpansion -> onDragUpdated.value(dragAmount)
                        VerticalDragRoute.QueueSheet -> dragQueueByPx(dragAmount)
                        VerticalDragRoute.Undecided -> Unit
                    }
                },
                onDragEnd = {
                    val velocityY = velocityTracker.calculateVelocity().y
                    when (route) {
                        VerticalDragRoute.PlayerExpansion -> onDragEndUpdated.value(velocityY)
                        VerticalDragRoute.QueueSheet -> endQueueDrag(velocityY)
                        VerticalDragRoute.Undecided -> Unit
                    }
                    route = VerticalDragRoute.Undecided
                },
                onDragCancel = {
                    when (route) {
                        VerticalDragRoute.PlayerExpansion -> onDragEndUpdated.value(0f)
                        VerticalDragRoute.QueueSheet -> endQueueDrag(0f)
                        VerticalDragRoute.Undecided -> Unit
                    }
                    route = VerticalDragRoute.Undecided
                },
            )
        }

        // Root player surface with deferred corner radius & background draw
        val rootCornerCache = remember { CachedTopRoundedShape() }
        val expandedBgBrush = remember(shellTop, canvasBackground) {
            Brush.verticalGradient(
                colors = listOf(
                    shellTop,
                    canvasBackground,
                    canvasBackground,
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(unifiedVerticalDragModifier)
                .graphicsLayer {
                    val cornerPx = lerp(14.dp, 0.dp, readExpansion()).toPx()
                    if (cornerPx > 0.5f) {
                        shape = rootCornerCache.shapeFor(cornerPx)
                        clip = true
                    } else {
                        shape = RectangleShape
                        clip = false
                    }
                }
                .drawBehind {
                    val exp = readExpansion()
                    if (exp > 0f) {
                        drawRect(brush = expandedBgBrush)
                        if (tintedBackgroundGradient) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        shellRadialTint.copy(alpha = exp),
                                        Color.Transparent,
                                    ),
                                    center = Offset(210f * this.density, 50f * this.density),
                                    radius = 520f * this.density,
                                ),
                            )
                        }
                    }
                    val collapsedAlpha = (1f - exp * 3f).coerceIn(0f, 1f)
                    if (collapsedAlpha > 0f) {
                        drawRect(color = navBarColor.copy(alpha = collapsedAlpha))
                    }
                    val borderAlpha = borderColor.alpha * (1f - exp)
                    if (borderAlpha > 0.005f) {
                        val cornerPx = lerp(14.dp, 0.dp, exp).toPx()
                        drawRoundRect(
                            color = borderColor.copy(alpha = borderAlpha),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                },
        ) {
            // 1. State 4 Pinned Top Bar backdrop + progress hairline (behind shared artwork/text/controls)
            if (keepExpandedMounted && track != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(metrics.pinnedBarBottom)
                        .drawWithContent {
                            val exp = readExpansion()
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            if (exp > 0.01f && pin > 0.15f) drawContent()
                        }
                        .drawBehind {
                            val exp = readExpansion()
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            val alpha = (exp * ((pin - 0.15f) / 0.65f)).coerceIn(0f, 1f)
                            if (alpha > 0.005f) {
                                drawRect(color = canvasBackground.copy(alpha = alpha))
                            }
                        },
                ) {
                    val trackDuration = track.durationMs.coerceAtLeast(1L)
                    PinnedTopBarProgressHairline(
                        progressProvider = {
                            if (track.durationMs > 0L) {
                                (readPositionMs().toFloat() / trackDuration.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                        },
                        alphaProvider = {
                            val exp = readExpansion()
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            (exp * ((pin - 0.55f) / 0.45f)).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // 2. Empty-state fallback when no track is loaded
            if (track == null && showExpandedContent) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = metrics.topOverlayBarY + metrics.topOverlayBarHeight + 16.dp)
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            alpha = ((readExpansion() - 0.2f) * 1.25f).coerceIn(0f, 1f)
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyNowPlayingArtworkSlot(Modifier.fillMaxSize(), glyphSp = 64.sp)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        "Nothing playing",
                        color = PhoebeUi.primaryText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Choose a song from your library or search.",
                        color = PhoebeUi.secondaryText,
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                    )
                }
            }

            // 3. Shared Artwork across ALL 4 States (Uniform-scale crop, zero distortion, zero recomposition)
            if (track != null) {
                val innerWidthPx = with(density) { screenWidth.roundToPx().coerceAtLeast(1) }
                val innerHeightPx = with(density) { metrics.fullArtworkHeight.roundToPx().coerceAtLeast(1) }
                val fitSideInset = 16.dp
                val fitTop = metrics.topOverlayBarY + metrics.topOverlayBarHeight + 8.dp
                val fitBottomFull = (metrics.fullMetadataY - 12.dp).coerceAtLeast(fitTop + 120.dp)
                val fitBottomPeek = (metrics.peekMetadataY - 8.dp).coerceAtLeast(fitTop + 88.dp)
                val fitMaxWidth = (screenWidth - fitSideInset * 2f).coerceAtLeast(120.dp)
                val backCardPadding = PaddingValues(
                    top = metrics.topOverlayBarY + metrics.topOverlayBarHeight + 8.dp,
                    bottom = (metrics.fullArtworkHeight - metrics.fullMetadataY + 12.dp).coerceAtLeast(16.dp),
                    start = 16.dp,
                    end = 16.dp,
                )

                SharedArtworkViewport(
                    innerWidthPx = innerWidthPx,
                    innerHeightPx = innerHeightPx,
                    fitChildToViewportProvider = {
                        val pin = metricsState.value.pinProgress(readSheetFraction())
                        aspectFitAnimatable.value * (1f - pin) > 0.01f
                    },
                    viewportXProvider = {
                        val exp = readExpansion()
                        val f = readSheetFraction()
                        val fit = aspectFitAnimatable.value * (1f - metricsState.value.pinProgress(f))
                        val swipe = if (exp < 0.1f) readSwipeOffset() else 0f
                        val baseX = metricsState.value.artworkX(exp, f)
                        with(density) { lerp(baseX, fitSideInset, fit).toPx() } + swipe
                    },
                    viewportYProvider = {
                        val exp = readExpansion()
                        val f = readSheetFraction()
                        val fit = aspectFitAnimatable.value * (1f - metricsState.value.pinProgress(f))
                        val baseY = metricsState.value.artworkY(exp, f)
                        with(density) { lerp(baseY, fitTop, fit).toPx() }
                    },
                    viewportWidthPxProvider = {
                        val exp = readExpansion()
                        val f = readSheetFraction()
                        val fit = aspectFitAnimatable.value * (1f - metricsState.value.pinProgress(f))
                        val baseW = metricsState.value.artworkWidth(exp, f)
                        with(density) { lerp(baseW, fitMaxWidth, fit).toPx() }
                    },
                    viewportHeightPxProvider = {
                        val exp = readExpansion()
                        val f = readSheetFraction()
                        val m = metricsState.value
                        val peek = m.peekProgress(f)
                        val fit = aspectFitAnimatable.value * (1f - m.pinProgress(f))
                        val fitMaxHeight = (lerp(fitBottomFull, fitBottomPeek, peek) - fitTop)
                            .coerceAtLeast(88.dp)
                        val baseH = m.artworkHeight(exp, f)
                        with(density) { lerp(baseH, fitMaxHeight, fit).toPx() }
                    },
                    cornerRadiusPxProvider = {
                        val exp = readExpansion()
                        val f = readSheetFraction()
                        val fit = aspectFitAnimatable.value * (1f - metricsState.value.pinProgress(f))
                        val baseR = metricsState.value.artworkCornerRadius(exp, f)
                        with(density) { lerp(baseR, 14.dp, fit).toPx() }
                    },
                    alphaProvider = {
                        val exp = readExpansion()
                        if (exp < 0.1f) {
                            val swipeProgress = (abs(readSwipeOffset()) / swipeThresholdPx).coerceIn(0f, 1f)
                            1f - swipeProgress * 0.14f
                        } else {
                            1f
                        }
                    },
                    scrimCanvasColor = canvasBackground,
                    scrimAlphaProvider = {
                        val exp = readExpansion()
                        val pin = metricsState.value.pinProgress(readSheetFraction())
                        val fitFade = (1f - aspectFitAnimatable.value * 1.4f).coerceIn(0f, 1f)
                        val flipFade = (1f - (artworkFlipRotation / 75f)).coerceIn(0f, 1f)
                        (
                            ((exp - 0.15f) / 0.85f).coerceIn(0f, 1f) *
                                (1f - pin * 1.5f).coerceIn(0f, 1f) *
                                fitFade *
                                flipFade
                            ).coerceIn(0f, 1f)
                    },
                    modifier = if (fullHeroInteractive) horizontalDragModifier else Modifier,
                ) {
                    SwipeableMobileArtwork(
                        track = track,
                        nextTrack = nextTrack,
                        previousTrack = previousTrack,
                        swipeOffsetProvider = {
                            if (readExpansion() > 0.5f && metricsState.value.pinProgress(readSheetFraction()) < 0.4f) {
                                readSwipeOffset()
                            } else {
                                0f
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) { t ->
                        val useVisualizer = showLiveVisualizer && t.id == track.id
                        if (!useVisualizer) {
                            FlippableSongArtwork(
                                track = t,
                                modifier = Modifier.fillMaxSize(),
                                maxDecodeDimension = playerHeroArtworkMaxDecodeDimension(),
                                radius = if (artworkAspectFit) 12.dp else 0.dp,
                                shape = if (artworkAspectFit) RoundedCornerShape(12.dp) else RectangleShape,
                                elevated = false,
                                forceSquare = false,
                                contentScale = if (artworkAspectFit) ContentScale.Fit else ContentScale.Crop,
                                allowFlip = canFlipArtwork && !artworkAspectFit,
                                backOuterPadding = backCardPadding,
                                backShape = RoundedCornerShape(16.dp),
                                onFrontClick = {
                                    if (canToggleArtworkAspectFit) {
                                        artworkAspectFit = !artworkAspectFit
                                    }
                                },
                                onFlipRotationChange = { rotation ->
                                    if (t.id == track.id) {
                                        artworkFlipRotation = rotation
                                    }
                                },
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                NowPlayingVisualizerSurface(
                                    preset = visualizerPreset,
                                    track = t,
                                    isPlaying = isPlaying,
                                    positionMs = readPositionMs(),
                                    modifier = Modifier.fillMaxSize(),
                                    fullscreenButtonAlpha = 1f,
                                    suspendRendering = false,
                                )
                            }
                        }
                    }
                }
            }

            // 4. Expanded Player Action Pills, Waveform ProgressLine & Transport Controls (States 2 & 3)
            if (keepExpandedMounted) {
                val utilityTrack = track
                val isRadio = utilityTrack?.id?.startsWith("radio:") == true
                val showLikeControl = utilityTrack != null && (
                    isRadio || (likeActions.likesEnabled && utilityTrack.canTogglePlexLike())
                    )
                val showListenBrainzFeedback = utilityTrack != null &&
                    !isRadio &&
                    listenBrainzFeedbackTarget.available &&
                    listenBrainzFeedbackTarget.trackId == utilityTrack.id

                // State 2 Action Pills Row (kept mounted while expanded; skipped in draw when faded out)
                MobilePlayerActionPillsRow(
                    track = utilityTrack,
                    showLikeControl = showLikeControl,
                    liked = utilityTrack?.let(likeActions::isLiked) == true,
                    onToggleLiked = { if (actionPillsInteractive) utilityTrack?.let(likeActions.onToggleLiked) },
                    showLyricsControl = !isRadio,
                    showListenBrainzFeedback = showListenBrainzFeedback,
                    listenBrainzFeedbackTarget = listenBrainzFeedbackTarget,
                    onListenBrainzFeedback = { if (actionPillsInteractive) onListenBrainzFeedback(it) },
                    equalizerActive = equalizerProfile.enabled,
                    visualizerPreset = visualizerPreset,
                    ultimateGuitarTrack = utilityTrack?.takeIf {
                        !isRadio && showUltimateGuitarButton && it.title.isNotBlank()
                    },
                    onLyrics = { if (actionPillsInteractive) onLyrics() },
                    onEqualizer = { if (actionPillsInteractive) equalizerOpen = true },
                    onUltimateGuitar = { if (actionPillsInteractive) onUltimateGuitar(it) },
                    onVisualizerPreset = { if (actionPillsInteractive) onVisualizerPreset(it) },
                    modifier = Modifier
                        .offset {
                            val peek = metricsState.value.peekProgress(readSheetFraction())
                            val yPx = metricsState.value.fullPillsY.toPx() - 16.dp.toPx() * peek
                            IntOffset(0, yPx.roundToInt())
                        }
                        .height(metrics.pillsRowHeight)
                        .drawWithContent {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val peek = metricsState.value.peekProgress(readSheetFraction())
                            if (expAlpha * (1f - peek * 1.9f) > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val peek = metricsState.value.peekProgress(readSheetFraction())
                            alpha = expAlpha * (1f - peek * 1.9f).coerceIn(0f, 1f)
                        },
                )

                // Waveform ProgressLine (glides smoothly from State 2 -> State 3, fades out into State 4)
                MobilePlayerTimelineProgressLine(
                    track = track,
                    isVisible = timelineVisible,
                    positionMsProvider = readPositionMs,
                    bufferedPositionMsProvider = readBufferedPositionMs,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    onSeek = if (track != null && fullHeroInteractive) onSeek else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset {
                            IntOffset(
                                x = 0,
                                y = metricsState.value.progressY(readSheetFraction()).roundToPx(),
                            )
                        }
                        .height(metrics.fullProgressHeight)
                        .padding(horizontal = 20.dp)
                        .drawWithContent {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            if (expAlpha * (1f - pin * 2.2f) > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            val a = expAlpha * (1f - pin * 2.2f).coerceIn(0f, 1f)
                            alpha = if (a > 0.99f) 1f else a
                        },
                )

                // Transport Controls Row: Shuffle, Previous, [Shared PlayButton gap], Next, Repeat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset {
                            val f = readSheetFraction()
                            val m = metricsState.value
                            val playY = m.playButtonY(1f, f)
                            val playSize = m.playButtonSize(1f, f)
                            val rowY = playY + (playSize - m.fullPlayButtonSize) / 2f
                            IntOffset(0, rowY.roundToPx())
                        }
                        .height(metrics.fullPlayButtonSize)
                        .padding(horizontal = 20.dp)
                        .drawWithContent {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            if (expAlpha * (1f - pin * 2.2f) > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            alpha = expAlpha * (1f - pin * 2.2f).coerceIn(0f, 1f)
                        },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ShuffleIcon(
                        active = shuffle,
                        onClick = { if (fullHeroInteractive) onShuffle() },
                    )
                    TransportIcon(
                        PhoebeIcon.Previous,
                        "Previous Track",
                        onClick = { if (fullHeroInteractive) onPrevious() },
                        iconSize = 18.dp,
                    )
                    Spacer(Modifier.size(metrics.fullPlayButtonSize))
                    TransportIcon(
                        PhoebeIcon.Next,
                        "Next Track",
                        onClick = { if (fullHeroInteractive) onNext() },
                        iconSize = 18.dp,
                    )
                    RepeatIcon(
                        mode = repeat,
                        onClick = { if (fullHeroInteractive) onRepeat() },
                    )
                }

                // Top Overlay Bar (Collapse chevron, Quality badge, Cast, More) for States 2 & 3
                MobilePlayerTopOverlayBar(
                    track = track,
                    playingQuality = track?.let {
                        StreamingPlaybackPolicyHolder.artworkQuality(it.id, effectiveStreamingQuality)
                    } ?: effectiveStreamingQuality,
                    castState = castState,
                    onCollapse = { if (fullHeroInteractive) onBack() },
                    onCast = { if (fullHeroInteractive) onCast() },
                    onMore = if (fullHeroInteractive) onOpenSongDetail else null,
                    modifier = Modifier
                        .offset { IntOffset(0, metricsState.value.topOverlayBarY.roundToPx()) }
                        .height(metrics.topOverlayBarHeight)
                        .drawWithContent {
                            val expAlpha = ((readExpansion() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            if (expAlpha * (1f - pin * 2.3f) > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            val expAlpha = ((readExpansion() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            val pin = metricsState.value.pinProgress(readSheetFraction())
                            alpha = expAlpha * (1f - pin * 2.3f).coerceIn(0f, 1f)
                        },
                )
            }

            // 5. Shared Track Metadata (Title, Artist, fading Album/RemoteTarget) across ALL 4 States
            if (track != null) {
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            val exp = readExpansion()
                            val f = readSheetFraction()
                            val m = metricsState.value
                            var tx = m.textX(exp, f).toPx()
                            val ty = m.textY(exp, f).toPx()
                            if (exp < 0.1f) {
                                val swipe = readSwipeOffset()
                                tx += swipe
                                val swipeProgress = (abs(swipe) / swipeThresholdPx).coerceIn(0f, 1f)
                                alpha = 1f - swipeProgress * 0.14f
                                val scale = 1f - swipeProgress * 0.025f
                                scaleX = scale
                                scaleY = scale
                            }
                            translationX = tx
                            translationY = ty
                        },
                ) {
                    ScaledTextSlot(
                        widthPxProvider = {
                            with(density) {
                                metricsState.value.textWidth(readExpansion(), readSheetFraction()).toPx()
                            }
                        },
                        scaleProvider = {
                            metricsState.value.titleScale(readExpansion(), readSheetFraction())
                        },
                        settled = metadataTextStable,
                    ) {
                        AutoScrollingText(
                            text = track.title,
                            color = PhoebeUi.primaryText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = 29.sp,
                            marqueeEnabled = metadataTextStable,
                            modifier = if (fullHeroInteractive) {
                                Modifier.clickable { onOpenSongDetail(track) }
                            } else {
                                Modifier
                            },
                        )
                    }
                    ScaledTextSlot(
                        widthPxProvider = {
                            with(density) {
                                metricsState.value.textWidth(readExpansion(), readSheetFraction()).toPx()
                            }
                        },
                        scaleProvider = {
                            metricsState.value.artistScale(readExpansion(), readSheetFraction())
                        },
                        settled = metadataTextStable,
                    ) {
                        AutoScrollingText(
                            text = track.artist,
                            color = PhoebeUi.secondaryText,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            marqueeEnabled = metadataTextStable,
                            modifier = if (fullHeroInteractive && track.artist.isNotBlank()) {
                                Modifier.clickable { trackNavigationActions.onOpenArtistForTrack(track) }
                            } else {
                                Modifier
                            },
                        )
                    }
                    if (keepExpandedMounted && track.album.isNotBlank()) {
                        val albumWidth = (screenWidth - 40.dp).coerceAtLeast(120.dp)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 16.dp)
                                .layout { measurable, constraints ->
                                    val w = albumWidth.roundToPx().coerceAtLeast(1)
                                    val placeable = measurable.measure(
                                        constraints.copy(minWidth = 0, maxWidth = w),
                                    )
                                    layout(placeable.width, placeable.height) {
                                        placeable.place(0, 0)
                                    }
                                }
                                .drawWithContent {
                                    val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                    val peek = metricsState.value.peekProgress(readSheetFraction())
                                    if (expAlpha * (1f - peek * 2.2f) > 0.005f) drawContent()
                                }
                                .graphicsLayer {
                                    val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                    val peek = metricsState.value.peekProgress(readSheetFraction())
                                    val a = expAlpha * (1f - peek * 2.2f).coerceIn(0f, 1f)
                                    alpha = if (a > 0.99f) 1f else a
                                },
                        ) {
                            AutoScrollingText(
                                text = track.album,
                                color = PhoebeUi.mutedText,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                marqueeEnabled = metadataTextStable,
                                modifier = if (actionPillsInteractive) {
                                    Modifier.clickable { trackNavigationActions.onOpenAlbumForTrack(track) }
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                    if (keepExpandedMounted && remotePlaybackTarget != null) {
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
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer {
                                val expAlpha = ((readExpansion() - 0.65f) / 0.35f).coerceIn(0f, 1f)
                                val peek = metricsState.value.peekProgress(readSheetFraction())
                                alpha = expAlpha * (1f - peek * 2.2f).coerceIn(0f, 1f)
                            },
                        )
                    }
                }
            }

            // 6. Tap/Swipe overlay for State 1 Mini Bar & State 4 Pinned Top Bar (below Play/Cast buttons)
            if (track != null && miniBarInteractive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(metrics.miniBarHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick,
                        )
                        .then(horizontalDragModifier)
                        .semantics { contentDescription = "Expand Now Playing" },
                )
            }
            if (track != null && pinnedTopBarInteractive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(metrics.pinnedBarBottom)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { animateQueueTo(MobilePlayerQueueStage.Collapsed) },
                        )
                        .semantics { contentDescription = "Return to full artwork player" },
                )
            }

            // 7. Shared Cast Button (State 1 Mini Bar when connected & State 4 Pinned Top Bar)
            if (track != null && (castState.isConnected || showPinnedCast)) {
                CastIcon(
                    active = castState.isConnected,
                    loading = castState.isBuffering,
                    enabled = castState.isAvailable || castState.isConnected,
                    onClick = onCast,
                    modifier = Modifier
                        .graphicsLayer {
                            val exp = readExpansion()
                            val f = readSheetFraction()
                            val m = metricsState.value
                            val pin = m.pinProgress(f)
                            val showInMini = castState.isConnected
                            val miniAlpha = if (showInMini) (1f - exp * 3f).coerceIn(0f, 1f) else 0f
                            val pinnedAlpha = if (showPinnedCast) {
                                (exp * ((pin - 0.45f) / 0.55f)).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            alpha = max(miniAlpha, pinnedAlpha)
                            val usePinnedPos = exp > 0.5f
                            var tx = if (usePinnedPos) m.pinnedCastButtonX.toPx() else m.miniCastButtonX.toPx()
                            val ty = if (usePinnedPos) m.pinnedCastButtonY.toPx() else m.miniCastButtonY.toPx()
                            if (exp < 0.1f) {
                                val swipe = readSwipeOffset()
                                tx += swipe
                                val swipeProgress = (abs(swipe) / swipeThresholdPx).coerceIn(0f, 1f)
                                alpha *= (1f - swipeProgress * 0.14f)
                            }
                            translationX = tx
                            translationY = ty
                        }
                        .then(if (miniBarInteractive) horizontalDragModifier else Modifier),
                )
            }

            // 8. Shared Play/Pause Button morphing smoothly across ALL 4 States
            if (track != null) {
                PlayButton(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    size = metrics.fullPlayButtonSize,
                    onClick = onToggle,
                    enabled = true,
                    elevated = false,
                    modifier = Modifier
                        .graphicsLayer {
                            val exp = readExpansion()
                            val f = readSheetFraction()
                            val m = metricsState.value
                            val currentSize = m.playButtonSize(exp, f)
                            val scale = (currentSize.value / m.fullPlayButtonSize.value.coerceAtLeast(1f))
                                .coerceIn(0.4f, 1.2f)
                            var tx = m.playButtonX(exp, f).toPx()
                            val ty = m.playButtonY(exp, f).toPx()
                            var extraScale = 1f
                            if (exp < 0.1f) {
                                val swipe = readSwipeOffset()
                                tx += swipe
                                val swipeProgress = (abs(swipe) / swipeThresholdPx).coerceIn(0f, 1f)
                                alpha = 1f - swipeProgress * 0.14f
                                extraScale = 1f - swipeProgress * 0.025f
                            }
                            translationX = tx
                            translationY = ty
                            scaleX = scale * extraScale
                            scaleY = scale * extraScale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .then(if (miniBarInteractive) horizontalDragModifier else Modifier),
                )
            }

            // 9. Rising 3-Stop Up Next Sheet (State 2 handle -> State 3 Peek -> State 4 Full Scrollable List)
            if (keepExpandedMounted) {
                MobileQueueSheet(
                    currentTrack = track,
                    upNext = upNext,
                    upNextDivider = upNextDivider,
                    keepPlayingEnabled = keepPlayingEnabled,
                    currentIndex = currentIndex,
                    repeat = repeat,
                    sheetFractionProvider = readSheetFraction,
                    peekFraction = metrics.peekFraction,
                    isDragging = isDraggingQueueSheet,
                    onHeaderClick = {
                        when (currentNearestQueueStage()) {
                            MobilePlayerQueueStage.Collapsed -> animateQueueTo(MobilePlayerQueueStage.Peek)
                            MobilePlayerQueueStage.Peek -> animateQueueTo(MobilePlayerQueueStage.Expanded)
                            MobilePlayerQueueStage.Expanded -> animateQueueTo(MobilePlayerQueueStage.Collapsed)
                        }
                    },
                    onToggleExpanded = {
                        when (currentNearestQueueStage()) {
                            MobilePlayerQueueStage.Expanded -> animateQueueTo(MobilePlayerQueueStage.Collapsed)
                            else -> animateQueueTo(MobilePlayerQueueStage.Expanded)
                        }
                    },
                    onSheetDrag = { deltaYPx -> dragQueueByPx(deltaYPx) },
                    onSheetDragStart = { beginQueueDrag() },
                    onSheetDragEnd = { velocityYPxPerSec -> endQueueDrag(velocityYPxPerSec) },
                    onPlayQueue = onPlayQueue,
                    onKeepPlayingEnabled = onKeepPlayingEnabled,
                    onMoveUpNext = onMoveUpNext,
                    onRemoveUpNext = onRemoveUpNext,
                    onOpenTrackDetail = onOpenSongDetail,
                    interactive = queueSheetInteractive,
                    listState = upNextListState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(metrics.expandedSheetHeight)
                        .drawWithContent {
                            if (readExpansion() > 0.68f) drawContent()
                        }
                        .graphicsLayer {
                            val m = metricsState.value
                            val exp = readExpansion()
                            val visibleHeight = m.sheetHeightForFraction(readSheetFraction())
                            translationY = if (exp <= 0.68f) {
                                m.expandedSheetHeight.toPx()
                            } else {
                                (m.expandedSheetHeight - visibleHeight).toPx().coerceAtLeast(0f)
                            }
                            val a = ((exp - 0.68f) / 0.32f).coerceIn(0f, 1f)
                            alpha = if (a > 0.99f) 1f else a
                        },
                )
            }
        }
    }
}

/**
 * Isolates playback-tick recompositions to the waveform/timestamp bar so [MobilePlayer],
 * [SharedArtworkViewport], and [MobileQueueSheet] do not recompose on every position update.
 */
@Composable
private fun MobilePlayerTimelineProgressLine(
    track: Track?,
    isVisible: Boolean,
    positionMsProvider: () -> Long,
    bufferedPositionMsProvider: () -> Long,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onSeek: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val positionMs = if (isVisible) positionMsProvider() else 0L
    val bufferedPositionMs = if (isVisible) bufferedPositionMsProvider() else 0L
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
        durationMs = track?.durationMs ?: 0L,
        waveformSeed = track?.let(::trackWaveformSeed) ?: "",
        barHeight = 24.dp,
        modifier = modifier,
        onSeek = onSeek,
    )
}

private class CachedTopRoundedShape {
    private var cachedPx: Int = -1
    private var cachedShape: Shape = RectangleShape

    fun shapeFor(px: Float): Shape {
        val quantized = px.roundToInt().coerceAtLeast(1)
        if (quantized != cachedPx) {
            cachedPx = quantized
            cachedShape = RoundedCornerShape(topStart = quantized.toFloat(), topEnd = quantized.toFloat())
        }
        return cachedShape
    }
}

private class CachedUniformRoundedShape {
    private var cachedPx: Int = -1
    private var cachedShape: Shape = RectangleShape

    fun shapeFor(px: Float): Shape {
        val quantized = px.roundToInt().coerceAtLeast(1)
        if (quantized != cachedPx) {
            cachedPx = quantized
            cachedShape = RoundedCornerShape(quantized.toFloat())
        }
        return cachedShape
    }
}

/**
 * Clips and uniformly scales a single shared artwork subtree across all 4 player states
 * without aspect-ratio distortion, recomposition, or child re-measurement.
 */
@Composable
private fun SharedArtworkViewport(
    innerWidthPx: Int,
    innerHeightPx: Int,
    fitChildToViewportProvider: () -> Boolean,
    viewportXProvider: () -> Float,
    viewportYProvider: () -> Float,
    viewportWidthPxProvider: () -> Float,
    viewportHeightPxProvider: () -> Float,
    cornerRadiusPxProvider: () -> Float,
    alphaProvider: () -> Float,
    scrimCanvasColor: Color,
    scrimAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val cornerCache = remember { CachedUniformRoundedShape() }
    Layout(
        content = content,
        modifier = Modifier
            // Position the layout itself (not just its draw layer) so pointer hit-testing
            // and semantics track the visible artwork viewport in every state, including
            // the inset aspect-fit mode.
            .offset {
                IntOffset(
                    x = viewportXProvider().roundToInt(),
                    y = viewportYProvider().roundToInt(),
                )
            }
            .then(modifier)
            .graphicsLayer {
                val a = alphaProvider()
                alpha = if (a > 0.995f) 1f else a
                val r = cornerRadiusPxProvider()
                if (r > 0.5f) {
                    shape = cornerCache.shapeFor(r)
                    clip = true
                } else {
                    shape = RectangleShape
                    clip = true
                }
            }
            .drawWithContent {
                drawContent()
                val scrimAlpha = scrimAlphaProvider().coerceIn(0f, 1f)
                if (scrimAlpha > 0.005f && size.height > 0f) {
                    val topBandHeight = size.height * 0.28f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Black.copy(alpha = 0.42f * scrimAlpha),
                                0.57f to Color.Black.copy(alpha = 0.16f * scrimAlpha),
                                1.00f to Color.Transparent,
                            ),
                            startY = 0f,
                            endY = topBandHeight,
                        ),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(size.width, topBandHeight),
                    )
                    val bottomBandStart = size.height * 0.60f
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.475f to scrimCanvasColor.copy(alpha = 0.62f * scrimAlpha),
                                0.825f to scrimCanvasColor.copy(alpha = 0.95f * scrimAlpha),
                                1.00f to scrimCanvasColor.copy(alpha = scrimAlpha),
                            ),
                            startY = bottomBandStart,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, bottomBandStart),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height - bottomBandStart),
                    )
                }
            },
    ) { measurables, _ ->
        val vpW = viewportWidthPxProvider().roundToInt().coerceAtLeast(1)
        val vpH = viewportHeightPxProvider().roundToInt().coerceAtLeast(1)
        val fitToViewport = fitChildToViewportProvider()
        val childW = if (fitToViewport) vpW else innerWidthPx
        val childH = if (fitToViewport) vpH else innerHeightPx
        val artworkPlaceable = measurables[0].measure(Constraints.fixed(childW, childH))
        val scale = if (fitToViewport) {
            1f
        } else {
            max(
                vpW.toFloat() / innerWidthPx.toFloat(),
                vpH.toFloat() / innerHeightPx.toFloat(),
            ).coerceAtLeast(0.01f)
        }
        val offsetX = ((vpW - childW) / 2f).roundToInt()
        val offsetY = ((vpH - childH) / 2f).roundToInt()

        layout(vpW, vpH) {
            artworkPlaceable.placeWithLayer(offsetX, offsetY) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
        }
    }
}

/**
 * Smoothly scales single-line text in layout/draw phases so typography morphs cleanly
 * across all 4 player states without recomposing or causing font-size relayout jitter.
 * Keeps the child's measured width frozen while dragging/animating so Android StaticLayout
 * does not rebuild text layout on every frame, clipping cleanly to the target width instead.
 */
@Composable
private fun ScaledTextSlot(
    widthPxProvider: () -> Float,
    scaleProvider: () -> Float,
    settled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val lastMeasuredUnscaledW = remember { IntArray(1) }
    val settledState = rememberUpdatedState(settled)
    Layout(
        content = content,
        modifier = modifier.drawWithContent {
            clipRect(right = size.width) {
                this@drawWithContent.drawContent()
            }
        },
    ) { measurables, constraints ->
        val targetW = widthPxProvider().roundToInt().coerceAtLeast(1)
        val scale = scaleProvider().coerceIn(0.25f, 2f)
        val desiredUnscaledW = (targetW / scale).roundToInt().coerceAtLeast(1)
        val unscaledW = if (settledState.value || lastMeasuredUnscaledW[0] <= 0) {
            lastMeasuredUnscaledW[0] = desiredUnscaledW
            desiredUnscaledW
        } else {
            lastMeasuredUnscaledW[0]
        }
        val placeable = measurables[0].measure(
            constraints.copy(minWidth = unscaledW, maxWidth = unscaledW),
        )
        val scaledH = (placeable.height * scale).roundToInt().coerceAtLeast(1)
        layout(targetW, scaledH) {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}
