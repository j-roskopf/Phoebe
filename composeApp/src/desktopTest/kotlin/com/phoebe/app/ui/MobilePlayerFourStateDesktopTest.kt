package com.phoebe.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.Track
import com.phoebe.app.feature.playback.MobilePlayer
import com.phoebe.app.feature.playback.MobilePlayerQueueStage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MobilePlayerFourStateDesktopTest {
    private fun sampleTracks(): List<Track> = listOf(
        Track(
            id = "track-1",
            title = "Moon Over Meridian",
            artist = "Luna North",
            album = "Moonlit Signals",
            durationMs = 272_000L,
            streamUrl = "https://example.invalid/1",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 1,
        ),
        Track(
            id = "track-2",
            title = "Burn, Burn, Burn",
            artist = "Zach Bryan",
            album = "Singles",
            durationMs = 269_000L,
            streamUrl = "https://example.invalid/2",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 2,
        ),
        Track(
            id = "track-3",
            title = "From God's Perspective",
            artist = "Bo Burnham",
            album = "what.",
            durationMs = 262_000L,
            streamUrl = "https://example.invalid/3",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 3,
        ),
        Track(
            id = "track-4",
            title = "The Great Divide",
            artist = "Noah Kahan",
            album = "Stick Season",
            durationMs = 318_000L,
            streamUrl = "https://example.invalid/4",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 4,
        ),
    )

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun state1CollapsedMiniBarSupportsExpandAndPlayPauseClicks() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()
        var expandClicks = 0
        var playClicks = 0

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 72.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = { playClicks++ },
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        onClick = { expandClicks++ },
                        expansionFraction = 0f,
                    )
                }
            }
        }

        onNodeWithContentDescription("Pause").performClick()
        onNodeWithContentDescription("Expand Now Playing").performClick()

        assertEquals(1, playClicks)
        assertEquals(1, expandClicks)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun state2FullArtworkTransitionsToState3PeekAndState4ExpandedViaHeaderClicks() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()
        var playClicks = 0
        var playedQueueIndex: Int? = null

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.All,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = { playClicks++ },
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = { playedQueueIndex = it },
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        // State 2: Full artwork with Pause centered below artwork, Up Next handle at bottom
        val state2PauseBounds = onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertTrue(state2PauseBounds.top > 500.dp, "Pause should sit in lower transport controls in State 2 ($state2PauseBounds)")
        onNodeWithText("Up Next").assertIsDisplayed().performClick()
        waitForIdle()

        // State 3: Peek Up Next shows partial queue and shifts transport controls upward
        val state3PauseBounds = onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertTrue(
            state3PauseBounds.top < state2PauseBounds.top - 80.dp,
            "Pause should glide upward in State 3 Peek ($state3PauseBounds vs $state2PauseBounds)",
        )
        onNodeWithText("Burn, Burn, Burn").assertIsDisplayed()

        // Tap Expand Up Next chevron -> State 4: Pinned top bar + full queue
        onNodeWithContentDescription("Expand Up Next").performClick()
        waitForIdle()

        val state4PauseBounds = onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertTrue(
            state4PauseBounds.top < 40.dp,
            "Pause should be pinned in the top bar in State 4 ($state4PauseBounds)",
        )
        assertTrue(
            state4PauseBounds.right > 340.dp,
            "Pause should be right-aligned in the top bar in State 4 ($state4PauseBounds)",
        )

        // Both pinned top bar Pause and queue row clicks work in State 4
        onNodeWithContentDescription("Pause").performClick()
        onNodeWithText("From God's Perspective").performClick()
        assertEquals(1, playClicks)
        assertEquals(1, playedQueueIndex)

        // Tapping the pinned top bar smoothly returns to State 2 (full artwork)
        onNodeWithContentDescription("Return to full artwork player").performClick()
        waitForIdle()

        val returnedPauseBounds = onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertTrue(
            returnedPauseBounds.top > 500.dp,
            "Tapping pinned top bar should return to State 2 ($returnedPauseBounds)",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun verticalSwipeGesturesNavigateAcrossQueueStagesAndForwardCollapseInState2() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()
        var outerDragDeltaTotal = 0f
        var outerDragEnded = false

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        onDrag = { outerDragDeltaTotal += it },
                        onDragEnd = { outerDragEnded = true },
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        // Swiping DOWN in State 2 routes to outer player collapse (State 2 -> State 1)
        onRoot().performTouchInput {
            swipeDown(startY = 220f, endY = 520f, durationMillis = 250)
        }
        waitForIdle()
        assertTrue(outerDragDeltaTotal > 100f, "Downward drag in State 2 should route to outer collapse")
        assertTrue(outerDragEnded, "Downward drag end should notify outer collapse")

        // Swiping UP in State 2 pulls up the Up Next sheet into State 3 (Peek)
        onRoot().performTouchInput {
            swipeUp(startY = 540f, endY = 300f, durationMillis = 300)
        }
        waitForIdle()
        onNodeWithText("Burn, Burn, Burn").assertIsDisplayed()

        // Swiping UP again on the Up Next list expands into State 4 (Pinned Top Bar)
        onNodeWithText("Burn, Burn, Burn").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 360f, durationMillis = 300)
        }
        waitForIdle()
        val pinnedPauseBounds = onNodeWithContentDescription("Pause").getBoundsInRoot()
        assertTrue(
            pinnedPauseBounds.top < 40.dp,
            "Scrolling up on the peeking Up Next list should pin Now Playing at the top ($pinnedPauseBounds)",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun verticalSwipeStartingOnProgressBarChangesStageWithoutSeeking() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()
        val seekHistory = mutableListOf<Long>()

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = { seekHistory += it },
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        onNodeWithContentDescription("Playback progress", substring = true).performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 220f, durationMillis = 300)
        }
        waitForIdle()

        assertTrue(seekHistory.isEmpty(), "Swiping up from the progress bar must not seek: $seekHistory")
        onNodeWithText("Burn, Burn, Burn").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fullScreenArtworkTapTogglesAspectFitAndLongPressFlipClearsChrome() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        // Visualizer pill shows its label
        onNodeWithText("Visualizer").assertIsDisplayed()

        // Full-bleed artwork starts at top-left edge (0, 0) and spans full screen width
        val artworkDesc = "Album artwork. Swipe left for next track, swipe right for previous track."
        val fullBleedBounds = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(fullBleedBounds.top < 2.dp, "Full-bleed artwork should start at top ($fullBleedBounds)")
        assertTrue(fullBleedBounds.right - fullBleedBounds.left > 400.dp, "Full-bleed artwork should span full width ($fullBleedBounds)")

        // Single tap toggles to aspect-fit inset between top bar and metadata
        onNodeWithContentDescription(artworkDesc).performClick()
        waitForIdle()
        val aspectFitBounds = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(aspectFitBounds.top > 45.dp, "Aspect-fit artwork should clear top overlay bar ($aspectFitBounds)")
        assertTrue(aspectFitBounds.left >= 14.dp, "Aspect-fit artwork should have horizontal inset ($aspectFitBounds)")

        // Tapping again returns to full-bleed
        onNodeWithContentDescription(artworkDesc).performClick()
        waitForIdle()
        val restoredBounds = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(restoredBounds.top < 2.dp, "Second tap should return artwork to full-bleed ($restoredBounds)")

        // Long pressing flips to info card cleanly below top bar and above metadata
        onNodeWithContentDescription(artworkDesc).performTouchInput { longClick() }
        waitForIdle()
        val collapseButtonBounds = onNodeWithContentDescription("Collapse player").getBoundsInRoot()
        val artistRowBounds = onNodeWithText("Artist").getBoundsInRoot()
        assertTrue(
            artistRowBounds.top > collapseButtonBounds.bottom,
            "Flipped card content ($artistRowBounds) should sit below top overlay bar ($collapseButtonBounds)",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun horizontalSwipeOnArtworkStillSkipsAfterAspectFitToggle() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()
        val skipped = mutableListOf<Int>()
        var trackIndex by mutableStateOf(0)

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks[trackIndex],
                        upNext = tracks.drop(trackIndex + 1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = trackIndex,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onSkipQueueBy = { delta ->
                            skipped += delta
                            trackIndex = (trackIndex + delta).coerceIn(0, tracks.lastIndex)
                        },
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        val artworkDesc = "Album artwork. Swipe left for next track, swipe right for previous track."
        onNodeWithContentDescription(artworkDesc).performTouchInput {
            swipeLeft()
        }
        waitForIdle()
        assertEquals(listOf(1), skipped, "Full-bleed artwork swipe should skip to next track")

        onNodeWithContentDescription(artworkDesc).performClick()
        waitForIdle()

        onNodeWithContentDescription(artworkDesc).performTouchInput {
            swipeLeft()
        }
        waitForIdle()
        assertEquals(listOf(1, 1), skipped, "Aspect-fit artwork swipe should skip to next track")
        val postSwipeBounds = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(postSwipeBounds.top > 45.dp, "Aspect-fit artwork should persist across a track swipe ($postSwipeBounds)")
        assertTrue(postSwipeBounds.left >= 14.dp, "Aspect-fit artwork should stay inset after a track swipe ($postSwipeBounds)")
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun state3PeekArtworkTapTogglesAspectFitAndBack() = runDesktopComposeUiTest(width = 412, height = 915) {
        val tracks = sampleTracks()

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 64_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Peek,
                    )
                }
            }
        }

        val artworkDesc = "Album artwork. Swipe left for next track, swipe right for previous track."
        val peekFullBleed = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(peekFullBleed.top < 2.dp, "State 3 artwork should start full-bleed at top ($peekFullBleed)")

        // Single tap in State 3 toggles to aspect-fit below the top overlay bar and above metadata
        onNodeWithContentDescription(artworkDesc).performClick()
        waitForIdle()
        val peekAspectFit = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(peekAspectFit.top > 45.dp, "State 3 aspect-fit should clear top overlay bar ($peekAspectFit)")
        assertTrue(peekAspectFit.left >= 14.dp, "State 3 aspect-fit should inset horizontally ($peekAspectFit)")

        // Second tap returns to State 3 full-bleed banner
        onNodeWithContentDescription(artworkDesc).performClick()
        waitForIdle()
        val peekRestored = onNodeWithContentDescription(artworkDesc).getBoundsInRoot()
        assertTrue(peekRestored.top < 2.dp, "Second tap in State 3 should restore full-bleed ($peekRestored)")
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun radioPlaybackHidesLyricsAndTabsPillsWhileKeepingVisualizerLabel() = runDesktopComposeUiTest(width = 412, height = 915) {
        val radioTrack = Track(
            id = "radio:station-1",
            title = "Everlong",
            artist = "Foo Fighters",
            album = "Rock FM",
            durationMs = 0L,
            streamUrl = "https://radio.invalid/stream",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 1,
        )

        setContent {
            PhoebeTheme {
                Box(Modifier.size(412.dp, 915.dp)) {
                    MobilePlayer(
                        track = radioTrack,
                        upNext = emptyList(),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        positionMs = 15_000L,
                        bufferedPositionMs = 0L,
                        currentIndex = 0,
                        showUltimateGuitarButton = true,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onShuffle = {},
                        onRepeat = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        onSwipeDismiss = {},
                        expansionFraction = 1f,
                        initialQueueStage = MobilePlayerQueueStage.Collapsed,
                    )
                }
            }
        }

        onAllNodesWithText("Lyrics").assertCountEquals(0)
        onAllNodesWithText("Tabs").assertCountEquals(0)
        onAllNodesWithContentDescription("Open Ultimate Guitar").assertCountEquals(0)
        onNodeWithText("EQ").assertIsDisplayed()
        onNodeWithText("Visualizer").assertIsDisplayed()
    }
}
