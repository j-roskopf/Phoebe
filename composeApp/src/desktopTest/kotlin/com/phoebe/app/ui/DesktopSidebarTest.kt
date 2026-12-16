package com.phoebe.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.phoebe.app.domain.CatalogSnapshot
import com.phoebe.app.domain.LocalFolderMediaSourceConfig
import com.phoebe.app.domain.MediaSourcesState
import com.phoebe.app.domain.MusicLibrary
import com.phoebe.app.domain.Playlist
import com.phoebe.app.domain.PlexServer
import com.phoebe.app.domain.PlexSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopSidebarTest {
    private val sampleSession = PlexSession(
        token = "test-token",
        userName = "Phoebe Listener",
        selectedServer = PlexServer(
            id = "server-1",
            name = "Home Archive",
            uri = "http://127.0.0.1:32400",
            owned = true,
            accessToken = "token",
        ),
        selectedLibrary = MusicLibrary(
            key = "1",
            title = "Lossless FLAC",
        ),
    )

    private val sampleFolders = listOf(
        LocalFolderMediaSourceConfig(
            id = "folder-1",
            rootUri = "file:///Users/listener/Music/Vinyl",
            label = "Vinyl Rips",
            enabled = true,
        ),
        LocalFolderMediaSourceConfig(
            id = "folder-2",
            rootUri = "file:///Users/listener/Music/Demos",
            label = "Studio Demos",
            enabled = false,
        ),
    )

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun tabletSidebarScrollsWholeColumnAndHugsBottomLeftWhenCollapsed() = runDesktopComposeUiTest(
        width = 1024,
        height = 640,
    ) {
        val playlists = (1..24).map { index ->
            Playlist(
                id = "pl-$index",
                title = "Playlist $index",
                trackCount = index * 3,
            )
        }
        var clickedPlaylist: Playlist? = null

        setContent {
            PhoebeTheme {
                CompositionLocalProvider(
                    LocalPlaylistActions provides PlaylistActions(
                        playlists = playlists,
                        playlistsEnabled = true,
                    ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Sidebar(
                            catalog = CatalogSnapshot(playlists = playlists),
                            catalogRefreshing = false,
                            session = sampleSession,
                            mediaSources = MediaSourcesState(localFolders = sampleFolders),
                            activeSection = BrowseSection.Home,
                            selectedPlaylistId = null,
                            onNavigate = {},
                            onPlaylist = { clickedPlaylist = it },
                            onOpenSignIn = {},
                            onSignOut = {},
                            onAddLocalFolder = {},
                            onRemoveLocalFolder = {},
                            onToggleLocalFolder = { _, _ -> },
                            onRefreshLibrary = {},
                            tintedBackgroundGradient = false,
                            compact = true,
                        )
                    }
                }
            }
        }

        waitForIdle()
        val scrollListBounds = onNodeWithTag(SidebarScrollListTag).getUnclippedBoundsInRoot()
        val scrollListHeight = scrollListBounds.bottom - scrollListBounds.top
        assertTrue(
            scrollListHeight >= 550.dp,
            "Expected unified sidebar scroll area to occupy most of the 640dp tablet height, was $scrollListHeight",
        )

        val triggerBounds = onNodeWithTag(SidebarProfileTriggerTag).getUnclippedBoundsInRoot()
        assertTrue(
            triggerBounds.left <= 12.dp,
            "Expected collapsed account card to hug left edge, left was ${triggerBounds.left}",
        )
        assertTrue(
            (640.dp - triggerBounds.bottom) <= 12.dp,
            "Expected collapsed account card to hug bottom edge, bottom margin was ${640.dp - triggerBounds.bottom}",
        )

        // Scroll the entire left sidebar down to reach the 24th playlist.
        onNodeWithTag(SidebarScrollListTag).performScrollToNode(hasText("Playlist 24"))
        waitForIdle()
        onNodeWithText("Playlist 24").assertIsDisplayed().performClick()
        assertEquals("pl-24", clickedPlaylist?.id)

        // Account card stays pinned and reachable even after scrolling through playlists.
        onNodeWithTag(SidebarProfileTriggerTag).assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun accountCardExpandsInlineAndWiresAllActions() = runDesktopComposeUiTest(
        width = 1024,
        height = 700,
    ) {
        val playlists = (1..12).map { index ->
            Playlist(id = "pl-$index", title = "Playlist $index", trackCount = index)
        }
        var navigatedSection: BrowseSection? = null
        var signedOut = false
        var refreshed = false
        var toggledFolder: Pair<String, Boolean>? = null
        var removedFolderId: String? = null

        setContent {
            PhoebeTheme {
                CompositionLocalProvider(
                    LocalPlaylistActions provides PlaylistActions(
                        playlists = playlists,
                        playlistsEnabled = true,
                    ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Sidebar(
                            catalog = CatalogSnapshot(playlists = playlists),
                            catalogRefreshing = false,
                            session = sampleSession,
                            mediaSources = MediaSourcesState(localFolders = sampleFolders),
                            activeSection = BrowseSection.Home,
                            selectedPlaylistId = null,
                            onNavigate = { navigatedSection = it },
                            onPlaylist = {},
                            onOpenSignIn = {},
                            onSignOut = { signedOut = true },
                            onAddLocalFolder = {},
                            onRemoveLocalFolder = { removedFolderId = it },
                            onToggleLocalFolder = { id, enabled -> toggledFolder = id to enabled },
                            onRefreshLibrary = { refreshed = true },
                            tintedBackgroundGradient = false,
                            compact = true,
                        )
                    }
                }
            }
        }

        waitForIdle()
        onNodeWithTag(SidebarProfileTriggerTag).performClick()
        waitForIdle()

        onNodeWithTag(SidebarAccountPanelTag).assertIsDisplayed()
        val panelBounds = onNodeWithTag(SidebarAccountPanelTag).getUnclippedBoundsInRoot()
        assertTrue(
            panelBounds.right <= 236.dp,
            "Expected inline expanded panel to stay inside sidebar bounds, right was ${panelBounds.right}",
        )
        onNodeWithText("Vinyl Rips").assertIsDisplayed()
        onNodeWithText("Studio Demos").assertIsDisplayed()
        onNodeWithText("Add folder").assertIsDisplayed()
        onNodeWithText("Rescan").assertIsDisplayed()
        onNodeWithText("Settings").assertIsDisplayed()
        onNodeWithText("Sign out").assertIsDisplayed()

        // Sidebar list stays scrollable above the expanded card.
        val afterBounds = onNodeWithTag(SidebarScrollListTag).getUnclippedBoundsInRoot()
        val afterHeight = afterBounds.bottom - afterBounds.top
        assertTrue(
            afterHeight >= 180.dp,
            "Expected sidebar scroll area to remain usable while account card is expanded, was $afterHeight",
        )

        onNodeWithText("Rescan").performClick()
        assertTrue(refreshed)

        onNodeWithContentDescription("Toggle Vinyl Rips").performClick()
        assertEquals("folder-1" to false, toggledFolder)

        onNodeWithContentDescription("Remove Studio Demos").performClick()
        assertEquals("folder-2", removedFolderId)

        onNodeWithText("Settings").performClick()
        waitForIdle()
        assertEquals(BrowseSection.Settings, navigatedSection)
        assertTrue(onAllNodesWithTag(SidebarAccountPanelTag).fetchSemanticsNodes().isEmpty())

        // Re-open and test Sign out.
        onNodeWithTag(SidebarProfileTriggerTag).performClick()
        waitForIdle()
        onNodeWithText("Sign out").performClick()
        waitForIdle()
        assertTrue(signedOut)
        assertTrue(onAllNodesWithTag(SidebarAccountPanelTag).fetchSemanticsNodes().isEmpty())
    }

    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun signedOutCardShowsSignInActionAndRefreshingStateDisablesRescan() = runDesktopComposeUiTest(
        width = 1280,
        height = 800,
    ) {
        var openedSignIn = false

        setContent {
            PhoebeTheme {
                CompositionLocalProvider(
                    LocalPlaylistActions provides PlaylistActions(
                        playlists = emptyList(),
                        playlistsEnabled = false,
                    ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        Sidebar(
                            catalog = CatalogSnapshot(),
                            catalogRefreshing = true,
                            session = null,
                            mediaSources = MediaSourcesState(),
                            activeSection = BrowseSection.Radio,
                            selectedPlaylistId = null,
                            onNavigate = {},
                            onPlaylist = {},
                            onOpenSignIn = { openedSignIn = true },
                            onSignOut = {},
                            onAddLocalFolder = {},
                            onRemoveLocalFolder = {},
                            onToggleLocalFolder = { _, _ -> },
                            onRefreshLibrary = {},
                            tintedBackgroundGradient = false,
                            compact = false,
                        )
                    }
                }
            }
        }

        waitForIdle()
        onNodeWithTag(SidebarProfileTriggerTag).performClick()
        waitForIdle()

        onNodeWithText("Scanning…").assertIsDisplayed().assertIsNotEnabled()
        onNodeWithText("Sign in").assertIsDisplayed().performClick()
        waitForIdle()
        assertTrue(openedSignIn)
    }
}
