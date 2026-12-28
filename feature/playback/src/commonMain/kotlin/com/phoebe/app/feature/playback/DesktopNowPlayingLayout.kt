package com.phoebe.app.feature.playback

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Form-factor classification for the tablet and desktop full-bleed Now Playing view.
 */
enum class DesktopNowPlayingLayoutMode {
    TabletPortrait,
    TabletLandscape,
    Desktop,
    WidescreenDesktop,
}

/**
 * Presentation mode for the primary hero artwork stage:
 * - [FullBleedCinema]: Artwork fills the entire hero stage edge-to-edge and melts smoothly into
 *   the lower atmospheric control deck (inspired by full-bleed iPad/TV now-playing canvases).
 * - [SplitPortraitHeader]: Compact rounded artwork beside metadata while the bottom Up Next /
 *   Lyrics companion sheet is expanded in Tablet Portrait.
 */
enum class DesktopNowPlayingHeroStyle {
    FullBleedCinema,
    SplitPortraitHeader,
}

/**
 * Companion tab shown in single-rail modes (TabletPortrait, TabletLandscape, Desktop).
 */
enum class DesktopNowPlayingCompanionTab {
    UpNext,
    Lyrics,
}

/**
 * User's last companion-panel selection, persisted across launches.
 *
 * Widescreen desktop shows the Lyrics and Up Next rails independently, while the narrower
 * modes share a single rail driven by [companionTab] and [companionRailVisible].
 */
@Immutable
data class DesktopNowPlayingPanelState(
    val companionTab: DesktopNowPlayingCompanionTab = DesktopNowPlayingCompanionTab.UpNext,
    val companionRailVisible: Boolean = true,
    val lyricsVisible: Boolean = true,
    val queueVisible: Boolean = true,
)

internal val DesktopNowPlayingWidescreenBreakpoint = 1520.dp
internal val DesktopNowPlayingDesktopBreakpoint = 1200.dp

@Immutable
internal data class DesktopNowPlayingLayoutSpec(
    val mode: DesktopNowPlayingLayoutMode,
    val dualCompanionRails: Boolean,
    val showLyricsRail: Boolean,
    val showQueueRail: Boolean,
    val topBarHeight: Dp,
    val stagePaddingHorizontal: Dp,
    val stagePaddingBottom: Dp,
    val artworkStageWidth: Dp,
    val artworkStageHeight: Dp,
    val portraitCompactArtworkSize: Dp,
    val controlsMaxWidth: Dp,
    val lyricsRailWidth: Dp,
    val queueRailWidth: Dp,
    val playButtonSize: Dp,
    val controlButtonSize: Dp,
    val waveformHeight: Dp,
    val titleFontSize: TextUnit,
    val artistFontSize: TextUnit,
    val sectionGap: Dp,
    val maxWaveformBarSlots: Int,
)

internal fun classifyDesktopNowPlayingMode(
    width: Dp,
    height: Dp,
): DesktopNowPlayingLayoutMode = when {
    height > width -> DesktopNowPlayingLayoutMode.TabletPortrait
    width >= DesktopNowPlayingWidescreenBreakpoint -> DesktopNowPlayingLayoutMode.WidescreenDesktop
    width >= DesktopNowPlayingDesktopBreakpoint -> DesktopNowPlayingLayoutMode.Desktop
    else -> DesktopNowPlayingLayoutMode.TabletLandscape
}

