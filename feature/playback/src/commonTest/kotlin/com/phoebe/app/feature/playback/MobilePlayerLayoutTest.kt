package com.phoebe.app.feature.playback

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MobilePlayerLayoutTest {
    @Test
    fun standardPhoneLayoutKeepsAllFourStatesNonOverlapping() {
        val metrics = computeMobilePlayerLayoutMetrics(
            screenWidth = 412.dp,
            screenHeight = 915.dp,
            statusBarTop = 36.dp,
            navBarBottom = 24.dp,
            hasAlbum = true,
            hasRemoteTarget = false,
            showMiniCast = false,
            showPinnedCast = true,
        )

        // State 1: Collapsed mini bar
        assertEquals(72.dp, metrics.miniBarHeight)
        assertEquals(44.dp, metrics.artworkWidth(0f, 0f))
        assertEquals(44.dp, metrics.artworkHeight(0f, 0f))
        assertEquals(8.dp, metrics.artworkCornerRadius(0f, 0f))

        // State 2: Full-screen artwork with metadata, action pills, scrubber, transport, bottom handle
        assertEquals(412.dp, metrics.artworkWidth(1f, 0f))
        assertEquals(0.dp, metrics.artworkX(1f, 0f))
        assertEquals(0.dp, metrics.artworkY(1f, 0f))
        assertEquals(0.dp, metrics.artworkCornerRadius(1f, 0f))
        assertTrue(metrics.fullArtworkHeight > metrics.screenHeight * 0.55f, "Expected full-bleed hero artwork")
        assertTrue(metrics.fullMetadataY > metrics.topOverlayBarY + metrics.topOverlayBarHeight)
        assertTrue(metrics.fullPillsY > metrics.fullMetadataY + metrics.fullMetadataHeight)
        assertTrue(metrics.fullProgressY > metrics.fullPillsY + metrics.pillsRowHeight)
        assertTrue(metrics.fullTransportY > metrics.fullProgressY + metrics.fullProgressHeight)
        assertTrue(
            metrics.fullTransportY + metrics.fullPlayButtonSize < metrics.screenHeight - metrics.collapsedSheetHeight,
            "Transport controls should clear the bottom Up Next handle",
        )

        // State 3: Peek Up Next with compressed hero artwork + compact controls above partial list
        val peek = metrics.peekFraction
        assertTrue(peek in 0.25f..0.7f)
        assertEquals(1f, metrics.peekProgress(peek), 0.001f)
        assertEquals(0f, metrics.pinProgress(peek), 0.001f)
        assertEquals(412.dp, metrics.artworkWidth(1f, peek))
        assertTrue(metrics.peekArtworkHeight < metrics.fullArtworkHeight)
        assertTrue(metrics.peekSheetHeight > metrics.collapsedSheetHeight + 140.dp)
        assertTrue(
            metrics.peekTransportY + metrics.peekPlayButtonSize < metrics.screenHeight - metrics.peekSheetHeight,
            "Peek transport controls should stay above the peeking Up Next sheet",
        )

        // State 4: Pinned top bar + full-height scrollable queue
        assertEquals(1f, metrics.pinProgress(1f), 0.001f)
        assertEquals(44.dp, metrics.artworkWidth(1f, 1f))
        assertEquals(44.dp, metrics.artworkHeight(1f, 1f))
        assertEquals(8.dp, metrics.artworkCornerRadius(1f, 1f))
        assertEquals(metrics.pinnedArtworkX, metrics.artworkX(1f, 1f))
        assertEquals(metrics.pinnedArtworkY, metrics.artworkY(1f, 1f))
        assertEquals(metrics.pinnedPlayButtonX, metrics.playButtonX(1f, 1f))
        assertEquals(metrics.pinnedPlayButtonY, metrics.playButtonY(1f, 1f))
        assertEquals(metrics.pinnedPlayButtonSize, metrics.playButtonSize(1f, 1f))
        assertEquals(metrics.screenHeight - metrics.pinnedBarBottom, metrics.expandedSheetHeight)
    }

    @Test
    fun compactPhoneScreenFitsAllFourStatesWithoutOverlap() {
        val metrics = computeMobilePlayerLayoutMetrics(
            screenWidth = 360.dp,
            screenHeight = 640.dp,
            statusBarTop = 24.dp,
            navBarBottom = 0.dp,
            hasAlbum = true,
            hasRemoteTarget = true,
            showMiniCast = true,
            showPinnedCast = true,
        )

        assertTrue(metrics.fullArtworkHeight >= metrics.topOverlayBarY + metrics.topOverlayBarHeight + 140.dp)
        assertTrue(metrics.peekArtworkHeight >= metrics.topOverlayBarY + metrics.topOverlayBarHeight + 88.dp)
        assertTrue(metrics.peekSheetHeight >= metrics.collapsedSheetHeight + 110.dp)
        assertTrue(metrics.expandedSheetHeight > metrics.peekSheetHeight)
        assertTrue(metrics.pinnedTextWidth >= 96.dp)
        assertTrue(metrics.miniTextWidth >= 96.dp)
    }

    @Test
    fun snapStageResolutionHandlesFlingsAndSlowReleasesAcrossThreeStops() {
        val peek = 0.42f

        // Fast upward fling from Collapsed still stops at Peek (State 3)
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.10f,
                peekFraction = peek,
                velocityYPxPerSec = -2200f,
                startStage = MobilePlayerQueueStage.Collapsed,
            ),
        )

        // Long slow drag past Peek from Collapsed also settles on Peek
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.85f,
                peekFraction = peek,
                velocityYPxPerSec = 0f,
                startStage = MobilePlayerQueueStage.Collapsed,
            ),
        )

        // Fast upward fling from Peek advances to Expanded
        assertEquals(
            MobilePlayerQueueStage.Expanded,
            resolveMobileQueueSnapStage(
                currentFraction = peek,
                peekFraction = peek,
                velocityYPxPerSec = -2200f,
                startStage = MobilePlayerQueueStage.Peek,
            ),
        )

        // Moderate upward fling from Collapsed lands cleanly on Peek
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.15f,
                peekFraction = peek,
                velocityYPxPerSec = -650f,
                startStage = MobilePlayerQueueStage.Collapsed,
            ),
        )

        // Moderate upward fling from Peek advances to Expanded
        assertEquals(
            MobilePlayerQueueStage.Expanded,
            resolveMobileQueueSnapStage(
                currentFraction = peek,
                peekFraction = peek,
                velocityYPxPerSec = -650f,
                startStage = MobilePlayerQueueStage.Peek,
            ),
        )

        // Fast downward fling from Expanded still stops at Peek (State 3)
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.90f,
                peekFraction = peek,
                velocityYPxPerSec = 2200f,
                startStage = MobilePlayerQueueStage.Expanded,
            ),
        )

        // Long slow drag below Peek from Expanded also settles on Peek
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.15f,
                peekFraction = peek,
                velocityYPxPerSec = 0f,
                startStage = MobilePlayerQueueStage.Expanded,
            ),
        )

        // Fast downward fling from Peek collapses to Collapsed
        assertEquals(
            MobilePlayerQueueStage.Collapsed,
            resolveMobileQueueSnapStage(
                currentFraction = peek,
                peekFraction = peek,
                velocityYPxPerSec = 2200f,
                startStage = MobilePlayerQueueStage.Peek,
            ),
        )

        // Moderate downward fling from Expanded lands on Peek
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(
                currentFraction = 0.85f,
                peekFraction = peek,
                velocityYPxPerSec = 650f,
                startStage = MobilePlayerQueueStage.Expanded,
            ),
        )

        // Moderate downward fling from Peek returns to Collapsed
        assertEquals(
            MobilePlayerQueueStage.Collapsed,
            resolveMobileQueueSnapStage(
                currentFraction = peek,
                peekFraction = peek,
                velocityYPxPerSec = 650f,
                startStage = MobilePlayerQueueStage.Peek,
            ),
        )

        // Low-velocity releases settle to nearest anchor
        assertEquals(
            MobilePlayerQueueStage.Collapsed,
            resolveMobileQueueSnapStage(0.18f, peek, 0f),
        )
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(0.35f, peek, 0f),
        )
        assertEquals(
            MobilePlayerQueueStage.Peek,
            resolveMobileQueueSnapStage(0.60f, peek, 0f),
        )
        assertEquals(
            MobilePlayerQueueStage.Expanded,
            resolveMobileQueueSnapStage(0.75f, peek, 0f),
        )
    }
}
