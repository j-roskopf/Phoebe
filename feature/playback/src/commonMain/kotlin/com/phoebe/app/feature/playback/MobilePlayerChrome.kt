package com.phoebe.app.feature.playback

import com.phoebe.app.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoebe.app.data.ListenBrainzFeedbackScore
import com.phoebe.app.data.ListenBrainzFeedbackTarget
import com.phoebe.app.domain.NowPlayingVisualizerPreset
import com.phoebe.app.domain.StreamingQuality
import com.phoebe.app.domain.Track

fun lerp(start: Float, stop: Float, fraction: Float): Float {
    return start + fraction * (stop - start)
}

fun lerp(start: Dp, stop: Dp, fraction: Float): Dp {
    return Dp(start.value + fraction * (stop.value - start.value))
}

fun Modifier.playerDragGestures(
    expansionFraction: Float,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: (Float) -> Unit,
): Modifier = this.pointerInput(Unit) {
    var velocityTracker = VelocityTracker()
    var accumulatedY = 0f
    detectVerticalDragGestures(
        onDragStart = { _ ->
            velocityTracker = VelocityTracker()
            accumulatedY = 0f
            onDragStart()
        },
        onDragEnd = {
            val velocity = velocityTracker.calculateVelocity().y
            onDragEnd(velocity)
        },
        onDragCancel = {
            onDragEnd(0f)
        },
        onVerticalDrag = { change, dragAmount ->
            change.consume()
            accumulatedY += dragAmount
            velocityTracker.addPosition(change.uptimeMillis, Offset(0f, accumulatedY))
            onDrag(dragAmount)
        },
    )
}

/**
 * Top and bottom vertical gradient scrims laid over the full-bleed hero artwork so both
 * the status/top-bar icons and the lower title/artist metadata stay crisp over any cover art
 * in both light and dark themes.
 */
@Composable
internal fun MobileHeroArtworkScrim(
    canvasColor: Color,
    scrimAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawBehind {
            val alpha = scrimAlphaProvider().coerceIn(0f, 1f)
            if (alpha <= 0.005f || size.height <= 0f) return@drawBehind
            // Subtle top scrim behind status bar and top overlay buttons
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Black.copy(alpha = 0.42f * alpha),
                        0.16f to Color.Black.copy(alpha = 0.16f * alpha),
                        0.28f to Color.Transparent,
                    ),
                    startY = 0f,
                    endY = size.height,
                ),
            )
            // Seamless bottom fade melting artwork into the player canvas behind metadata
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.60f to Color.Transparent,
                        0.79f to canvasColor.copy(alpha = 0.62f * alpha),
                        0.93f to canvasColor.copy(alpha = 0.95f * alpha),
                        1.00f to canvasColor.copy(alpha = alpha),
                    ),
                    startY = 0f,
                    endY = size.height,
                ),
            )
        },
    )
}

@Composable
internal fun MobilePlayerTopOverlayBar(
    track: Track?,
    playingQuality: StreamingQuality,
    castState: com.phoebe.app.player.CastState,
    onCollapse: () -> Unit,
    onCast: () -> Unit,
    onMore: ((Track) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HeroBarIconButton(
            icon = PhoebeIcon.ChevronDown,
            description = "Collapse player",
            onClick = onCollapse,
        )
        Spacer(Modifier.weight(1f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (track != null) {
                AudioQualityBadge(
                    track = track,
                    onArtwork = true,
                    playingQuality = playingQuality,
                )
            }
            if (castState.isAvailable || castState.isConnected) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CastIcon(
                        active = castState.isConnected,
                        loading = castState.isBuffering,
                        enabled = true,
                        onClick = onCast,
                    )
                }
            }
            if (track != null && onMore != null) {
                HeroBarIconButton(
                    icon = PhoebeIcon.More,
                    description = "More options",
                    onClick = { onMore(track) },
                )
            }
        }
    }
}

