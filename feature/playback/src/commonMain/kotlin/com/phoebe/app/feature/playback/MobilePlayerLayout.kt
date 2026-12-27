package com.phoebe.app.feature.playback

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.phoebe.app.ui.MobileMiniPlayerChromeHeight

/**
 * The vertical Up Next queue stages once the mobile player has expanded from the
 * collapsed mini bar (State 1):
 * - [Collapsed] = State 2: Full-screen artwork with bottom "Up Next" handle.
 * - [Peek] = State 3: Compressed artwork + controls above a partial Up Next list.
 * - [Expanded] = State 4: Compact pinned Now Playing bar at the top above the full scrollable queue.
 */
enum class MobilePlayerQueueStage {
    Collapsed,
    Peek,
    Expanded,
}

@Immutable
internal data class MobilePlayerLayoutMetrics(
    val screenWidth: Dp,
    val screenHeight: Dp,
    val statusBarTop: Dp,
    val navBarBottom: Dp,
    // State 1: Collapsed mini bar at bottom
    val miniBarHeight: Dp,
    val miniArtworkSize: Dp,
    val miniArtworkX: Dp,
    val miniArtworkY: Dp,
    val miniArtworkCorner: Dp,
    val miniPlayButtonSize: Dp,
    val miniPlayButtonX: Dp,
    val miniPlayButtonY: Dp,
    val miniCastButtonX: Dp,
    val miniCastButtonY: Dp,
    val miniTextX: Dp,
    val miniTextY: Dp,
    val miniTextWidth: Dp,
    // State 2: Full-screen artwork
    val topOverlayBarY: Dp,
    val topOverlayBarHeight: Dp,
    val fullArtworkHeight: Dp,
    val fullMetadataY: Dp,
    val fullMetadataHeight: Dp,
    val fullPillsY: Dp,
    val pillsRowHeight: Dp,
    val fullProgressY: Dp,
    val fullProgressHeight: Dp,
    val fullTransportY: Dp,
    val fullPlayButtonSize: Dp,
    val collapsedSheetHeight: Dp,
    // State 3: Peek Up Next
    val peekArtworkHeight: Dp,
    val peekMetadataY: Dp,
    val peekProgressY: Dp,
    val peekProgressHeight: Dp,
    val peekTransportY: Dp,
    val peekPlayButtonSize: Dp,
    val peekSheetHeight: Dp,
    // State 4: Pinned top bar + full Up Next queue
    val pinnedBarContentHeight: Dp,
    val pinnedBarBottom: Dp,
    val pinnedArtworkSize: Dp,
    val pinnedArtworkX: Dp,
    val pinnedArtworkY: Dp,
    val pinnedArtworkCorner: Dp,
    val pinnedPlayButtonSize: Dp,
    val pinnedPlayButtonX: Dp,
    val pinnedPlayButtonY: Dp,
    val pinnedCastButtonX: Dp,
    val pinnedCastButtonY: Dp,
    val pinnedTextX: Dp,
    val pinnedTextY: Dp,
    val pinnedTextWidth: Dp,
    val expandedSheetHeight: Dp,
    // Queue sheet fraction mapping
    val sheetRange: Dp,
    val peekFraction: Float,
) {
    fun fractionForStage(stage: MobilePlayerQueueStage): Float = when (stage) {
        MobilePlayerQueueStage.Collapsed -> 0f
        MobilePlayerQueueStage.Peek -> peekFraction
        MobilePlayerQueueStage.Expanded -> 1f
    }

    /** 0f at State 2 (Collapsed), 1f at State 3 (Peek) and State 4 (Expanded). */
    fun peekProgress(sheetFraction: Float): Float {
        if (peekFraction <= 0.001f) return 1f
        return (sheetFraction / peekFraction).coerceIn(0f, 1f)
    }

    /** 0f at State 2 & State 3, 1f at State 4 (Pinned top bar). */
    fun pinProgress(sheetFraction: Float): Float {
        val tail = (1f - peekFraction).coerceAtLeast(0.001f)
        return ((sheetFraction - peekFraction) / tail).coerceIn(0f, 1f)
    }

    fun sheetHeightForFraction(sheetFraction: Float): Dp =
        collapsedSheetHeight + sheetRange * sheetFraction.coerceIn(0f, 1f)

    // --- Shared Artwork geometry across all 4 states ---
    fun artworkX(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val expandedX = lerp(0.dp, pinnedArtworkX, pin)
        return lerp(miniArtworkX, expandedX, expansion)
    }

    fun artworkY(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val expandedY = lerp(0.dp, pinnedArtworkY, pin)
        return lerp(miniArtworkY, expandedY, expansion)
    }

    fun artworkWidth(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val expandedW = lerp(screenWidth, pinnedArtworkSize, pin)
        return lerp(miniArtworkSize, expandedW, expansion)
    }

    fun artworkHeight(expansion: Float, sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val heroH = lerp(fullArtworkHeight, peekArtworkHeight, peek)
        val expandedH = lerp(heroH, pinnedArtworkSize, pin)
        return lerp(miniArtworkSize, expandedH, expansion)
    }

    fun artworkCornerRadius(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val expandedCorner = lerp(0.dp, pinnedArtworkCorner, pin)
        return lerp(miniArtworkCorner, expandedCorner, expansion)
    }

    // --- Shared Metadata (Title + Artist) geometry across all 4 states ---
    fun textX(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val expandedX = lerp(20.dp, pinnedTextX, pin)
        return lerp(miniTextX, expandedX, expansion)
    }

    fun textY(expansion: Float, sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val heroY = lerp(fullMetadataY, peekMetadataY, peek)
        val expandedY = lerp(heroY, pinnedTextY, pin)
        return lerp(miniTextY, expandedY, expansion)
    }

    fun textWidth(expansion: Float, sheetFraction: Float): Dp {
        val pin = pinProgress(sheetFraction)
        val fullW = (screenWidth - 40.dp).coerceAtLeast(120.dp)
        val expandedW = lerp(fullW, pinnedTextWidth, pin)
        return lerp(miniTextWidth, expandedW, expansion)
    }

    /** Scale applied to 24.sp title text (crisp downscaling, zero relayout jitter). */
    fun titleScale(expansion: Float, sheetFraction: Float): Float {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val miniScale = 14.5f / 24f
        val fullScale = 1f
        val peekScale = 22f / 24f
        val pinnedScale = 15f / 24f
        val heroScale = lerp(fullScale, peekScale, peek)
        val expandedScale = lerp(heroScale, pinnedScale, pin)
        return lerp(miniScale, expandedScale, expansion)
    }

    /** Scale applied to 15.sp artist text. */
    fun artistScale(expansion: Float, sheetFraction: Float): Float {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val miniScale = 12f / 15f
        val fullScale = 1f
        val peekScale = 14f / 15f
        val pinnedScale = 12.5f / 15f
        val heroScale = lerp(fullScale, peekScale, peek)
        val expandedScale = lerp(heroScale, pinnedScale, pin)
        return lerp(miniScale, expandedScale, expansion)
    }

    // --- Shared Play/Pause Button geometry across all 4 states ---
    fun playButtonSize(expansion: Float, sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val heroSize = lerp(fullPlayButtonSize, peekPlayButtonSize, peek)
        val expandedSize = lerp(heroSize, pinnedPlayButtonSize, pin)
        return lerp(miniPlayButtonSize, expandedSize, expansion)
    }

    fun playButtonX(expansion: Float, sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val heroSize = lerp(fullPlayButtonSize, peekPlayButtonSize, peek)
        val heroCenterX = (screenWidth - heroSize) / 2f
        val expandedX = lerp(heroCenterX, pinnedPlayButtonX, pin)
        return lerp(miniPlayButtonX, expandedX, expansion)
    }

    fun playButtonY(expansion: Float, sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val heroY = lerp(fullTransportY, peekTransportY, peek)
        val expandedY = lerp(heroY, pinnedPlayButtonY, pin)
        return lerp(miniPlayButtonY, expandedY, expansion)
    }

    // --- Progress & Transport row vertical positions (States 2 -> 3 -> 4) ---
    fun progressY(sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val base = lerp(fullProgressY, peekProgressY, peek)
        return base - 24.dp * pin
    }

    fun transportY(sheetFraction: Float): Dp {
        val peek = peekProgress(sheetFraction)
        val pin = pinProgress(sheetFraction)
        val base = lerp(fullTransportY, peekTransportY, peek)
        return base - 24.dp * pin
    }
}

