package com.phoebe.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.phoebe.app.domain.LyricsDocument
import com.phoebe.app.domain.LyricsLine
import com.phoebe.app.domain.LyricsLoadState
import com.phoebe.app.domain.LyricsSource
import com.phoebe.app.domain.NowPlayingVisualizerPreset
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.Track
import com.phoebe.app.feature.lyrics.LyricsRoute
import com.phoebe.app.feature.lyrics.LyricsRouteState
import com.phoebe.app.feature.playback.DesktopNowPlayingArtworkTag
import com.phoebe.app.feature.playback.DesktopNowPlayingLyricsPanelTag
import com.phoebe.app.feature.playback.DesktopNowPlayingQueuePanelTag
import com.phoebe.app.feature.playback.DesktopNowPlayingView
import com.phoebe.app.feature.playback.DesktopNowPlayingVisualizerFullscreenTag
import com.phoebe.app.feature.playback.DesktopTransport
import com.phoebe.app.feature.playback.ProjectMHostGate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopNowPlayingViewTest {
    private fun sampleTracks(): List<Track> = listOf(
        Track(
            id = "plex:track-1",
            title = "Moon Over Meridian",
            artist = "Luna North",
            album = "Moonlit Signals",
            durationMs = 272_000L,
            streamUrl = "https://example.invalid/1",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 1,
            audioCodec = "FLAC",
            bitrateKbps = 960,
        ),
        Track(
            id = "plex:track-2",
            title = "Glass Harbor",
            artist = "Silver Tide",
            album = "Harbor Lights",
            durationMs = 231_000L,
            streamUrl = "https://example.invalid/2",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 2,
        ),
        Track(
            id = "plex:track-3",
            title = "Quiet Meridian",
            artist = "Luna North",
            album = "Moonlit Signals",
            durationMs = 198_000L,
            streamUrl = "https://example.invalid/3",
            downloadUrl = "",
            thumbUrl = null,
            trackNumber = 3,
        ),
    )

    private fun sampleLyricsState(): LyricsLoadState = LyricsLoadState.Loaded(
        LyricsDocument(
            trackFingerprint = "plex:track-1",
            source = LyricsSource.Lrclib,
            synced = true,
            lines = listOf(
                LyricsLine(startMs = 0L, text = "First light across the meridian"),
                LyricsLine(startMs = 12_000L, text = "Quiet chords echo in the room"),
            ),
        ),
    )

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun clickingArtworkInBottomTransportOpensNowPlayingWhileAlbumOpensAlbum() = runDesktopComposeUiTest(width = 1280, height = 160) {
        val track = sampleTracks().first()
        var nowPlayingClicks = 0
        var albumOpened: Track? = null

        setContent {
            CompositionLocalProvider(
                LocalTrackNavigationActions provides TrackNavigationActions(
                    onOpenAlbumForTrack = {
                        albumOpened = it
                        true
                    },
                ),
            ) {
                PhoebeTheme {
                    Box(Modifier.size(1280.dp, 160.dp)) {
                        DesktopTransport(
                            track = track,
                            isPlaying = true,
                            positionMs = 45_000L,
                            bufferedPositionMs = 120_000L,
                            shuffle = false,
                            repeat = RepeatMode.Off,
                            volume = 0.7f,
                            compact = false,
                            upNextVisible = false,
                            upNextToggleEnabled = true,
                            onToggle = {},
                            onPrevious = {},
                            onNext = {},
                            onShuffle = {},
                            onRepeat = {},
                            onVolume = {},
                            onSeek = {},
                            onLyrics = {},
                            onToggleUpNext = {},
                            onCast = {},
                            onOpenNowPlaying = { nowPlayingClicks++ },
                        )
                    }
                }
            }
        }

        onNodeWithContentDescription("Open Now Playing").performClick()
        onNodeWithText("Moonlit Signals").performClick()

        assertEquals(1, nowPlayingClicks)
        assertEquals(track.id, albumOpened?.id)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun tabletPortraitHighlightsLargeArtworkAndTogglesCompanionPanel() = runDesktopComposeUiTest(width = 834, height = 1194) {
        val tracks = sampleTracks()
        val lyricsState = sampleLyricsState()

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.75f,
                        positionMs = 14_000L,
                        bufferedPositionMs = 120_000L,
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
                        lyricsContent = { mod ->
                            LyricsRoute(
                                state = LyricsRouteState(
                                    track = tracks.first(),
                                    currentTrackId = tracks.first().id,
                                    positionMs = 14_000L,
                                    loadState = lyricsState,
                                    embedded = true,
                                ),
                                onBack = null,
                                onRetry = {},
                                modifier = mod,
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val artworkBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(artworkBounds.width >= 820.dp, "Expected edge-to-edge portrait artwork, got ${artworkBounds.width}")
        assertTrue(artworkBounds.height >= 1180.dp, "Expected full-height portrait artwork, got ${artworkBounds.height}")

        // Open Up Next from bottom utility dock
        onNodeWithContentDescription("Show Up Next").performClick()
        waitForIdle()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()
        onNodeWithText("Glass Harbor").assertIsDisplayed()

        // Switch to Lyrics tab
        onNodeWithText("Lyrics").performClick()
        waitForIdle()
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertIsDisplayed()
        onNodeWithText("Quiet chords echo in the room").assertIsDisplayed()

        // Collapse companion panel returns to full-bleed edge-to-edge artwork
        onNodeWithContentDescription("Collapse companion panel").performClick()
        waitForIdle()
        val restoredBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(restoredBounds.width >= 820.dp)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun desktopLayoutExposesAllMobileParityControlsAndActions() = runDesktopComposeUiTest(width = 1440, height = 900) {
        val tracks = sampleTracks()
        var toggled = 0
        var nextClicks = 0
        var prevClicks = 0
        var shuffleClicks = 0
        var repeatClicks = 0
        var castClicks = 0
        var backClicks = 0
        var likeClicks = 0
        var guitarTrack: Track? = null
        var detailTrack: Track? = null
        var keepPlayingToggled: Boolean? = null
        var clearClicks = 0

        setContent {
            CompositionLocalProvider(
                LocalContinuousMotionEnabled provides false,
                LocalLikeActions provides LikeActions(
                    likesEnabled = true,
                    onToggleLiked = { likeClicks++ },
                ),
            ) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        keepPlayingEnabled = false,
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.8f,
                        positionMs = 64_000L,
                        bufferedPositionMs = 150_000L,
                        currentIndex = 0,
                        onToggle = { toggled++ },
                        onPrevious = { prevClicks++ },
                        onNext = { nextClicks++ },
                        onShuffle = { shuffleClicks++ },
                        onRepeat = { repeatClicks++ },
                        onVolume = {},
                        onKeepPlayingEnabled = { keepPlayingToggled = it },
                        onSeek = {},
                        onPlayQueue = {},
                        onClearQueue = { clearClicks++ },
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onOpenSongDetail = { detailTrack = it },
                        onCast = { castClicks++ },
                        onUltimateGuitar = { guitarTrack = it },
                        onBack = { backClicks++ },
                        lyricsContent = { mod ->
                            Box(mod) { Text("Embedded lyrics sample") }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val artworkBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(artworkBounds.width >= 960.dp, "Expected full-bleed desktop artwork stage, got ${artworkBounds.width}")
        assertTrue(artworkBounds.height >= 880.dp, "Expected full-height desktop artwork stage, got ${artworkBounds.height}")

        onNodeWithContentDescription("Pause").performClick()
        onNodeWithContentDescription("Next Track").performClick()
        onNodeWithContentDescription("Previous Track").performClick()
        onNodeWithContentDescription("Shuffle off").performClick()
        onNodeWithContentDescription("Repeat off").performClick()
        onNodeWithContentDescription("Cast").performClick()
        onNodeWithContentDescription("Add to Liked Songs").performClick()
        onNodeWithContentDescription("Open Ultimate Guitar").performClick()
        onNodeWithContentDescription("More options").performClick()
        onNodeWithContentDescription("Keep Playing").performClick()
        onNodeWithText("Clear").performClick()
        onNodeWithContentDescription("Collapse player").performClick()

        assertEquals(1, toggled)
        assertEquals(1, nextClicks)
        assertEquals(1, prevClicks)
        assertEquals(1, shuffleClicks)
        assertEquals(1, repeatClicks)
        assertEquals(1, castClicks)
        assertEquals(1, likeClicks)
        assertEquals(tracks.first().id, guitarTrack?.id)
        assertEquals(tracks.first().id, detailTrack?.id)
        assertEquals(true, keepPlayingToggled)
        assertEquals(1, clearClicks)
        assertEquals(1, backClicks)

        // Equalizer opens dialog
        onNodeWithContentDescription("Equalizer").performClick()
        waitForIdle()
        onNodeWithText("Graphic equalizer").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun widescreenDesktopShowsSimultaneousArtworkLyricsAndUpNextColumns() = runDesktopComposeUiTest(width = 1920, height = 1080) {
        val tracks = sampleTracks()
        val lyricsState = sampleLyricsState()

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme(useLightAppearance = true, designId = PhoebeDesignSystem.Porcelain.id) {
                    DesktopNowPlayingView(
                        track = tracks.first(),
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.All,
                        volume = 0.65f,
                        positionMs = 15_000L,
                        bufferedPositionMs = 180_000L,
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
                        lyricsContent = { mod ->
                            LyricsRoute(
                                state = LyricsRouteState(
                                    track = tracks.first(),
                                    currentTrackId = tracks.first().id,
                                    positionMs = 15_000L,
                                    loadState = lyricsState,
                                    embedded = true,
                                ),
                                onBack = null,
                                onRetry = {},
                                modifier = mod,
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        val artworkBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(artworkBounds.width >= 1000.dp, "Expected full-bleed widescreen artwork stage, got ${artworkBounds.width}")
        assertTrue(artworkBounds.height >= 1060.dp, "Expected full-height widescreen artwork stage, got ${artworkBounds.height}")
        onNodeWithTag(DesktopNowPlayingLyricsPanelTag).assertIsDisplayed()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()
        onNodeWithText("Quiet chords echo in the room").assertIsDisplayed()
        onNodeWithText("Glass Harbor").assertIsDisplayed()

        // Independently hide Lyrics column while keeping Up Next visible and expanding artwork
        onNodeWithContentDescription("Hide Lyrics column").performClick()
        waitForIdle()
        onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertIsDisplayed()
        onNodeWithContentDescription("Show Lyrics column").assertIsDisplayed()
        val expandedArtworkBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(
            expandedArtworkBounds.width > artworkBounds.width + 250.dp,
            "Expected artwork to expand into freed Lyrics space (${expandedArtworkBounds.width} vs ${artworkBounds.width})",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun emptyStateOffersReturnToLibrary() = runDesktopComposeUiTest(width = 1280, height = 800) {
        var backClicks = 0

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme(useLightAppearance = false, designId = PhoebeDesignSystem.Nocturne.id) {
                    DesktopNowPlayingView(
                        track = null,
                        upNext = emptyList(),
                        isPlaying = false,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.5f,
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
                        onBack = { backClicks++ },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        onNodeWithText("Nothing playing").assertIsDisplayed()
        onNodeWithText("Browse Library").performClick()
        assertEquals(1, backClicks)
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fitModeFlipInfoAndQualityBadgeDoNotOverlapTitleOrPlayButton() = runDesktopComposeUiTest(width = 1180, height = 820) {
        val tracks = sampleTracks()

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
                        positionMs = 64_000L,
                        bufferedPositionMs = 150_000L,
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
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Collapse companion panel into full cinema mode (matches tablet screenshot)
        onNodeWithContentDescription("Hide companion panel").performClick()
        waitForIdle()

        val titleBounds = onNodeWithText("Moon Over Meridian").getBoundsInRoot()
        val qualityBounds = onNodeWithText("CD QUALITY").getBoundsInRoot()
        assertTrue(
            qualityBounds.bottom <= 72.dp,
            "Expected quality badge anchored in top chrome, got bottom=${qualityBounds.bottom}",
        )

        // Tap upper artwork to toggle Fit mode: artwork bottom must stay strictly above title
        onNodeWithTag(DesktopNowPlayingArtworkTag).performTouchInput {
            click(center.copy(y = height * 0.25f))
        }
        waitForIdle()
        val fitBounds = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        assertTrue(
            fitBounds.bottom <= titleBounds.top - 10.dp,
            "Expected Fit artwork bottom (${fitBounds.bottom}) strictly above title top (${titleBounds.top})",
        )

        // Tap again to return to full-bleed, then long-press to flip to track metadata
        onNodeWithTag(DesktopNowPlayingArtworkTag).performClick()
        waitForIdle()
        onNodeWithTag(DesktopNowPlayingArtworkTag).performTouchInput {
            longClick(center.copy(y = height * 0.25f))
        }
        waitForIdle()
        val tapHintBounds = onNodeWithText("Tap to show artwork").getBoundsInRoot()
        assertTrue(
            tapHintBounds.bottom <= titleBounds.top,
            "Expected flipped info card bottom (${tapHintBounds.bottom}) above title top (${titleBounds.top})",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fitModePersistsAcrossTrackChanges() = runDesktopComposeUiTest(width = 1180, height = 820) {
        val tracks = sampleTracks()
        var currentTrack by mutableStateOf(tracks[0])

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = currentTrack,
                        upNext = tracks.drop(1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.7f,
                        positionMs = 15_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = 0,
                        onToggle = {},
                        onPrevious = {},
                        onNext = { currentTrack = tracks[1] },
                        onShuffle = {},
                        onRepeat = {},
                        onVolume = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        onNodeWithContentDescription("Hide companion panel").performClick()
        waitForIdle()

        // Toggle Fit mode on track 1
        onNodeWithTag(DesktopNowPlayingArtworkTag).performTouchInput {
            click(center.copy(y = height * 0.25f))
        }
        waitForIdle()
        val fitBoundsTrack1 = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        val titleBoundsTrack1 = onNodeWithText(tracks[0].title).getBoundsInRoot()
        assertTrue(fitBoundsTrack1.bottom <= titleBoundsTrack1.top - 10.dp)

        // Advance to track 2 and confirm Fit mode stays active
        onNodeWithContentDescription("Next Track").performClick()
        waitForIdle()
        val fitBoundsTrack2 = onNodeWithTag(DesktopNowPlayingArtworkTag).getBoundsInRoot()
        val titleBoundsTrack2 = onNodeWithText(tracks[1].title).getBoundsInRoot()
        assertTrue(
            fitBoundsTrack2.bottom <= titleBoundsTrack2.top - 10.dp,
            "Expected Fit mode to persist on next track (bottom=${fitBoundsTrack2.bottom}, titleTop=${titleBoundsTrack2.top})",
        )
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun swipingArtworkInFitModeAdvancesToNextTrackUsingFitViewportWidth() = runDesktopComposeUiTest(width = 1180, height = 820) {
        val tracks = sampleTracks()
        var currentIndex by mutableStateOf(0)

        setContent {
            CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                PhoebeTheme {
                    DesktopNowPlayingView(
                        track = tracks[currentIndex],
                        previousTrack = tracks.getOrNull(currentIndex - 1),
                        upNext = tracks.drop(currentIndex + 1),
                        isPlaying = true,
                        shuffle = false,
                        repeat = RepeatMode.Off,
                        volume = 0.7f,
                        positionMs = 15_000L,
                        bufferedPositionMs = 120_000L,
                        currentIndex = currentIndex,
                        onToggle = {},
                        onPrevious = {},
                        onNext = {},
                        onSkipQueueBy = { delta ->
                            currentIndex = (currentIndex + delta).coerceIn(0, tracks.lastIndex)
                        },
                        onShuffle = {},
                        onRepeat = {},
                        onVolume = {},
                        onSeek = {},
                        onPlayQueue = {},
                        onMoveUpNext = { _, _ -> },
                        onRemoveUpNext = {},
                        onBack = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        onNodeWithContentDescription("Hide companion panel").performClick()
        waitForIdle()

        // Toggle into Fit mode
        onNodeWithTag(DesktopNowPlayingArtworkTag).performTouchInput {
            click(center.copy(y = height * 0.25f))
        }
        waitForIdle()

        // Swipe left inside the Fit square artwork to skip to track 2
        onNodeWithTag(DesktopNowPlayingArtworkTag).performTouchInput {
            swipeLeft(startX = width * 0.8f, endX = width * 0.1f)
        }
        waitForIdle()

        assertEquals(1, currentIndex)
        onNodeWithText(tracks[1].title).assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun volumeSliderStartsCollapsedInDockAndExpandsAboveIt() = runDesktopComposeUiTest(width = 1280, height = 800) {
        val tracks = sampleTracks()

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
                        positionMs = 15_000L,
                        bufferedPositionMs = 120_000L,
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
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        // Collapsed by default: dock pill only, no slider.
        val pillBounds = onNodeWithContentDescription("Show volume slider")
            .assertIsDisplayed()
            .getBoundsInRoot()
        onNodeWithContentDescription("Volume").assertDoesNotExist()

        onNodeWithContentDescription("Show volume slider").performClick()
        waitForIdle()
        val sliderBounds = onNodeWithContentDescription("Volume")
            .assertIsDisplayed()
            .getBoundsInRoot()
        assertTrue(
            sliderBounds.bottom <= pillBounds.top,
            "Expected the slider ($sliderBounds) to open above the dock pill ($pillBounds)",
        )

        onNodeWithContentDescription("Hide volume slider").performClick()
        waitForIdle()
        onNodeWithContentDescription("Volume").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fullscreenButtonBesideCinemaPanelEntersVisualizerFullscreenAndRestoresUi() =
        runDesktopComposeUiTest(width = 1440, height = 900) {
            val tracks = sampleTracks()
            val visualizerPreset = NowPlayingVisualizerPreset.Pinned(
                packId = "bundled",
                presetId = "phoebe-pulse",
                displayName = "Pulse",
            )

            // The offscreen test scene has no Swing interop container for the native GL host;
            // the visualizer still falls back to artwork while exercising the full-screen chrome.
            ProjectMHostGate.markFailed()
            try {
                setContent {
                    CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                        PhoebeTheme {
                            DesktopNowPlayingView(
                                track = tracks.first(),
                                upNext = tracks.drop(1),
                                isPlaying = true,
                                visualizerPreset = visualizerPreset,
                                visualizerFullscreenAvailable = true,
                                shuffle = false,
                                repeat = RepeatMode.Off,
                                volume = 0.7f,
                                positionMs = 15_000L,
                                bufferedPositionMs = 120_000L,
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
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                val panelBounds = onNodeWithContentDescription("Hide companion panel").getBoundsInRoot()
                val fullscreenButton = onNodeWithContentDescription("Open visualizer full screen")
                    .assertIsDisplayed()
                val fullscreenBounds = fullscreenButton.getBoundsInRoot()
                assertTrue(
                    fullscreenBounds.left >= panelBounds.right,
                    "Expected full screen button to the right of Cinema/Panel " +
                        "(${fullscreenBounds.left} vs ${panelBounds.right})",
                )
                onNodeWithText("Full Screen").assertIsDisplayed()

                fullscreenButton.performClick()
                waitForIdle()

                onNodeWithTag(DesktopNowPlayingVisualizerFullscreenTag).assertIsDisplayed()
                onNodeWithContentDescription("Close full screen visualizer").assertIsDisplayed()
                onNodeWithContentDescription("Collapse player").assertDoesNotExist()
                onNodeWithContentDescription("Pause").assertDoesNotExist()
                onNodeWithText(tracks.first().title).assertDoesNotExist()
                onNodeWithTag(DesktopNowPlayingQueuePanelTag).assertDoesNotExist()

                onNodeWithContentDescription("Close full screen visualizer").performClick()
                waitForIdle()

                onNodeWithTag(DesktopNowPlayingVisualizerFullscreenTag).assertDoesNotExist()
                onNodeWithContentDescription("Collapse player").assertIsDisplayed()
                onNodeWithContentDescription("Pause").assertIsDisplayed()
                onNodeWithContentDescription("Hide companion panel").assertIsDisplayed()
            } finally {
                ProjectMHostGate.reset()
            }
        }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fullscreenButtonIsHiddenForArtworkPreset() =
        runDesktopComposeUiTest(width = 1440, height = 900) {
            val tracks = sampleTracks()

            setContent {
                CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                    PhoebeTheme {
                        DesktopNowPlayingView(
                            track = tracks.first(),
                            upNext = tracks.drop(1),
                            isPlaying = true,
                            visualizerPreset = NowPlayingVisualizerPreset.Artwork,
                            shuffle = false,
                            repeat = RepeatMode.Off,
                            volume = 0.7f,
                            positionMs = 15_000L,
                            bufferedPositionMs = 120_000L,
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            onNodeWithContentDescription("Hide companion panel").assertIsDisplayed()
            onNodeWithContentDescription("Open visualizer full screen").assertDoesNotExist()
        }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun fullscreenButtonIsHiddenWhenVisualizerHostHasFailed() =
        runDesktopComposeUiTest(width = 1440, height = 900) {
            val tracks = sampleTracks()
            ProjectMHostGate.markFailed()
            try {
                setContent {
                    CompositionLocalProvider(LocalContinuousMotionEnabled provides false) {
                        PhoebeTheme {
                            DesktopNowPlayingView(
                                track = tracks.first(),
                                upNext = tracks.drop(1),
                                isPlaying = true,
                                visualizerPreset = NowPlayingVisualizerPreset.Pinned(
                                    packId = "bundled",
                                    presetId = "phoebe-pulse",
                                    displayName = "Pulse",
                                ),
                                shuffle = false,
                                repeat = RepeatMode.Off,
                                volume = 0.7f,
                                positionMs = 15_000L,
                                bufferedPositionMs = 120_000L,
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
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                onNodeWithContentDescription("Hide companion panel").assertIsDisplayed()
                onNodeWithContentDescription("Open visualizer full screen").assertDoesNotExist()
            } finally {
                ProjectMHostGate.reset()
            }
        }
}
