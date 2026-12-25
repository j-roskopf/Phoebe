package com.phoebe.app

import app.cash.sqldelight.db.SqlDriver
import com.phoebe.app.data.DeletedPlaylistBackup
import com.phoebe.app.data.MediaSourcesRepository
import com.phoebe.app.data.PlaylistService
import com.phoebe.app.data.PlexClient
import com.phoebe.app.data.UserArtifactsRepository
import com.phoebe.app.domain.FilterSort
import com.phoebe.app.domain.MusicLibrary
import com.phoebe.app.domain.Playlist
import com.phoebe.app.domain.PlexServer
import com.phoebe.app.domain.SmartPlaylist
import com.phoebe.app.domain.TrackFilterSpec
import com.phoebe.app.platform.PlatformStorage
import com.phoebe.app.testing.albumTracksJson
import com.phoebe.app.testing.albumsJson
import com.phoebe.app.testing.artistsJson
import com.phoebe.app.testing.createdPlaylistJson
import com.phoebe.app.testing.identityJson
import com.phoebe.app.testing.minimalMp3Bytes
import com.phoebe.app.testing.newInMemoryPhoebeDatabase
import com.phoebe.app.testing.playlistTracksJson
import com.phoebe.app.testing.playlistsJson
import com.phoebe.app.testing.testHttpClient
import com.phoebe.app.testing.testPlexSession
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaylistDeleteUndoDesktopTest {
    @get:Rule
    val temp = TemporaryFolder()

    private var driver: SqlDriver? = null

    @Before
    fun storageRoot() {
        System.setProperty("phoebe.storage.root", temp.newFolder("kv").absolutePath)
    }

    @After
    fun cleanup() {
        driver?.close()
        driver = null
        System.clearProperty("phoebe.storage.root")
    }

    @Test
    fun deleteAndUndoLocalPlaylistRestoresPlaylistTracksAndPersistence() = runTest {
        val music = temp.newFolder("music")
        File(music, "alpha.mp3").writeBytes(minimalMp3Bytes())
        File(music, "beta.mp3").writeBytes(minimalMp3Bytes())

        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val http = testHttpClient(MockEngine { respond("", HttpStatusCode.NotFound) })
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        val playlistService = PlaylistService(catalog, storage)

        mediaSources.addLocalFolder(music.toURI().toString(), "Local MP3s")
        catalog.refreshAggregated(session = null)
        val tracks = catalog.catalog.value.tracksByParent.values.flatten().sortedBy { it.title }
        assertEquals(listOf("alpha", "beta"), tracks.map { it.title })

        val created = catalog.createLocalPlaylist("Road Trip", tracks)
        assertNotNull(created)
        catalog.awaitDatabaseIdle()

        val deleteResult = playlistService.deletePlaylist(session = null, playlist = created)
        assertTrue(deleteResult.deleted)
        val backup = assertIs<DeletedPlaylistBackup.Local>(deleteResult.backup)
        assertEquals(created.id, backup.playlist.id)
        assertEquals(listOf("alpha", "beta"), backup.tracks.map { it.title })
        assertTrue(catalog.catalog.value.playlists.none { it.id == created.id })
        catalog.awaitDatabaseIdle()

        val restoreResult = playlistService.restoreDeletedPlaylist(session = null, backup = backup)
        assertNotNull(restoreResult.playlist)
        assertEquals(created.id, restoreResult.playlist?.id)
        assertEquals("Road Trip", restoreResult.playlist?.title)
        assertEquals(
            listOf("alpha", "beta"),
            catalog.tracksForPlaylist(null, restoreResult.playlist!!).map { it.title },
        )
        catalog.awaitDatabaseIdle()

        val reopened = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        reopened.restoreCachedCatalog()
        val persistedPlaylist = reopened.catalog.value.playlists.firstOrNull { it.id == created.id }
        assertNotNull(persistedPlaylist)
        assertEquals("Road Trip", persistedPlaylist.title)
        assertEquals(2, persistedPlaylist.trackCount)
        assertEquals(
            listOf("alpha", "beta"),
            reopened.tracksForPlaylist(null, persistedPlaylist).map { it.title },
        )
    }

    @Test
    fun deleteAndUndoPlexPlaylistCapturesUncachedTracksAndRecreatesOnPlex() = runTest {
        var deletedPath: String? = null
        var recreatedTitle: String? = null
        var recreatedUri: String? = null
        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/library/sections/1/all" -> if (request.url.parameters["type"] == "10") {
                    respondJson(albumTracksJson())
                } else {
                    respondJson(artistsJson())
                }
                "/library/sections/1/albums" -> respondJson(albumsJson())
                "/playlists" -> when (request.method.value) {
                    "POST" -> {
                        recreatedTitle = request.url.parameters["title"]
                        recreatedUri = request.url.parameters["uri"]
                        respondJson(createdPlaylistJson(recreatedTitle ?: "Playlist One"))
                    }
                    else -> respondJson(playlistsJson(trackCount = 2, playlistThumb = "/playlists/p1/art"))
                }
                "/library/metadata/a1/children" -> respondJson(albumTracksJson())
                "/playlists/p1" -> if (request.method.value == "DELETE") {
                    deletedPath = request.url.encodedPath
                    respond("", HttpStatusCode.OK)
                } else {
                    respond("", HttpStatusCode.NotFound)
                }
                "/playlists/p1/items" -> respondJson(playlistTracksJson(listOf(101L, 102L)))
                "/playlists/p99/items" -> respondJson(restoredPlexPlaylistTracksJson())
                "/UserFavoriteItems/p1" -> respondJson("{}")
                "/identity" -> respondJson(identityJson())
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val http = testHttpClient(engine)
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        val playlistService = PlaylistService(catalog, storage)
        val session = testPlexSession()

        catalog.refreshAggregated(session)
        val playlist = catalog.catalog.value.playlists.single()
        assertTrue(catalog.catalog.value.tracksByParent[playlist.id].isNullOrEmpty())
        catalog.toggleFavoritePlaylist(session, playlist)
        val favoritedPlaylist = catalog.catalog.value.playlists.single()
        assertTrue(favoritedPlaylist.favorite)

        val deleteResult = playlistService.deletePlaylist(session, favoritedPlaylist)
        assertTrue(deleteResult.deleted)
        assertEquals("/playlists/p1", deletedPath)
        val backup = assertIs<DeletedPlaylistBackup.Remote>(deleteResult.backup)
        assertEquals(listOf("plex:t1", "plex:t2"), backup.tracks.map { it.id })
        assertTrue(catalog.catalog.value.playlists.none { it.id == playlist.id })

        val restoreResult = playlistService.restoreDeletedPlaylist(session, backup)
        val restored = assertNotNull(restoreResult.playlist)
        assertEquals("Playlist One", recreatedTitle)
        assertTrue(recreatedUri.orEmpty().endsWith("/library/metadata/t1,t2"))
        assertEquals("plex:p99", restored.id)
        assertTrue(restored.favorite)
        assertEquals(2, restored.trackCount)
        assertEquals(
            listOf("plex:t1", "plex:t2"),
            catalog.catalog.value.tracksByParent[restored.id].orEmpty().map { it.id },
        )
        assertEquals(
            listOf(201L, 202L),
            catalog.catalog.value.tracksByParent[restored.id].orEmpty().map { it.playlistItemId },
        )
        assertTrue(catalog.catalog.value.playlists.single { it.id == restored.id }.favorite)
    }

    @Test
    fun restorePlexPlaylistUsesOnlyServerConfirmedTracks() = runTest {
        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/library/sections/1/all" -> if (request.url.parameters["type"] == "10") {
                    respondJson(albumTracksJson())
                } else {
                    respondJson(artistsJson())
                }
                "/library/sections/1/albums" -> respondJson(albumsJson())
                "/playlists" -> when (request.method.value) {
                    "POST" -> respondJson(createdPlaylistJson("Playlist One"))
                    else -> respondJson(playlistsJson(trackCount = 2))
                }
                "/library/metadata/a1/children" -> respondJson(albumTracksJson())
                "/playlists/p1" -> if (request.method.value == "DELETE") {
                    respond("", HttpStatusCode.OK)
                } else {
                    respond("", HttpStatusCode.NotFound)
                }
                "/playlists/p1/items" -> respondJson(playlistTracksJson(listOf(101L, 102L)))
                "/playlists/p99/items" -> respondJson(playlistTracksJson(listOf(101L)))
                "/identity" -> respondJson(identityJson())
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val http = testHttpClient(engine)
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        val playlistService = PlaylistService(catalog, storage)
        val session = testPlexSession()

        catalog.refreshAggregated(session)
        val playlist = catalog.catalog.value.playlists.single()
        val deleteResult = playlistService.deletePlaylist(session, playlist)
        val backup = assertIs<DeletedPlaylistBackup.Remote>(deleteResult.backup)
        assertEquals(2, backup.tracks.size)

        val restoreResult = playlistService.restoreDeletedPlaylist(session, backup)
        val restored = assertNotNull(restoreResult.playlist)
        assertEquals("plex:p99", restored.id)
        assertEquals(1, restored.trackCount)
        assertEquals(
            listOf("plex:t1"),
            catalog.catalog.value.tracksByParent[restored.id].orEmpty().map { it.id },
        )
    }

    @Test
    fun restorePlexPlaylistRejectsDifferentServerSession() = runTest {
        var createCalls = 0
        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/library/sections/1/all" -> if (request.url.parameters["type"] == "10") {
                    respondJson(albumTracksJson())
                } else {
                    respondJson(artistsJson())
                }
                "/library/sections/1/albums" -> respondJson(albumsJson())
                "/playlists" -> when (request.method.value) {
                    "POST" -> {
                        createCalls += 1
                        respondJson(createdPlaylistJson("Playlist One"))
                    }
                    else -> respondJson(playlistsJson(trackCount = 2))
                }
                "/library/metadata/a1/children" -> respondJson(albumTracksJson())
                "/playlists/p1" -> if (request.method.value == "DELETE") {
                    respond("", HttpStatusCode.OK)
                } else {
                    respond("", HttpStatusCode.NotFound)
                }
                "/playlists/p1/items" -> respondJson(playlistTracksJson(listOf(101L, 102L)))
                "/identity" -> respondJson(identityJson())
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val http = testHttpClient(engine)
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        val playlistService = PlaylistService(catalog, storage)
        val session = testPlexSession()

        catalog.refreshAggregated(session)
        val deleteResult = playlistService.deletePlaylist(session, catalog.catalog.value.playlists.single())
        val backup = assertIs<DeletedPlaylistBackup.Remote>(deleteResult.backup)

        val otherSession = session.copy(
            selectedServer = PlexServer("other-server", "Other Plex", "https://other.example:32400", owned = true),
            selectedLibrary = MusicLibrary("2", "Other Music"),
        )
        val restoreResult = playlistService.restoreDeletedPlaylist(otherSession, backup)
        assertNull(restoreResult.playlist)
        assertEquals(0, createCalls)
        assertTrue(catalog.catalog.value.playlists.none { it.id == "plex:p99" })
    }

    @Test
    fun deleteAndUndoSmartPlaylistRestoresDefinitionAndCatalogEntry() = runTest {
        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val http = testHttpClient(MockEngine { respond("", HttpStatusCode.NotFound) })
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val userArtifacts = UserArtifactsRepository(db)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
            userArtifactsRepository = userArtifacts,
        )
        val playlistService = PlaylistService(catalog, storage)

        val smartPlaylist = SmartPlaylist(
            id = "${SmartPlaylist.IdPrefix}late-night",
            title = "Late Night",
            filter = TrackFilterSpec(),
            sort = FilterSort(),
            limit = 25,
            createdAtMs = 1_000L,
            updatedAtMs = 2_000L,
            enabled = true,
        )
        userArtifacts.upsertSmartPlaylist(smartPlaylist)
        catalog.refreshSmartPlaylists()
        assertTrue(catalog.catalog.value.playlists.any { it.id == smartPlaylist.id })

        val deleteResult = playlistService.deleteSmartPlaylist(smartPlaylist)
        assertTrue(deleteResult.deleted)
        val backup = assertIs<DeletedPlaylistBackup.Smart>(deleteResult.backup)
        assertEquals(smartPlaylist, backup.smartPlaylist)
        assertTrue(userArtifacts.smartPlaylists.value.none { it.id == smartPlaylist.id })
        assertTrue(catalog.catalog.value.playlists.none { it.id == smartPlaylist.id })

        val restoreResult = playlistService.restoreDeletedPlaylist(session = null, backup = backup)
        assertNotNull(restoreResult.playlist)
        assertEquals(smartPlaylist, userArtifacts.smartPlaylists.value.single())
        assertTrue(catalog.catalog.value.playlists.any { it.id == smartPlaylist.id && it.title == "Late Night" })
    }

    @Test
    fun deleteLikedSongsOrFailedPlexDeleteProducesNoUndoBackup() = runTest {
        val (db, sqlDriver) = newInMemoryPhoebeDatabase()
        driver = sqlDriver
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/library/sections/1/all" -> if (request.url.parameters["type"] == "10") {
                    respondJson(albumTracksJson())
                } else {
                    respondJson(artistsJson())
                }
                "/library/sections/1/albums" -> respondJson(albumsJson())
                "/playlists" -> respondJson(playlistsJson(trackCount = 2))
                "/library/metadata/a1/children" -> respondJson(albumTracksJson())
                "/playlists/p1" -> respond("server error", HttpStatusCode.InternalServerError)
                "/playlists/p1/items" -> respondJson(playlistTracksJson(listOf(101L, 102L)))
                "/identity" -> respondJson(identityJson())
                else -> respond("", HttpStatusCode.NotFound)
            }
        }
        val http = testHttpClient(engine)
        val storage = PlatformStorage()
        val mediaSources = MediaSourcesRepository(db, storage)
        val catalog = testCatalogRepository(
            plexClient = PlexClient.withoutResolver(http),
            database = db,
            storage = storage,
            httpClient = http,
            mediaSourcesRepository = mediaSources,
        )
        val playlistService = PlaylistService(catalog, storage)
        val session = testPlexSession()

        val likedResult = playlistService.deletePlaylist(
            session = session,
            playlist = Playlist(id = "plex:liked-songs", title = "Liked Songs", trackCount = 1),
        )
        assertFalse(likedResult.deleted)
        assertNull(likedResult.backup)

        catalog.refreshAggregated(session)
        val remotePlaylist = catalog.catalog.value.playlists.single()
        val failedResult = playlistService.deletePlaylist(session, remotePlaylist)
        assertFalse(failedResult.deleted)
        assertNull(failedResult.backup)
        assertTrue(catalog.catalog.value.playlists.any { it.id == remotePlaylist.id })
    }

    private fun restoredPlexPlaylistTracksJson(): String = """
        {
          "MediaContainer": {
            "Metadata": [
              {
                "ratingKey": "t1",
                "playlistItemID": 201,
                "title": "Playlist Song One",
                "grandparentTitle": "Artist One",
                "parentTitle": "Album One",
                "duration": 1000,
                "Media": [
                  { "Part": [ { "key": "/library/parts/t1/file.mp3", "file": "one.mp3" } ] }
                ]
              },
              {
                "ratingKey": "t2",
                "playlistItemID": 202,
                "title": "Playlist Song Two",
                "grandparentTitle": "Artist One",
                "parentTitle": "Album One",
                "duration": 2000,
                "Media": [
                  { "Part": [ { "key": "/library/parts/t2/file.mp3", "file": "two.mp3" } ] }
                ]
              }
            ]
          }
        }
    """.trimIndent()

    private fun MockRequestHandleScope.respondJson(content: String) = respond(
        content = content,
        status = HttpStatusCode.OK,
        headers = headersOf(HttpHeaders.ContentType, "application/json"),
    )
}
