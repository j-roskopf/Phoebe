package com.phoebe.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SwipeBackNavDisplayDesktopTest {
    @Test
    fun swipeBackClipsToContentPaneAndCoversUnderlyingScreenWithOpaqueSceneBackground() = runDesktopComposeUiTest(
        width = 600,
        height = 300,
    ) {
        val sidebarColor = Color(0xFFCC2222)
        val queueColor = Color(0xFF22AA44)
        val sceneBackground = Color(0xFF1A2233)
        val prevContentColor = Color(0xFFEECC00)

        val backStack = listOf(
            PhoebeRoute.Browse(BrowseSection.Home),
            PhoebeRoute.ArtistDetail("artist-1"),
        )

        setContent {
            PhoebeTheme {
                Row(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .width(150.dp)
                            .fillMaxHeight()
                            .background(sidebarColor),
                    )
                    SwipeBackNavDisplay(
                        backStack = backStack,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav-pane"),
                        opaqueSceneBackgrounds = true,
                        sceneBackgroundModifier = Modifier.background(sceneBackground),
                        onBack = {},
                    ) { route ->
                        when (route) {
                            is PhoebeRoute.Browse -> Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(prevContentColor),
                            )
                            else -> Box(Modifier.fillMaxSize())
                        }
                    }
                    Box(
                        Modifier
                            .width(150.dp)
                            .fillMaxHeight()
                            .background(queueColor),
                    )
                }
            }
        }

        // Start an edge swipe from the left edge of the middle pane (x = 150..450) and hold mid-drag.
        onNodeWithTag("nav-pane").performTouchInput {
            down(Offset(x = 8f, y = 150f))
            moveBy(Offset(x = 20f, y = 0f))
            moveBy(Offset(x = 120f, y = 0f))
        }
        waitForIdle()

        val pixels = onRoot().captureToImage().toPixelMap()

        // Sidebar on the left must not be overlapped by the parallax-shifted previous screen.
        assertEquals(sidebarColor, pixels[75, 150])
        // Queue on the right must not be overlapped by the right-shifted active screen.
        assertEquals(queueColor, pixels[525, 150])
        // Right half of the active screen (shifted right inside the middle pane) must remain
        // opaque sceneBackground instead of letting prevContentColor bleed through.
        assertEquals(sceneBackground, pixels[380, 150])
    }

    @Test
    fun externalBackStackChangeResetsInProgressSwipeBackDrag() = runDesktopComposeUiTest(
        width = 400,
        height = 300,
    ) {
        val sceneBackground = Color(0xFF1A2233)
        val prevContentColor = Color(0xFFEECC00)
        var routes by mutableStateOf(
            listOf(
                PhoebeRoute.Browse(BrowseSection.Home),
                PhoebeRoute.ArtistDetail("artist-1"),
            ),
        )

        setContent {
            PhoebeTheme {
                SwipeBackNavDisplay(
                    backStack = routes,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("nav-pane"),
                    opaqueSceneBackgrounds = true,
                    sceneBackgroundModifier = Modifier.background(sceneBackground),
                    onBack = {},
                ) { route ->
                    when (route) {
                        is PhoebeRoute.Browse -> Box(
                            Modifier
                                .fillMaxSize()
                                .background(prevContentColor),
                        )
                        else -> Box(Modifier.fillMaxSize())
                    }
                }
            }
        }

        // Hold an in-progress edge swipe so prevRoute is visible on the left side.
        onNodeWithTag("nav-pane").performTouchInput {
            down(Offset(x = 8f, y = 150f))
            moveBy(Offset(x = 20f, y = 0f))
            moveBy(Offset(x = 120f, y = 0f))
        }
        waitForIdle()

        // Externally navigate to a new route while the drag is active.
        routes = routes + PhoebeRoute.AlbumDetail("album-1")
        waitForIdle()

        val pixels = onRoot().captureToImage().toPixelMap()
        // Drag offset must have reset to 0 so the left side shows the new route's opaque
        // background instead of remaining shifted with prevRoute visible underneath.
        assertEquals(sceneBackground, pixels[40, 150])
    }
}