internal fun computeDesktopNowPlayingLayoutSpec(
    width: Dp,
    height: Dp,
    showQueueRail: Boolean = true,
    showLyricsRail: Boolean = true,
    hasLyrics: Boolean = true,
): DesktopNowPlayingLayoutSpec {
    val safeWidth = width.coerceAtLeast(600.dp)
    val safeHeight = height.coerceAtLeast(480.dp)
    val mode = classifyDesktopNowPlayingMode(safeWidth, safeHeight)

    return when (mode) {
        DesktopNowPlayingLayoutMode.TabletPortrait -> {
            val stagePaddingHorizontal = (safeWidth * 0.06f).coerceIn(28.dp, 56.dp)
            val portraitCompactArtwork = (safeWidth * 0.17f).coerceIn(104.dp, 148.dp)
            DesktopNowPlayingLayoutSpec(
                mode = mode,
                dualCompanionRails = false,
                showLyricsRail = false,
                showQueueRail = false,
                topBarHeight = 56.dp,
                stagePaddingHorizontal = stagePaddingHorizontal,
                stagePaddingBottom = 22.dp,
                artworkStageWidth = safeWidth,
                artworkStageHeight = safeHeight,
                portraitCompactArtworkSize = portraitCompactArtwork,
                controlsMaxWidth = (safeWidth - stagePaddingHorizontal * 2).coerceAtMost(660.dp),
                lyricsRailWidth = 0.dp,
                queueRailWidth = 0.dp,
                playButtonSize = 64.dp,
                controlButtonSize = 48.dp,
                waveformHeight = 28.dp,
                titleFontSize = 28.sp,
                artistFontSize = 17.sp,
                sectionGap = 16.dp,
                maxWaveformBarSlots = 160,
            )
        }

        DesktopNowPlayingLayoutMode.TabletLandscape -> {
            val companionOpen = showQueueRail
            val railWidth = if (companionOpen) {
                (safeWidth * 0.34f).coerceIn(300.dp, 372.dp)
            } else {
                0.dp
            }
            val heroWidth = (safeWidth - railWidth).coerceAtLeast(420.dp)
            val stagePad = if (companionOpen) 28.dp else 48.dp
            val compactHeight = safeHeight < 680.dp

            DesktopNowPlayingLayoutSpec(
                mode = mode,
                dualCompanionRails = false,
                showLyricsRail = false,
                showQueueRail = companionOpen,
                topBarHeight = 56.dp,
                stagePaddingHorizontal = stagePad,
                stagePaddingBottom = if (compactHeight) 16.dp else 24.dp,
                artworkStageWidth = heroWidth,
                artworkStageHeight = safeHeight,
                portraitCompactArtworkSize = 120.dp,
                controlsMaxWidth = (heroWidth - stagePad * 2).coerceAtMost(620.dp),
                lyricsRailWidth = 0.dp,
                queueRailWidth = railWidth,
                playButtonSize = if (compactHeight) 54.dp else 60.dp,
                controlButtonSize = if (compactHeight) 42.dp else 46.dp,
                waveformHeight = if (compactHeight) 22.dp else 26.dp,
                titleFontSize = if (compactHeight) 24.sp else 28.sp,
                artistFontSize = 15.sp,
                sectionGap = if (compactHeight) 10.dp else 14.dp,
                maxWaveformBarSlots = 160,
            )
        }

        DesktopNowPlayingLayoutMode.Desktop -> {
            val companionOpen = showQueueRail
            val railWidth = if (companionOpen) {
                (safeWidth * 0.285f).coerceIn(350.dp, 420.dp)
            } else {
                0.dp
            }
            val heroWidth = (safeWidth - railWidth).coerceAtLeast(560.dp)
            val stagePad = if (companionOpen) 36.dp else 56.dp
            val compactHeight = safeHeight < 720.dp

            DesktopNowPlayingLayoutSpec(
                mode = mode,
                dualCompanionRails = false,
                showLyricsRail = false,
                showQueueRail = companionOpen,
                topBarHeight = 60.dp,
                stagePaddingHorizontal = stagePad,
                stagePaddingBottom = if (compactHeight) 18.dp else 28.dp,
                artworkStageWidth = heroWidth,
                artworkStageHeight = safeHeight,
                portraitCompactArtworkSize = 132.dp,
                controlsMaxWidth = (heroWidth - stagePad * 2).coerceAtMost(680.dp),
                lyricsRailWidth = 0.dp,
                queueRailWidth = railWidth,
                playButtonSize = if (compactHeight) 56.dp else 62.dp,
                controlButtonSize = 46.dp,
                waveformHeight = if (compactHeight) 24.dp else 28.dp,
                titleFontSize = if (compactHeight) 26.sp else 32.sp,
                artistFontSize = 16.sp,
                sectionGap = if (compactHeight) 12.dp else 16.dp,
                maxWaveformBarSlots = 200,
            )
        }

        DesktopNowPlayingLayoutMode.WidescreenDesktop -> {
            val effectiveShowLyrics = showLyricsRail && hasLyrics
            val lyricsWidth = if (effectiveShowLyrics) {
                (safeWidth * 0.215f).coerceIn(330.dp, 430.dp)
            } else {
                0.dp
            }
            val queueWidth = if (showQueueRail) {
                (safeWidth * 0.20f).coerceIn(320.dp, 400.dp)
            } else {
                0.dp
            }
            val heroWidth = (safeWidth - lyricsWidth - queueWidth).coerceAtLeast(620.dp)
            val stagePad = if (effectiveShowLyrics && showQueueRail) 40.dp else 64.dp
            val compactHeight = safeHeight < 760.dp

            DesktopNowPlayingLayoutSpec(
                mode = mode,
                dualCompanionRails = true,
                showLyricsRail = effectiveShowLyrics,
                showQueueRail = showQueueRail,
                topBarHeight = 64.dp,
                stagePaddingHorizontal = stagePad,
                stagePaddingBottom = if (compactHeight) 20.dp else 32.dp,
                artworkStageWidth = heroWidth,
                artworkStageHeight = safeHeight,
                portraitCompactArtworkSize = 140.dp,
                controlsMaxWidth = (heroWidth - stagePad * 2).coerceAtMost(720.dp),
                lyricsRailWidth = lyricsWidth,
                queueRailWidth = queueWidth,
                playButtonSize = 64.dp,
                controlButtonSize = 48.dp,
                waveformHeight = 30.dp,
                titleFontSize = 34.sp,
                artistFontSize = 17.sp,
                sectionGap = 16.dp,
                maxWaveformBarSlots = 220,
            )
        }
    }
}
