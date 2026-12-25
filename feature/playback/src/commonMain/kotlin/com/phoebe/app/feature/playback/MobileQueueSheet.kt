package com.phoebe.app.feature.playback

import com.phoebe.app.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoebe.app.domain.RepeatMode
import com.phoebe.app.domain.Track
import com.phoebe.app.domain.UpNextDividerMarker

@Composable
fun MobileQueueSheet(
    currentTrack: Track?,
    upNext: List<Track>,
    upNextDivider: UpNextDividerMarker? = null,
    keepPlayingEnabled: Boolean = false,
    currentIndex: Int = -1,
    repeat: RepeatMode,
    sheetFractionProvider: () -> Float,
    peekFraction: Float,
    isDragging: Boolean,
    onHeaderClick: () -> Unit,
    onToggleExpanded: () -> Unit,
    onSheetDrag: (Float) -> Unit,
    onSheetDragStart: () -> Unit,
    onSheetDragEnd: (velocityPxPerSec: Float) -> Unit,
    modifier: Modifier = Modifier,
    onPlayQueue: (Int) -> Unit,
    onKeepPlayingEnabled: (Boolean) -> Unit = {},
    onMoveUpNext: (Int, Int) -> Unit,
    onRemoveUpNext: (Int) -> Unit,
    onOpenTrackDetail: (Track) -> Unit = {},
    interactive: Boolean = true,
    listState: LazyListState = RetainedLazyListStates.remember("mobile-player-up-next-list"),
) {
    val onSheetDragUpdated = rememberUpdatedState(onSheetDrag)
    val onSheetDragStartUpdated = rememberUpdatedState(onSheetDragStart)
    val onSheetDragEndUpdated = rememberUpdatedState(onSheetDragEnd)
    val peekFractionUpdated = rememberUpdatedState(peekFraction)
    val draggableState = rememberDraggableState { delta ->
        onSheetDragUpdated.value(delta)
    }

    val showQueueContent by remember {
        derivedStateOf { sheetFractionProvider() > 0.03f }
    }
    val isExpanded by remember {
        derivedStateOf { sheetFractionProvider() > 0.72f }
    }
    val isPeekOrExpanded by remember {
        derivedStateOf { sheetFractionProvider() > peekFractionUpdated.value * 0.45f }
    }
    // Keep UpNextList composed once mounted (or prewarmed shortly after entering State 2) so
    // dragging the Up Next sheet up/down does not compose or destroy the LazyColumn mid-gesture.
    var queueListMounted by remember { mutableStateOf(showQueueContent || isDragging) }
    if (showQueueContent || isDragging) {
        queueListMounted = true
    }
    LaunchedEffect(interactive) {
        if (interactive && !queueListMounted) {
            delay(220L)
            queueListMounted = true
        }
    }

    val nestedScrollConnection = remember(listState) {
        var nestedDragStarted = false
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val fraction = sheetFractionProvider()
                // Whenever the sheet isn't fully docked at State 4, vertical scroll drives
                // the sheet first so the list doesn't scroll while the sheet is moving.
                if (fraction < 0.998f && available.y != 0f) {
                    if (!nestedDragStarted) {
                        nestedDragStarted = true
                        onSheetDragStartUpdated.value()
                    }
                    onSheetDragUpdated.value(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                // Pulling down past the top of the Up Next list smoothly pulls the sheet
                // down from State 4 -> State 3 -> State 2 in the same gesture.
                if (available.y > 0f) {
                    if (!nestedDragStarted) {
                        nestedDragStarted = true
                        onSheetDragStartUpdated.value()
                    }
                    onSheetDragUpdated.value(available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val fraction = sheetFractionProvider()
                val atListTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                if (nestedDragStarted || fraction < 0.998f || (available.y > 0f && atListTop)) {
                    nestedDragStarted = false
                    onSheetDragEndUpdated.value(available.y)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (nestedDragStarted) {
                    nestedDragStarted = false
                    onSheetDragEndUpdated.value(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val sheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val sheetSurfaceColor = PhoebeUi.panel
    val sheetBorderColor = PhoebeUi.border
    val handleBaseColor = PhoebeUi.primaryText
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val queueCount = upNext.size + if (currentTrack != null) 1 else 0
    val queueCountLabel = when (queueCount) {
        0 -> "Empty"
        1 -> "1 track"
        else -> "$queueCount tracks"
    }

    Column(
        modifier = modifier
            .clip(sheetShape)
            .drawBehind {
                val peek = (sheetFractionProvider() / peekFractionUpdated.value.coerceAtLeast(0.01f))
                    .coerceIn(0f, 1f)
                val surfaceAlpha = if (peek >= 0.95f) 1f else peek * 0.97f
                if (surfaceAlpha > 0.005f) {
                    drawRect(color = if (surfaceAlpha >= 1f) sheetSurfaceColor else sheetSurfaceColor.copy(alpha = surfaceAlpha))
                    val cornerPx = 22.dp.toPx()
                    drawRoundRect(
                        color = sheetBorderColor.copy(alpha = 0.24f * peek),
                        size = Size(size.width, size.height + cornerPx),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            },
    ) {
        // Draggable header: compact centered "Up Next" handle in State 2,
        // smoothly morphing into the full Up Next header bar in States 3 & 4.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    enabled = interactive,
                    onDragStarted = { onSheetDragStartUpdated.value() },
                    onDragStopped = { velocity -> onSheetDragEndUpdated.value(velocity) },
                )
                .clickable(
                    enabled = interactive,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onHeaderClick,
                )
                .padding(horizontal = 18.dp)
                .padding(top = 8.dp, bottom = 8.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Drag pill handle
                Box(
                    modifier = Modifier
                        .width(if (isDragging) 48.dp else 36.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(handleBaseColor.copy(alpha = if (isDragging) 0.42f else 0.28f)),
                )

                // Overlaid State 2 centered peek label vs State 3/4 full queue header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 30.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // State 2 collapsed prompt ("Up Next")
                    Row(
                        modifier = Modifier.graphicsLayer {
                            val peek = (sheetFractionProvider() / peekFractionUpdated.value.coerceAtLeast(0.01f))
                                .coerceIn(0f, 1f)
                            alpha = (1f - peek * 2.2f).coerceIn(0f, 1f)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Up Next",
                            color = PhoebeUi.primaryText.copy(alpha = 0.88f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (queueCount > 0) {
                            Text(
                                text = "· $queueCountLabel",
                                color = PhoebeUi.mutedText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }

                    // State 3 & State 4 full Up Next header row (only mounted once sheet rises so
                    // invisible header controls never intercept State 2 "Up Next" taps)
                    if (showQueueContent || isDragging) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val peek = (sheetFractionProvider() / peekFractionUpdated.value.coerceAtLeast(0.01f))
                                        .coerceIn(0f, 1f)
                                    alpha = ((peek - 0.20f) / 0.50f).coerceIn(0f, 1f)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel("Up Next", PhoebeUi.primaryText)
                            if (repeat != RepeatMode.Off) {
                                Spacer(Modifier.width(8.dp))
                                RepeatBadge(mode = repeat)
                            }
                            Spacer(Modifier.width(8.dp))
                            KeepPlayingQueueToggle(
                                enabled = keepPlayingEnabled,
                                onEnabledChange = onKeepPlayingEnabled,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = queueCountLabel,
                                color = PhoebeUi.mutedText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = isPeekOrExpanded, onClick = onToggleExpanded)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .semantics {
                                        contentDescription = if (isExpanded) "Collapse Up Next" else "Expand Up Next"
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                PhoebeIconView(
                                    PhoebeIcon.ChevronUp,
                                    tint = PhoebeUi.secondaryText,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            val pin = ((sheetFractionProvider() - peekFractionUpdated.value) /
                                                (1f - peekFractionUpdated.value).coerceAtLeast(0.01f))
                                                .coerceIn(0f, 1f)
                                            rotationZ = pin * 180f
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (queueListMounted) {
            if (currentTrack == null && upNext.isEmpty()) {
                Text(
                    "Pick a song to start a queue.",
                    color = PhoebeUi.mutedText,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 14.dp + navBarBottom)
                        .drawWithContent {
                            if (sheetFractionProvider() > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            alpha = ((sheetFractionProvider() - 0.03f) / 0.18f).coerceIn(0f, 1f)
                        },
                )
            } else {
                UpNextList(
                    currentTrack = currentTrack,
                    upNext = upNext,
                    upNextDivider = upNextDivider,
                    currentIndex = currentIndex,
                    repeat = repeat,
                    onPlayQueue = onPlayQueue,
                    onMoveUpNext = onMoveUpNext,
                    onRemoveUpNext = onRemoveUpNext,
                    onOpenTrackDetail = onOpenTrackDetail,
                    listState = listState,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 2.dp,
                        bottom = navBarBottom + 16.dp,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(nestedScrollConnection)
                        .drawWithContent {
                            if (sheetFractionProvider() > 0.005f) drawContent()
                        }
                        .graphicsLayer {
                            val a = ((sheetFractionProvider() - 0.03f) / 0.16f).coerceIn(0f, 1f)
                            alpha = if (a > 0.99f) 1f else a
                        },
                    thumbnail = 42.dp,
                    rowHeight = 58.dp,
                )
            }
        } else {
            Spacer(Modifier.height(navBarBottom))
        }
    }
}
