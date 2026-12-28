package com.phoebe.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phoebe.app.domain.CatalogSnapshot
import com.phoebe.app.domain.LIKED_SONGS_PLAYLIST_TITLE
import com.phoebe.app.domain.LocalFolderMediaSourceConfig
import com.phoebe.app.domain.MediaSourcesState
import com.phoebe.app.domain.PENDING_LIKED_SONGS_PLAYLIST_ID
import com.phoebe.app.domain.PlexSession
import com.phoebe.app.domain.Playlist
import com.phoebe.app.domain.displayPath
import com.phoebe.app.domain.isLikedSongsPlaylist
import com.phoebe.app.domain.providerLabel
import com.phoebe.app.platform.isDesktopPlatform
import com.phoebe.app.sources.rememberPickLocalFolder
import com.phoebe.app.updates.AppUpdateState

internal const val SidebarScrollListTag = "sidebar-scroll-list"
internal const val SidebarProfileTriggerTag = "sidebar-profile-trigger"
internal const val SidebarAccountPanelTag = "sidebar-account-panel"

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Sidebar(
    catalog: CatalogSnapshot,
    catalogRefreshing: Boolean,
    session: PlexSession?,
    mediaSources: MediaSourcesState,
    activeSection: BrowseSection,
    selectedPlaylistId: String?,
    onNavigate: (BrowseSection) -> Unit,
    onPlaylist: (Playlist) -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAddLocalFolder: (String?) -> Unit,
    onRemoveLocalFolder: (String) -> Unit,
    onToggleLocalFolder: (String, Boolean) -> Unit,
    onRefreshLibrary: () -> Unit,
    tintedBackgroundGradient: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    appUpdateState: AppUpdateState = AppUpdateState.Idle,
    onInstallUpdate: () -> Unit = {},
    onOpenEventsDebugMenu: (() -> Unit)? = null,
) {
    val pickLocalFolder = rememberPickLocalFolder(onPicked = onAddLocalFolder)
    val playlistActions = LocalPlaylistActions.current
    val remoteSignedIn = session?.token?.isNotBlank() == true
    var profileExpanded by remember(remoteSignedIn) { mutableStateOf(false) }
    val mainNavEnabled = canBrowseMainSections(session, mediaSources)
    val providerName = session.providerLabel()
    val catalogSyncInProgress = LocalCatalogSyncInProgress.current
    val showPlaylistRefreshBar = remoteSignedIn && catalogSyncInProgress
    val availableUpdate = when (val updateState = appUpdateState) {
        is AppUpdateState.Available -> updateState.update
        is AppUpdateState.Installing -> updateState.update
        is AppUpdateState.Failed -> updateState.lastKnownUpdate
        else -> null
    }
    val installingUpdateState = appUpdateState as? AppUpdateState.Installing
    val updateInstalling = installingUpdateState != null
    val likedSongsPlaylist = playlistActions.playlists.firstOrNull { it.isLikedSongsPlaylist() }
        ?: if (playlistActions.playlistsEnabled) {
            Playlist(id = PENDING_LIKED_SONGS_PLAYLIST_ID, title = LIKED_SONGS_PLAYLIST_TITLE, trackCount = 0)
        } else {
            null
        }
    val regularPlaylists = playlistActions.playlists.filterNot { it.isLikedSongsPlaylist() }
    val sidebarListState = rememberLazyListState()
    val showDockDivider by remember(sidebarListState) {
        derivedStateOf { sidebarListState.canScrollForward }
    }

    val sidebarTopPadding = when {
        LocalDesktopMergesTitleBar.current -> 16.dp
        compact && !isDesktopPlatform() -> 20.dp
        else -> 54.dp
    }
    val sectionGap = if (compact) 20.dp else 26.dp

    BoxWithConstraints(
        modifier = modifier
            .width(236.dp)
            .fillMaxHeight()
            .then(if (tintedBackgroundGradient) Modifier else Modifier.background(PhoebeUi.sidebar)),
    ) {
        val maxExpandedBodyHeight = (maxHeight * 0.56f).coerceIn(220.dp, 420.dp)

        Column(modifier = Modifier.fillMaxHeight().fillMaxWidth()) {
            LazyColumn(
                state = sidebarListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag(SidebarScrollListTag),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    top = sidebarTopPadding,
                    end = 24.dp,
                    bottom = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "sidebar-brand", contentType = "brand") {
                    SidebarBrandRow(
                        availableUpdate = availableUpdate != null,
                        installingUpdateProgress = installingUpdateState?.progress,
                        updateInstalling = updateInstalling,
                        onInstallUpdate = onInstallUpdate,
                        onOpenEventsDebugMenu = onOpenEventsDebugMenu,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = (sectionGap - 12.dp).coerceAtLeast(0.dp)),
                    )
                }

                item(key = "sidebar-nav", contentType = "nav") {
                    SidebarPrimaryNav(
                        activeSection = activeSection,
                        selectedPlaylistId = selectedPlaylistId,
                        mainNavEnabled = mainNavEnabled,
                        onNavigate = onNavigate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = (sectionGap - 12.dp).coerceAtLeast(0.dp)),
                    )
                }

                item(key = "sidebar-playlists-label", contentType = "label") {
                    SectionLabel("Playlists", PhoebeUi.mutedText)
                }
                if (showPlaylistRefreshBar) {
                    item(key = "sidebar-playlists-loading", contentType = "loading") {
                        CatalogLoadingStrip(Modifier.padding(bottom = 4.dp))
                    }
                }
                if (playlistActions.playlistsEnabled) {
                    item(key = "sidebar-playlists-create", contentType = "create") {
                        PlaylistRow(
                            icon = PhoebeIcon.Plus,
                            title = "Create Playlist",
                            subtitle = null,
                            onClick = { playlistActions.onRequestCreatePlaylist(emptyList()) },
                        )
                    }
                }
                if (likedSongsPlaylist != null) {
                    item(key = likedSongsPlaylist.id, contentType = "playlist-nav-liked") {
                        SidebarPlaylistDropRow(
                            playlist = likedSongsPlaylist,
                            selectedPlaylistId = selectedPlaylistId,
                            onPlaylist = if (likedSongsPlaylist.id == PENDING_LIKED_SONGS_PLAYLIST_ID) {
                                { playlistActions.onOpenLikedSongs() }
                            } else {
                                onPlaylist
                            },
                        )
                    }
                }
                items(regularPlaylists, key = { it.id }, contentType = { "playlist-nav" }) { playlist ->
                    SidebarPlaylistDropRow(
                        playlist = playlist,
                        selectedPlaylistId = selectedPlaylistId,
                        onPlaylist = onPlaylist,
                    )
                }
            }

            if (showDockDivider) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 12.dp)
                        .height(1.dp)
                        .background(PhoebeUi.border),
                )
            }

            SidebarAccountCard(
                session = session,
                remoteSignedIn = remoteSignedIn,
                providerName = providerName,
                mediaSources = mediaSources,
                catalogRefreshing = catalogRefreshing,
                isSyncing = catalogRefreshing || catalogSyncInProgress,
                expanded = profileExpanded,
                maxExpandedBodyHeight = maxExpandedBodyHeight,
                onToggleExpanded = { profileExpanded = !profileExpanded },
                onOpenSettings = {
                    profileExpanded = false
                    onNavigate(BrowseSection.Settings)
                },
                onOpenSignIn = {
                    profileExpanded = false
                    onOpenSignIn()
                },
                onSignOut = {
                    profileExpanded = false
                    onSignOut()
                },
                onAddLocalFolder = { pickLocalFolder() },
                onToggleLocalFolder = onToggleLocalFolder,
                onRemoveLocalFolder = onRemoveLocalFolder,
                onRefreshLibrary = onRefreshLibrary,
                modifier = Modifier
                    .fillMaxWidth()
                    // No bottom inset: the dock bottom must line up with the transport bar,
                    // which sits flush against the bottom of the shell.
                    .padding(start = 10.dp, top = 8.dp, end = 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SidebarBrandRow(
    availableUpdate: Boolean,
    installingUpdateProgress: Float?,
    updateInstalling: Boolean,
    onInstallUpdate: () -> Unit,
    onOpenEventsDebugMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = if (onOpenEventsDebugMenu != null) {
                Modifier
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onOpenEventsDebugMenu,
                    )
            } else {
                Modifier
            },
        ) {
            BrandMark(size = 28.dp)
        }
        Text(
            "Phoebe",
            color = PhoebeUi.primaryText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (availableUpdate) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PhoebeUpdateBlue.copy(alpha = if (updateInstalling) 0.10f else 0.16f))
                    .phoebeClickable(enabled = !updateInstalling, onClick = onInstallUpdate),
                contentAlignment = Alignment.Center,
            ) {
                if (updateInstalling) {
                    UpdateProgressRing(
                        progress = installingUpdateProgress,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    PhoebeIconView(
                        PhoebeIcon.Update,
                        tint = PhoebeUpdateBlue,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarPrimaryNav(
    activeSection: BrowseSection,
    selectedPlaylistId: String?,
    mainNavEnabled: Boolean,
    onNavigate: (BrowseSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NavRow(
            PhoebeIcon.Home,
            "Home",
            active = activeSection == BrowseSection.Home && selectedPlaylistId == null,
            enabled = mainNavEnabled,
            onClick = { onNavigate(BrowseSection.Home) },
        )
        NavRow(
            PhoebeIcon.Search,
            "Search",
            active = activeSection == BrowseSection.Search,
            enabled = mainNavEnabled,
            onClick = { onNavigate(BrowseSection.Search) },
        )
        NavRow(
            PhoebeIcon.Library,
            "Your Library",
            active = activeSection == BrowseSection.Library && selectedPlaylistId == null,
            enabled = mainNavEnabled,
            onClick = { onNavigate(BrowseSection.Library) },
        )
        NavRow(
            PhoebeIcon.Grid,
            "Charts",
            active = activeSection == BrowseSection.Charts && selectedPlaylistId == null,
            enabled = mainNavEnabled,
            onClick = { onNavigate(BrowseSection.Charts) },
        )
        NavRow(
            PhoebeIcon.PlaylistPlay,
            "Playlists",
            active = activeSection == BrowseSection.Playlists && selectedPlaylistId == null,
            enabled = mainNavEnabled,
            onClick = { onNavigate(BrowseSection.Playlists) },
        )
        NavRow(
            PhoebeIcon.Radio,
            "Radio",
            active = activeSection == BrowseSection.Radio && selectedPlaylistId == null,
            enabled = true,
            onClick = { onNavigate(BrowseSection.Radio) },
        )
    }
}

@Composable
private fun SidebarAccountCard(
    session: PlexSession?,
    remoteSignedIn: Boolean,
    providerName: String,
    mediaSources: MediaSourcesState,
    catalogRefreshing: Boolean,
    isSyncing: Boolean,
    expanded: Boolean,
    maxExpandedBodyHeight: Dp,
    onToggleExpanded: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAddLocalFolder: () -> Unit,
    onToggleLocalFolder: (String, Boolean) -> Unit,
    onRemoveLocalFolder: (String) -> Unit,
    onRefreshLibrary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    val surfaceColor by animateColorAsState(
        targetValue = if (expanded) PhoebeUi.modalSurface else Color.Transparent,
        label = "sidebarAccountSurface",
    )
    val borderColor by animateColorAsState(
        targetValue = if (expanded) PhoebeUi.accent.copy(alpha = 0.34f) else Color.Transparent,
        label = "sidebarAccountBorder",
    )
    val syncActive = LocalCatalogSyncState.current.isActive
    val serverDetails = remember(session) {
        listOfNotNull(
            session?.selectedServer?.name?.takeIf { it.isNotBlank() },
            session?.selectedLibrary?.title?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val enabledFolders = remember(mediaSources.localFolders) {
        mediaSources.localFolders.count { it.enabled }
    }
    val statusText = when {
        isSyncing -> "Syncing library…"
        remoteSignedIn -> "$providerName signed in"
        enabledFolders > 0 -> {
            val suffix = if (enabledFolders == 1) "folder" else "folders"
            "$enabledFolders local $suffix"
        }
        else -> "Not signed in"
    }

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(surfaceColor)
            .border(BorderStroke(1.dp, borderColor), cardShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .phoebeClickable(onClick = onToggleExpanded)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag(SidebarProfileTriggerTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SidebarAccountAvatar(
                userName = session?.userName,
                size = 30.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = session?.userName?.takeIf { it.isNotBlank() } ?: "Guest",
                    color = PhoebeUi.primaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = statusText,
                    color = if (isSyncing) PhoebeUi.accentLight else PhoebeUi.mutedText,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PhoebeIconView(
                icon = if (expanded) PhoebeIcon.ChevronDown else PhoebeIcon.ChevronUp,
                tint = if (expanded) PhoebeUi.accentLight else PhoebeUi.mutedText,
                modifier = Modifier.size(14.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(
                    stiffness = Spring.StiffnessMediumLow,
                    dampingRatio = Spring.DampingRatioNoBouncy,
                ),
            ) + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxExpandedBodyHeight)
                    .verticalScroll(rememberScrollState())
                    .testTag(SidebarAccountPanelTag),
            ) {
                if (syncActive) {
                    SidebarCardDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        CatalogMenuSyncIndicator(Modifier.fillMaxWidth())
                    }
                }

                SidebarCardDivider()

                // Zone 1: Media sources & library actions
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SectionLabel("Media sources", PhoebeUi.mutedText)
                        if (mediaSources.localFolders.isNotEmpty()) {
                            Text(
                                text = "$enabledFolders/${mediaSources.localFolders.size} local",
                                color = PhoebeUi.mutedText,
                                fontSize = 10.sp,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (remoteSignedIn) {
                            SidebarStreamingSourceRow(
                                providerName = providerName,
                                detail = serverDetails.ifEmpty { "Streaming library" },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        mediaSources.localFolders.forEach { folder ->
                            SidebarLocalFolderRow(
                                folder = folder,
                                onToggle = { onToggleLocalFolder(folder.id, !folder.enabled) },
                                onRemove = { onRemoveLocalFolder(folder.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (mediaSources.localFolders.isEmpty()) {
                            Text(
                                text = if (remoteSignedIn) {
                                    "No local folders added"
                                } else {
                                    "Sign in or add a local folder"
                                },
                                color = PhoebeUi.mutedText,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SidebarAccountActionButton(
                            label = "Add folder",
                            icon = PhoebeIcon.Plus,
                            onClick = onAddLocalFolder,
                            modifier = Modifier.weight(1f),
                        )
                        SidebarAccountActionButton(
                            label = if (catalogRefreshing) "Scanning…" else "Rescan",
                            icon = PhoebeIcon.Repeat,
                            enabled = !catalogRefreshing,
                            loading = catalogRefreshing,
                            onClick = onRefreshLibrary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                SidebarCardDivider()

                // Zone 2: Settings & session controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SidebarAccountMenuRow(
                        label = "Settings",
                        trailingChevron = true,
                        onClick = onOpenSettings,
                        leadingIcon = { tint ->
                            PhoebeIconView(
                                icon = PhoebeIcon.Settings,
                                tint = tint,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (remoteSignedIn) {
                        SidebarAccountMenuRow(
                            label = "Sign out",
                            subtle = true,
                            onClick = onSignOut,
                            leadingIcon = { tint ->
                                SidebarSignOutIcon(
                                    tint = tint,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        SidebarAccountMenuRow(
                            label = "Sign in",
                            accent = true,
                            trailingChevron = true,
                            onClick = onOpenSignIn,
                            leadingIcon = { tint ->
                                PhoebeIconView(
                                    icon = PhoebeIcon.Person,
                                    tint = tint,
                                    modifier = Modifier.size(15.dp),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarAccountAvatar(
    userName: String?,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = if (PhoebeUi.design == PhoebeDesignSystem.Brutalist) {
        RoundedCornerShape(0.dp)
    } else {
        CircleShape
    }
    val initial = userName?.trim()?.firstOrNull()?.uppercaseChar()?.toString()

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(PhoebeUi.accent.copy(alpha = 0.16f))
            .border(BorderStroke(1.dp, PhoebeUi.accent.copy(alpha = 0.34f)), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) {
            Text(
                text = initial,
                color = PhoebeUi.accentLight,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            PhoebeIconView(
                icon = PhoebeIcon.Person,
                tint = PhoebeUi.accentLight,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun SidebarCardDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PhoebeUi.border),
    )
}

@Composable
private fun SidebarStreamingSourceRow(
    providerName: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    Row(
        modifier = modifier
            .clip(shape)
            .background(PhoebeUi.subtleFill)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(PhoebeUi.accentLight),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = providerName,
                color = PhoebeUi.primaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                color = PhoebeUi.mutedText,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SidebarLocalFolderRow(
    folder: LocalFolderMediaSourceConfig,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    val toggleFill = if (folder.enabled) PhoebeUi.accent.copy(alpha = 0.14f) else PhoebeUi.elevatedFill
    val toggleBorder = if (folder.enabled) PhoebeUi.accent.copy(alpha = 0.32f) else PhoebeUi.border
    val toggleText = if (folder.enabled) PhoebeUi.accentLight else PhoebeUi.mutedText

    Row(
        modifier = modifier
            .clip(shape)
            .background(PhoebeUi.subtleFill)
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (folder.enabled) PhoebeUi.accentLight else PhoebeUi.mutedText.copy(alpha = 0.35f),
                ),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = folder.label,
                color = if (folder.enabled) PhoebeUi.primaryText else PhoebeUi.mutedText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = folder.displayPath(),
                color = PhoebeUi.mutedText,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .clip(shape)
                    .background(toggleFill)
                    .border(BorderStroke(1.dp, toggleBorder), shape)
                    .semantics {
                        role = Role.Switch
                        contentDescription = "Toggle ${folder.label}"
                        stateDescription = if (folder.enabled) "On" else "Off"
                    }
                    .phoebeClickable(onClick = onToggle)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (folder.enabled) "On" else "Off",
                    color = toggleText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(shape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Remove ${folder.label}"
                    }
                    .phoebeClickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                PhoebeIconView(
                    icon = PhoebeIcon.Close,
                    tint = PhoebeUi.mutedText,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun SidebarAccountActionButton(
    label: String,
    icon: PhoebeIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    val contentColor = if (enabled) PhoebeUi.primaryText else PhoebeUi.mutedText

    Row(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .background(PhoebeUi.subtleFill)
            .border(BorderStroke(1.dp, PhoebeUi.border), shape)
            .phoebeClickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(12.dp),
                color = PhoebeUi.accentLight,
                strokeWidth = 1.6.dp,
            )
        } else {
            PhoebeIconView(
                icon = icon,
                tint = if (enabled) PhoebeUi.secondaryText else PhoebeUi.mutedText,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SidebarAccountMenuRow(
    label: String,
    onClick: () -> Unit,
    leadingIcon: @Composable (tint: Color) -> Unit,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    accent: Boolean = false,
    trailingChevron: Boolean = false,
) {
    val shape = RoundedCornerShape(PhoebeUi.shapes.controlRadius)
    val iconTint = when {
        accent -> PhoebeUi.accentLight
        subtle -> PhoebeUi.mutedText
        else -> PhoebeUi.secondaryText
    }
    val labelColor = when {
        accent -> PhoebeUi.accentLight
        subtle -> PhoebeUi.secondaryText
        else -> PhoebeUi.primaryText
    }
    val rowModifier = modifier
        .heightIn(min = 38.dp)
        .clip(shape)
        .then(
            if (accent) {
                Modifier
                    .background(PhoebeUi.accent.copy(alpha = 0.14f))
                    .border(BorderStroke(1.dp, PhoebeUi.accent.copy(alpha = 0.30f)), shape)
            } else {
                Modifier
            },
        )
        .phoebeClickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 8.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        leadingIcon(iconTint)
        Text(
            text = label,
            color = labelColor,
            fontSize = 12.sp,
            fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (trailingChevron) {
            PhoebeIconView(
                icon = PhoebeIcon.ChevronRight,
                tint = if (accent) PhoebeUi.accentLight else PhoebeUi.mutedText,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@Composable
private fun SidebarSignOutIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val strokeWidth = (size.minDimension * 0.105f).coerceAtLeast(1.3f)
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        val w = size.width
        val h = size.height
        val doorPath = Path().apply {
            moveTo(w * 0.48f, h * 0.18f)
            lineTo(w * 0.22f, h * 0.18f)
            lineTo(w * 0.22f, h * 0.82f)
            lineTo(w * 0.48f, h * 0.82f)
        }
        drawPath(path = doorPath, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.44f, h * 0.50f),
            end = Offset(w * 0.84f, h * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
        val arrowPath = Path().apply {
            moveTo(w * 0.67f, h * 0.32f)
            lineTo(w * 0.85f, h * 0.50f)
            lineTo(w * 0.67f, h * 0.68f)
        }
        drawPath(path = arrowPath, color = tint, style = stroke)
    }
}