internal fun computeMobilePlayerLayoutMetrics(
    screenWidth: Dp,
    screenHeight: Dp,
    statusBarTop: Dp,
    navBarBottom: Dp,
    hasAlbum: Boolean,
    hasRemoteTarget: Boolean,
    showMiniCast: Boolean,
    showPinnedCast: Boolean,
): MobilePlayerLayoutMetrics {
    val safeHeight = screenHeight.coerceAtLeast(320.dp)
    val safeWidth = screenWidth.coerceAtLeast(240.dp)
    val compactness = ((760f - safeHeight.value) / 120f).coerceIn(0f, 1f)

    // State 1: Collapsed mini bar
    val miniBarHeight = MobileMiniPlayerChromeHeight
    val miniArtworkSize = 44.dp
    val miniArtworkX = 12.dp
    val miniArtworkY = (miniBarHeight - miniArtworkSize) / 2f
    val miniArtworkCorner = 8.dp
    val miniPlayButtonSize = 40.dp
    val miniPlayButtonX = safeWidth - 12.dp - miniPlayButtonSize
    val miniPlayButtonY = (miniBarHeight - miniPlayButtonSize) / 2f
    val miniCastButtonX = miniPlayButtonX - 48.dp
    val miniCastButtonY = miniPlayButtonY
    val miniTextX = 68.dp
    val miniTextY = (miniBarHeight - 36.dp) / 2f
    val miniTextWidth = if (showMiniCast) {
        (safeWidth - 176.dp).coerceAtLeast(96.dp)
    } else {
        (safeWidth - 128.dp).coerceAtLeast(96.dp)
    }

    // State 2: Full-screen artwork
    val topOverlayBarHeight = 44.dp
    val topOverlayBarY = statusBarTop + 6.dp
    val fullPlayButtonSize = lerp(64.dp, 54.dp, compactness)
    val peekPlayButtonSize = lerp(54.dp, 46.dp, compactness)
    val fullProgressHeight = lerp(58.dp, 50.dp, compactness)
    val peekProgressHeight = lerp(48.dp, 42.dp, compactness)
    val pillsRowHeight = lerp(38.dp, 34.dp, compactness)
    val fullSectionGap = lerp(12.dp, 6.dp, compactness)
    val peekSectionGap = lerp(8.dp, 4.dp, compactness)
    val collapsedSheetHeight = 56.dp + navBarBottom

    val fullMetadataHeight = 52.dp +
        (if (hasAlbum) 16.dp else 0.dp) +
        (if (hasRemoteTarget) 14.dp else 0.dp)
    val fullTransportY = (safeHeight - collapsedSheetHeight - fullSectionGap - fullPlayButtonSize)
        .coerceAtLeast(topOverlayBarY + topOverlayBarHeight + 160.dp)
    val fullProgressY = fullTransportY - fullSectionGap - fullProgressHeight
    val fullPillsY = fullProgressY - fullSectionGap - pillsRowHeight
    val fullMetadataY = (fullPillsY - fullSectionGap - fullMetadataHeight)
        .coerceAtLeast(topOverlayBarY + topOverlayBarHeight + 80.dp)
    val fullArtworkHeight = (fullMetadataY + fullMetadataHeight + 10.dp)
        .coerceAtLeast(topOverlayBarY + topOverlayBarHeight + 140.dp)

    // State 4: Pinned top bar + full Up Next sheet
    val pinnedBarContentHeight = 68.dp
    val pinnedBarBottom = statusBarTop + pinnedBarContentHeight
    val pinnedArtworkSize = 44.dp
    val pinnedArtworkX = 16.dp
    val pinnedArtworkY = statusBarTop + (pinnedBarContentHeight - pinnedArtworkSize) / 2f
    val pinnedArtworkCorner = 8.dp
    val pinnedPlayButtonSize = 40.dp
    val pinnedPlayButtonX = safeWidth - 16.dp - pinnedPlayButtonSize
    val pinnedPlayButtonY = statusBarTop + (pinnedBarContentHeight - pinnedPlayButtonSize) / 2f
    val pinnedCastButtonX = pinnedPlayButtonX - 46.dp
    val pinnedCastButtonY = statusBarTop + (pinnedBarContentHeight - 44.dp) / 2f
    val pinnedTextX = pinnedArtworkX + pinnedArtworkSize + 12.dp
    val pinnedTextY = statusBarTop + (pinnedBarContentHeight - 36.dp) / 2f
    val pinnedTextWidth = if (showPinnedCast) {
        (pinnedCastButtonX - pinnedTextX - 8.dp).coerceAtLeast(96.dp)
    } else {
        (pinnedPlayButtonX - pinnedTextX - 12.dp).coerceAtLeast(96.dp)
    }
    val expandedSheetHeight = (safeHeight - pinnedBarBottom)
        .coerceAtLeast(collapsedSheetHeight + 120.dp)

    // State 3: Peek Up Next (partial list below compact controls + compressed hero artwork)
    val minTopHeaderForPeek = topOverlayBarY + topOverlayBarHeight + 60.dp +
        46.dp + peekSectionGap + peekProgressHeight + peekSectionGap + peekPlayButtonSize + peekSectionGap
    val maxPeekSheetHeight = (safeHeight - minTopHeaderForPeek)
        .coerceAtLeast(collapsedSheetHeight + 110.dp)
        .coerceAtMost(expandedSheetHeight - 60.dp)
    val desiredPeekSheetHeight = safeHeight * 0.43f
    val peekSheetHeight = desiredPeekSheetHeight
        .coerceIn(
            minimumValue = (collapsedSheetHeight + 150.dp).coerceAtMost(maxPeekSheetHeight),
            maximumValue = maxPeekSheetHeight,
        )
    val peekTopAreaBottom = safeHeight - peekSheetHeight
    val peekMetadataHeight = 46.dp
    val peekTransportY = peekTopAreaBottom - peekSectionGap - peekPlayButtonSize
    val peekProgressY = peekTransportY - peekSectionGap - peekProgressHeight
    val peekMetadataY = (peekProgressY - peekSectionGap - peekMetadataHeight)
        .coerceAtLeast(topOverlayBarY + topOverlayBarHeight + 36.dp)
    val peekArtworkHeight = (peekMetadataY + peekMetadataHeight + 8.dp)
        .coerceAtLeast(topOverlayBarY + topOverlayBarHeight + 88.dp)

    val sheetRange = (expandedSheetHeight - collapsedSheetHeight).coerceAtLeast(1.dp)
    val peekFraction = ((peekSheetHeight - collapsedSheetHeight).value / sheetRange.value)
        .coerceIn(0.24f, 0.72f)

    return MobilePlayerLayoutMetrics(
        screenWidth = safeWidth,
        screenHeight = safeHeight,
        statusBarTop = statusBarTop,
        navBarBottom = navBarBottom,
        miniBarHeight = miniBarHeight,
        miniArtworkSize = miniArtworkSize,
        miniArtworkX = miniArtworkX,
        miniArtworkY = miniArtworkY,
        miniArtworkCorner = miniArtworkCorner,
        miniPlayButtonSize = miniPlayButtonSize,
        miniPlayButtonX = miniPlayButtonX,
        miniPlayButtonY = miniPlayButtonY,
        miniCastButtonX = miniCastButtonX,
        miniCastButtonY = miniCastButtonY,
        miniTextX = miniTextX,
        miniTextY = miniTextY,
        miniTextWidth = miniTextWidth,
        topOverlayBarY = topOverlayBarY,
        topOverlayBarHeight = topOverlayBarHeight,
        fullArtworkHeight = fullArtworkHeight,
        fullMetadataY = fullMetadataY,
        fullMetadataHeight = fullMetadataHeight,
        fullPillsY = fullPillsY,
        pillsRowHeight = pillsRowHeight,
        fullProgressY = fullProgressY,
        fullProgressHeight = fullProgressHeight,
        fullTransportY = fullTransportY,
        fullPlayButtonSize = fullPlayButtonSize,
        collapsedSheetHeight = collapsedSheetHeight,
        peekArtworkHeight = peekArtworkHeight,
        peekMetadataY = peekMetadataY,
        peekProgressY = peekProgressY,
        peekProgressHeight = peekProgressHeight,
        peekTransportY = peekTransportY,
        peekPlayButtonSize = peekPlayButtonSize,
        peekSheetHeight = peekSheetHeight,
        pinnedBarContentHeight = pinnedBarContentHeight,
        pinnedBarBottom = pinnedBarBottom,
        pinnedArtworkSize = pinnedArtworkSize,
        pinnedArtworkX = pinnedArtworkX,
        pinnedArtworkY = pinnedArtworkY,
        pinnedArtworkCorner = pinnedArtworkCorner,
        pinnedPlayButtonSize = pinnedPlayButtonSize,
        pinnedPlayButtonX = pinnedPlayButtonX,
        pinnedPlayButtonY = pinnedPlayButtonY,
        pinnedCastButtonX = pinnedCastButtonX,
        pinnedCastButtonY = pinnedCastButtonY,
        pinnedTextX = pinnedTextX,
        pinnedTextY = pinnedTextY,
        pinnedTextWidth = pinnedTextWidth,
        expandedSheetHeight = expandedSheetHeight,
        sheetRange = sheetRange,
        peekFraction = peekFraction,
    )
}

