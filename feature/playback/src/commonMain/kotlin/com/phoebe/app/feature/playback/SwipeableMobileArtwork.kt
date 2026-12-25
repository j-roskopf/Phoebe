package com.phoebe.app.feature.playback

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import com.phoebe.app.domain.Track
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SwipeableMobileArtwork(
    track: Track,
    nextTrack: Track?,
    previousTrack: Track?,
    swipeOffset: Float,
    modifier: Modifier = Modifier,
    trackContent: @Composable (Track) -> Unit,
) {
    SwipeableMobileArtwork(
        track = track,
        nextTrack = nextTrack,
        previousTrack = previousTrack,
        swipeOffsetProvider = { swipeOffset },
        modifier = modifier,
        trackContent = trackContent,
    )
}

@Composable
fun SwipeableMobileArtwork(
    track: Track,
    nextTrack: Track?,
    previousTrack: Track?,
    swipeOffsetProvider: () -> Float,
    modifier: Modifier = Modifier,
    trackContent: @Composable (Track) -> Unit,
) {
    var widthPx by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .onSizeChanged { size ->
                val newWidth = size.width.toFloat()
                if (newWidth != widthPx) {
                    widthPx = newWidth
                }
            }
            .clipToBounds()
            .semantics {
                contentDescription = "Album artwork. Swipe left for next track, swipe right for previous track."
            },
    ) {
        // Keep neighbors mounted off-screen. Page offsets are relative to the center
        // queue item ([previousTrack], track, [nextTrack]) so a track change with
        // swipeOffset == 0 keeps the new center tile visually stable.
        val pages = remember(track, nextTrack, previousTrack) {
            buildList {
                if (previousTrack != null) {
                    add(previousTrack)
                }
                add(track)
                if (nextTrack != null) {
                    add(nextTrack)
                }
            }
        }
        val centerPageIndex = when {
            previousTrack != null -> 1
            else -> 0
        }

        for ((index, pageTrack) in pages.withIndex()) {
            key(pageTrack.id) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset {
                            val pageOffsetPx = (index - centerPageIndex) * widthPx + swipeOffsetProvider()
                            IntOffset(pageOffsetPx.roundToInt(), 0)
                        }
                        .graphicsLayer {
                            if (index == centerPageIndex && widthPx > 0f) {
                                val dragProgress = (abs(swipeOffsetProvider()) / widthPx).coerceIn(0f, 1f)
                                val scale = 1f - dragProgress * 0.03f
                                scaleX = scale
                                scaleY = scale
                            }
                        },
                ) {
                    trackContent(pageTrack)
                }
            }
        }
    }
}
