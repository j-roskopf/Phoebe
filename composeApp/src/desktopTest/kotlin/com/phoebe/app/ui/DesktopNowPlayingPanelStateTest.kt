package com.phoebe.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.Track
import com.phoebe.app.feature.playback.DesktopNowPlayingCompanionTab
import com.phoebe.app.feature.playback.DesktopNowPlayingLyricsPanelTag
import com.phoebe.app.feature.playback.DesktopNowPlayingPanelState
import com.phoebe.app.feature.playback.DesktopNowPlayingQueuePanelTag
import com.phoebe.app.feature.playback.DesktopNowPlayingView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesktopNowPlayingPanelStateTest {
    private fun track(id: String, title: String): Track = Track(
        id = id,
        title = title,
        artist = "Test Artist",
        album = "Test Album",
        durationMs = 180_000L,
        streamUrl = "https://example.invalid/$id",
        downloadUrl = "",
        thumbUrl = null,
        trackNumber = 1,
    )

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun rememberedPanelStateSeedsRails() = runDesktopComposeUiTest(width = 1920, height = 1080) {
        val tracks = listOf(track("plex:one", "First"), track("plex:two", "Second"))
        val remembered = DesktopNowPlayingPanelState(
            companionTab = DesktopNowPlayingCompanionTab.Lyrics,
            companionRailVisible = true,
            lyricsVisible = false,
            queueVisible = true,
        )

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.7f,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onVolume = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        panelState = remembered,
                        lyricsContent = { mod -> Box(mod) { Text("Embedded lyrics") } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // The Lyrics rail was last closed, so it must stay closed while Up Next remains.
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertDoesNotExist()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun togglingRailsReportsTheUpdatedPanelState() = runDesktopComposeUiTest(width = 1920, height = 1080) {
        val tracks = listOf(track("plex:one", "First"), track("plex:two", "Second"))
        var panelState by mutableStateOf(DesktopNowPlayingPanelState())

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.7f,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onVolume = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        panelState = panelState,
                        onPanelStateChange = { panelState = it },
                        lyricsContent = { mod -> Box(mod) { Text("Embedded lyrics") } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertIsDisplayed()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()

        onNodeWithContentDescription("Hide Lyrics column").performClick()
        waitForIdle()
        assertFalse(panelState.lyricsVisible)
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertDoesNotExist()

        onNodeWithContentDescription("Hide Up Next column").performClick()
        waitForIdle()
        assertFalse(panelState.queueVisible)
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertDoesNotExist()
        assertFalse(panelState.lyricsVisible)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun radioFallbackDoesNotOverwriteRememberedCompanionTab() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val regularTrack = track("plex:one", "First")
        val radioTrack = track("radio:station", "Radio")
        val remembered = DesktopNowPlayingPanelState(
            companionTab = DesktopNowPlayingCompanionTab.Lyrics,
            companionRailVisible = true,
        )
        var currentTrack by mutableStateOf(radioTrack)
        var panelState by mutableStateOf(remembered)
        var changeCount = 0

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = currentTrack,
                        upNext = listOf(regularTrack),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.7f,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onVolume = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        panelState = panelState,
                        onPanelStateChange = {
                            changeCount++
                            panelState = it
                        },
                        lyricsContent = { mod -> Box(mod) { Text("Embedded lyrics") } },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Radio cannot show lyrics, so it falls back to Up Next without changing the saved tab.
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertDoesNotExist()
        assertEquals(0, changeCount)
        assertEquals(DesktopNowPlayingCompanionTab.Lyrics, panelState.companionTab)

        // Regular playback restores the remembered Lyrics tab.
        currentTrack = regularTrack
        waitForIdle()
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertIsDisplayed()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertDoesNotExist()
        assertEquals(0, changeCount)
    }
}
