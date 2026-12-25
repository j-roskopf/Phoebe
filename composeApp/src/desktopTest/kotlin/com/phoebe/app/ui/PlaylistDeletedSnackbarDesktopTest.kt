package com.phoebe.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.phoebe.app.DeletedPlaylistSnackbarNotice
import com.phoebe.app.data.DeletedPlaylistBackup
import com.phoebe.app.domain.Playlist
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistDeletedSnackbarDesktopTest {
    private val sampleNotice = DeletedPlaylistSnackbarNotice(
        id = 1L,
        message = "Playlist deleted",
        backup = DeletedPlaylistBackup.Local(
            playlist = Playlist(id = "local:playlist:road-trip", title = "Road Trip", trackCount = 2),
            tracks = emptyList(),
        ),
    )

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun showsPlaylistDeletedMessageAndUndoActionAndInvokesCallback() = runDesktopComposeUiTest(
        width = 800,
        height = 400,
    ) {
        var undoneNotice: DeletedPlaylistSnackbarNotice? = null
        var currentNotice by mutableStateOf<DeletedPlaylistSnackbarNotice?>(sampleNotice)

        setContent {
            PhoebeTheme {
                Box(Modifier.fillMaxSize()) {
                    PlaylistDeletedSnackbar(
                        notice = currentNotice,
                        onDismiss = { currentNotice = null },
                        onUndo = { notice ->
                            undoneNotice = notice
                            currentNotice = null
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        waitForIdle()
        onNodeWithText("Playlist deleted").assertIsDisplayed()
        onNodeWithText("Undo").assertIsDisplayed()
        onNodeWithText("Undo").performClick()
        waitForIdle()

        assertEquals(sampleNotice, undoneNotice)
        onNodeWithText("Playlist deleted").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun hidesSnackbarWhenNoticeIsNull() = runDesktopComposeUiTest(
        width = 800,
        height = 400,
    ) {
        setContent {
            PhoebeTheme {
                Box(Modifier.fillMaxSize()) {
                    PlaylistDeletedSnackbar(
                        notice = null,
                        onDismiss = {},
                        onUndo = {},
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        waitForIdle()
        onNodeWithText("Playlist deleted").assertDoesNotExist()
        onNodeWithText("Undo").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun autoDismissesAfterConfiguredDelay() = runDesktopComposeUiTest(
        width = 800,
        height = 400,
    ) {
        var dismissedNotice: DeletedPlaylistSnackbarNotice? = null
        var currentNotice by mutableStateOf<DeletedPlaylistSnackbarNotice?>(sampleNotice)

        setContent {
            PhoebeTheme {
                Box(Modifier.fillMaxSize()) {
                    PlaylistDeletedSnackbar(
                        notice = currentNotice,
                        onDismiss = { notice ->
                            dismissedNotice = notice
                            currentNotice = null
                        },
                        onUndo = {},
                        modifier = Modifier.align(Alignment.BottomCenter),
                        autoDismissDelayMs = 1_000L,
                    )
                }
            }
        }

        waitForIdle()
        onNodeWithText("Playlist deleted").assertIsDisplayed()

        mainClock.advanceTimeBy(1_500L)
        waitForIdle()

        assertEquals(sampleNotice, dismissedNotice)
        onNodeWithText("Playlist deleted").assertDoesNotExist()
    }
}