@Composable
private fun HeroBarIconButton(
    icon: PhoebeIcon,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
internal fun MobilePlayerActionPillsRow(
    track: Track?,
    showLikeControl: Boolean,
    liked: Boolean,
    onToggleLiked: () -> Unit,
    showLyricsControl: Boolean = true,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    equalizerActive: Boolean,
    visualizerPreset: NowPlayingVisualizerPreset,
    ultimateGuitarTrack: Track?,
    onLyrics: () -> Unit,
    onEqualizer: () -> Unit,
    onUltimateGuitar: (Track) -> Unit,
    onVisualizerPreset: (NowPlayingVisualizerPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(999.dp)
    val pillFill = PhoebeUi.elevatedFill
    val pillBorder = PhoebeUi.border.copy(alpha = 0.42f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showLikeControl && track != null) {
            ActionPill(
                icon = PhoebeIcon.Heart,
                label = if (liked) "Liked" else "Like",
                description = if (liked) "Remove from Liked Songs" else "Add to Liked Songs",
                active = liked,
                filled = liked,
                onClick = onToggleLiked,
            )
        }
        if (showListenBrainzFeedback) {
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(pillShape)
                    .background(pillFill)
                    .border(1.dp, pillBorder, pillShape)
                    .padding(horizontal = 6.dp),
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
        if (showLyricsControl) {
            ActionPill(
                icon = PhoebeIcon.Lyrics,
                label = "Lyrics",
                description = "Lyrics",
                onClick = onLyrics,
            )
        }
        ActionPill(
            icon = PhoebeIcon.Equalizer,
            label = "EQ",
            description = "Equalizer",
            active = equalizerActive,
            onClick = onEqualizer,
        )
        if (ultimateGuitarTrack != null) {
            ActionPill(
                icon = PhoebeIcon.Guitar,
                label = "Tabs",
                description = "Open Ultimate Guitar",
                onClick = { onUltimateGuitar(ultimateGuitarTrack) },
            )
        }
        val visualizerActive = visualizerPreset != NowPlayingVisualizerPreset.Artwork
        Box(
            modifier = Modifier
                .height(36.dp)
                .clip(pillShape)
                .background(
                    if (visualizerActive) {
                        PhoebeUi.accent.copy(alpha = 0.20f)
                    } else {
                        pillFill
                    },
                )
                .border(
                    1.dp,
                    if (visualizerActive) PhoebeUi.accent.copy(alpha = 0.45f) else pillBorder,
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
    }
}

@Composable
private fun ActionPill(
    icon: PhoebeIcon,
    label: String,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(999.dp)
    val bg = if (active) PhoebeUi.accent.copy(alpha = 0.20f) else PhoebeUi.elevatedFill
    val border = if (active) PhoebeUi.accent.copy(alpha = 0.45f) else PhoebeUi.border.copy(alpha = 0.42f)
    val tint = if (active) PhoebeUi.accentLight else PhoebeUi.primaryText
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoebeIconView(
            icon = icon,
            tint = tint,
            modifier = Modifier.size(16.dp),
            filled = filled,
        )
        Text(
            text = label,
            color = tint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * Thin playback progress hairline drawn along the bottom edge of the State 4 pinned top bar.
 */
@Composable
internal fun PinnedTopBarProgressHairline(
    progressProvider: () -> Float,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val trackColor = PhoebeUi.progressTrack
    val activeColor = PhoebeUi.accentLight
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawBehind {
                val a = alphaProvider().coerceIn(0f, 1f)
                if (a <= 0.01f) return@drawBehind
                drawRect(color = trackColor.copy(alpha = 0.4f * a))
                val p = progressProvider().coerceIn(0f, 1f)
                if (p > 0f) {
                    drawRect(
                        color = activeColor.copy(alpha = a),
                        size = Size(size.width * p, size.height),
                    )
                }
            },
    )
}

@Composable
fun MobileArtworkMetadataScrim(
    blendOverlap: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawBehind {
            val overlapStop = (blendOverlap.toPx() / size.height).coerceIn(0f, 0.72f)
            val brush = if (overlapStop > 0f) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        (overlapStop * 0.92f) to Color.Transparent,
                        overlapStop to Color.Black.copy(alpha = 0.36f),
                        (overlapStop + 0.18f).coerceAtMost(0.9f) to Color.Black.copy(alpha = 0.68f),
                        1.00f to Color.Black.copy(alpha = 0.78f),
                    ),
                    startY = 0f,
                    endY = size.height,
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.52f),
                        Color.Black.copy(alpha = 0.78f),
                    ),
                    startY = 0f,
                    endY = size.height,
                )
            }
            drawRect(brush)
        },
    )
}

@Composable
fun BoxScope.MobileNowPlayingOverlayActions(
    track: Track,
    showAudioQualityBadge: Boolean,
    showFeedbackActions: Boolean,
    showLikeControl: Boolean,
    likeActions: LikeActions,
    showListenBrainzFeedback: Boolean,
    listenBrainzFeedbackTarget: ListenBrainzFeedbackTarget,
    onListenBrainzFeedback: (ListenBrainzFeedbackScore) -> Unit,
    alpha: Float = 1f,
    playingQuality: StreamingQuality = StreamingQuality.Original,
) {
    if (showAudioQualityBadge && alpha > 0f) {
        AudioQualityBadge(
            track = track,
            onArtwork = true,
            playingQuality = playingQuality,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .graphicsLayer { this.alpha = alpha },
        )
    }
    if (showFeedbackActions && alpha > 0f) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .graphicsLayer { this.alpha = alpha }
                .clip(RoundedCornerShape(999.dp))
                .background(PhoebeUi.canvasBackground.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showLikeControl) {
                LikeButton(
                    liked = likeActions.isLiked(track),
                    enabled = true,
                    onClick = { likeActions.onToggleLiked(track) },
                )
            }
            if (showListenBrainzFeedback) {
                ListenBrainzFeedbackControls(
                    target = listenBrainzFeedbackTarget,
                    onFeedback = onListenBrainzFeedback,
                    horizontalVotes = true,
                    showVoteBorders = false,
                )
            }
        }
    }
}