/**
 * Resolves which of the 3 Up Next queue stops ([MobilePlayerQueueStage.Collapsed],
 * [MobilePlayerQueueStage.Peek], or [MobilePlayerQueueStage.Expanded]) a vertical drag
 * or nested scroll gesture should settle onto.
 *
 * Negative [velocityYPxPerSec] means flinging upward (expanding the queue);
 * positive [velocityYPxPerSec] means flinging downward (collapsing the queue).
 *
 * A single swipe advances or retreats at most one stop, so the Peek (State 3) stop is
 * never skipped over even on a fast fling or a long drag.
 */
internal fun resolveMobileQueueSnapStage(
    currentFraction: Float,
    peekFraction: Float,
    velocityYPxPerSec: Float,
    startStage: MobilePlayerQueueStage? = null,
): MobilePlayerQueueStage {
    val fraction = currentFraction.coerceIn(0f, 1f)
    val peek = peekFraction.coerceIn(0.2f, 0.8f)

    val collapsedToPeekMid = peek * 0.5f
    val peekToExpandedMid = (peek + 1f) * 0.5f
    val nearestStage = when {
        fraction < collapsedToPeekMid -> MobilePlayerQueueStage.Collapsed
        fraction < peekToExpandedMid -> MobilePlayerQueueStage.Peek
        else -> MobilePlayerQueueStage.Expanded
    }
    val start = startStage ?: nearestStage

    val target = when {
        // Strong, deliberate fling commits to the end stop in that direction.
        velocityYPxPerSec < -1800f -> MobilePlayerQueueStage.Expanded
        velocityYPxPerSec > 1800f -> MobilePlayerQueueStage.Collapsed

        // Moderate upward fling advances one stop (or finishes to Expanded if already past Peek).
        velocityYPxPerSec < -260f -> when {
            fraction > peek + 0.10f -> MobilePlayerQueueStage.Expanded
            start == MobilePlayerQueueStage.Peek -> MobilePlayerQueueStage.Expanded
            else -> MobilePlayerQueueStage.Peek
        }

        // Moderate downward fling retreats one stop (or finishes to Collapsed if already below Peek).
        velocityYPxPerSec > 260f -> when {
            fraction < peek - 0.10f -> MobilePlayerQueueStage.Collapsed
            start == MobilePlayerQueueStage.Peek -> MobilePlayerQueueStage.Collapsed
            else -> MobilePlayerQueueStage.Peek
        }

        // Low-velocity release: settle to nearest anchor.
        else -> nearestStage
    }

    // Never let one swipe skip over the Peek (State 3) stop.
    return when (start) {
        MobilePlayerQueueStage.Collapsed ->
            if (target == MobilePlayerQueueStage.Expanded) MobilePlayerQueueStage.Peek else target
        MobilePlayerQueueStage.Expanded ->
            if (target == MobilePlayerQueueStage.Collapsed) MobilePlayerQueueStage.Peek else target
        MobilePlayerQueueStage.Peek -> target
    }
}
