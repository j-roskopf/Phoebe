package com.phoebe.app.feature.playback

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopNowPlayingLayoutTest {
    @Test
    fun tabletPortraitUsesFullScreenEdgeToEdgeArtworkStage() {
        val spec = computeDesktopNowPlayingLayoutSpec(
            width = 834.dp,
            height = 1194.dp,
        )

        assertEquals(DesktopNowPlayingLayoutMode.TabletPortrait, spec.mode)
        assertFalse(spec.dualCompanionRails)
        assertEquals(834.dp, spec.artworkStageWidth)
        assertEquals(1194.dp, spec.artworkStageHeight)
        assertTrue(spec.portraitCompactArtworkSize >= 104.dp)
    }

    @Test
    fun tabletLandscapeUsesFullHeightHeroStageBesideSingleCompanionRail() {
        val spec = computeDesktopNowPlayingLayoutSpec(
            width = 1024.dp,
            height = 768.dp,
            showQueueRail = true,
        )

        assertEquals(DesktopNowPlayingLayoutMode.TabletLandscape, spec.mode)
        assertFalse(spec.dualCompanionRails)
        assertTrue(spec.showQueueRail)
        assertTrue(spec.queueRailWidth in 300.dp..372.dp)
        assertEquals(768.dp, spec.artworkStageHeight)
        assertTrue(spec.artworkStageWidth >= 640.dp, "Expected wide full-bleed hero stage, got ${spec.artworkStageWidth}")
    }

    @Test
    fun standardDesktopExpandsHeroStageToFullViewportInCinemaMode() {
        val withRail = computeDesktopNowPlayingLayoutSpec(
            width = 1440.dp,
            height = 900.dp,
            showQueueRail = true,
        )
        val cinemaMode = computeDesktopNowPlayingLayoutSpec(
            width = 1440.dp,
            height = 900.dp,
            showQueueRail = false,
        )

        assertEquals(DesktopNowPlayingLayoutMode.Desktop, withRail.mode)
        assertTrue(withRail.artworkStageWidth >= 1000.dp)
        assertEquals(1440.dp, cinemaMode.artworkStageWidth)
        assertEquals(900.dp, cinemaMode.artworkStageHeight)
        assertFalse(cinemaMode.showQueueRail)
    }

    @Test
    fun widescreenDesktopShowsSimultaneousLyricsAndQueueRailsBesideFullBleedArtwork() {
        val spec = computeDesktopNowPlayingLayoutSpec(
            width = 1920.dp,
            height = 1080.dp,
            showQueueRail = true,
            showLyricsRail = true,
            hasLyrics = true,
        )

        assertEquals(DesktopNowPlayingLayoutMode.WidescreenDesktop, spec.mode)
        assertTrue(spec.dualCompanionRails)
        assertTrue(spec.showLyricsRail)
        assertTrue(spec.showQueueRail)
        assertTrue(spec.lyricsRailWidth >= 330.dp)
        assertTrue(spec.queueRailWidth >= 320.dp)
        assertTrue(spec.artworkStageWidth >= 1000.dp, "Expected commanding widescreen hero stage, got ${spec.artworkStageWidth}")
        assertEquals(1080.dp, spec.artworkStageHeight)
    }

    @Test
    fun widescreenDesktopHidesLyricsRailForRadioStreams() {
        val spec = computeDesktopNowPlayingLayoutSpec(
            width = 1920.dp,
            height = 1080.dp,
            showQueueRail = true,
            showLyricsRail = true,
            hasLyrics = false,
        )

        assertEquals(DesktopNowPlayingLayoutMode.WidescreenDesktop, spec.mode)
        assertFalse(spec.showLyricsRail)
        assertEquals(0.dp, spec.lyricsRailWidth)
        assertTrue(spec.showQueueRail)
        assertTrue(spec.artworkStageWidth >= 1500.dp)
    }
}
