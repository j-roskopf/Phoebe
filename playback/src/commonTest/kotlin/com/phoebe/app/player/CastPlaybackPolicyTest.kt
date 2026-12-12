package com.phoebe.app.player

import com.phoebe.app.domain.Track
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CastPlaybackPolicyTest {
    @Test
    fun loadMessageBudgetStaysUnderCastProtocolLimit() {
        assertTrue(CAST_LOAD_MESSAGE_BYTE_BUDGET < CAST_PROTOCOL_MAX_MESSAGE_BYTES)
        assertEquals(64 * 1024, CAST_PROTOCOL_MAX_MESSAGE_BYTES)
        assertEquals(56 * 1024, CAST_LOAD_MESSAGE_BYTE_BUDGET)
    }

    @Test
    fun yesterdayOversizedQueueShrinksUnderByteBudget() {
        val itemCount = shrinkCastReceiverQueueItemCount(
            tailSize = 157,
            maxItems = 80,
            maxBytes = CAST_LOAD_MESSAGE_BYTE_BUDGET,
            estimatedBytesForCount = { count -> (121_698 * count) / 80 },
        )

        assertEquals(20, itemCount)
        assertTrue((121_698 * itemCount) / 80 <= CAST_LOAD_MESSAGE_BYTE_BUDGET)
    }

    @Test
    fun singleItemQueueIsKeptEvenWhenOverBudget() {
        assertEquals(
            1,
            shrinkCastReceiverQueueItemCount(
                tailSize = 1,
                estimatedBytesForCount = { 200_000 },
            ),
        )
    }

    @Test
    fun emptyTailProducesNoReceiverItems() {
        assertEquals(
            0,
            shrinkCastReceiverQueueItemCount(
                tailSize = 0,
                estimatedBytesForCount = { 0 },
            ),
        )
    }

    @Test
    fun receiverWindowLeavesTheFullDeviceQueueIntact() {
        val deviceQueue = List(16_000) { index ->
            Track(
                id = "track-$index",
                title = "Track $index",
                artist = "Artist",
                album = "Album",
                durationMs = 60_000L,
                streamUrl = "https://example.com/$index.mp3",
                downloadUrl = "",
            )
        }

        val middleWindow = castReceiverQueueWindow(deviceQueue, startIndex = 7_000)
        val tailWindow = castReceiverQueueWindow(deviceQueue, startIndex = 15_950)

        assertEquals(80, middleWindow.size)
        assertEquals("track-7000", middleWindow.first().id)
        assertEquals("track-7079", middleWindow.last().id)
        assertEquals(50, tailWindow.size)
        assertEquals("track-15950", tailWindow.first().id)
        assertEquals("track-15999", tailWindow.last().id)
        assertEquals(16_000, deviceQueue.size)
    }

    @Test
    fun unexpectedAndExternalSessionEndsDoNotAutoPlayLocalPlayback() {
        assertFalse(shouldRestoreLocalAfterCastSessionEnd(CastSessionDisconnectReason.Unexpected))
        assertFalse(shouldRestoreLocalAfterCastSessionEnd(CastSessionDisconnectReason.StoppedExternally))
        assertTrue(shouldRestoreLocalAfterCastSessionEnd(CastSessionDisconnectReason.UserRequested))

        assertFalse(shouldClearCastImmediatelyWithoutReconnect(CastSessionDisconnectReason.Unexpected))
        assertTrue(shouldClearCastImmediatelyWithoutReconnect(CastSessionDisconnectReason.StoppedExternally))
        assertTrue(shouldClearCastImmediatelyWithoutReconnect(CastSessionDisconnectReason.UserRequested))
    }

    @Test
    fun sessionEndErrorZeroWithoutExplicitStopIsTreatedAsUnexpected() {
        // Play Services / MediaRouter often reports error=0 on Doze, Wi-Fi, or route teardowns
        // where the receiver keeps playing. Never treat error=0 alone as a user disconnect.
        assertEquals(
            CastSessionDisconnectReason.Unexpected,
            castSessionDisconnectReason(
                endingSessionIntentionally = false,
                sessionEndError = CAST_SESSION_END_SUCCESS,
            ),
        )
        assertEquals(
            CastSessionDisconnectReason.UserRequested,
            castSessionDisconnectReason(
                endingSessionIntentionally = true,
                sessionEndError = 42,
            ),
        )
        assertEquals(
            CastSessionDisconnectReason.StoppedExternally,
            castSessionDisconnectReason(
                endingSessionIntentionally = false,
                sessionEndError = CAST_SESSION_END_SUCCESS,
                stoppedExternally = true,
            ),
        )
        assertEquals(
            CastSessionDisconnectReason.Unexpected,
            castSessionDisconnectReason(
                endingSessionIntentionally = false,
                sessionEndError = 42,
            ),
        )
    }

    @Test
    fun expectedHandoffDoesNotDeadlockWhenReceiverAdvancesPastIt() {
        assertEquals(
            CastHandoffSyncDecision.WaitForExpectedTrack,
            decideCastHandoffSyncAction(
                hasPendingLoad = true,
                hasExpectedHandoff = true,
                remoteMatchesExpected = false,
                elapsedSinceHandoffMs = CAST_EXPECTED_HANDOFF_GRACE_MS + 5_000L,
                remoteMatchesLaterTrackInWindow = true,
            ),
        )
        assertEquals(
            CastHandoffSyncDecision.WaitForExpectedTrack,
            decideCastHandoffSyncAction(
                hasPendingLoad = false,
                hasExpectedHandoff = true,
                remoteMatchesExpected = false,
                elapsedSinceHandoffMs = 2_000L,
                remoteMatchesLaterTrackInWindow = false,
            ),
        )
        assertEquals(
            CastHandoffSyncDecision.ClearExpectedAndProceed,
            decideCastHandoffSyncAction(
                hasPendingLoad = false,
                hasExpectedHandoff = true,
                remoteMatchesExpected = false,
                elapsedSinceHandoffMs = 2_000L,
                remoteMatchesLaterTrackInWindow = true,
            ),
        )
        assertEquals(
            CastHandoffSyncDecision.ClearExpectedAndProceed,
            decideCastHandoffSyncAction(
                hasPendingLoad = false,
                hasExpectedHandoff = true,
                remoteMatchesExpected = false,
                elapsedSinceHandoffMs = CAST_EXPECTED_HANDOFF_GRACE_MS,
                remoteMatchesLaterTrackInWindow = false,
            ),
        )
        assertEquals(
            CastHandoffSyncDecision.ClearExpectedAndProceed,
            decideCastHandoffSyncAction(
                hasPendingLoad = true,
                hasExpectedHandoff = true,
                remoteMatchesExpected = true,
                elapsedSinceHandoffMs = 100L,
            ),
        )
    }

    @Test
    fun emptyStatusAtEndOfReceiverWindowDoesNotClearCastStateWhenMoreSongsRemain() {
        assertFalse(
            shouldClearEmptyCastState(
                hasRemoteStatus = true,
                hasRemoteMedia = false,
                isCastConnected = true,
                hasPendingHandoff = false,
                hasMoreAppQueueItems = true,
                idleReason = CAST_IDLE_REASON_FINISHED,
            ),
        )
        assertFalse(
            shouldClearEmptyCastState(
                hasRemoteStatus = true,
                hasRemoteMedia = false,
                isCastConnected = true,
                hasPendingHandoff = false,
                hasMoreAppQueueItems = true,
                idleReason = CAST_IDLE_REASON_ERROR,
            ),
        )
        assertTrue(
            shouldClearEmptyCastState(
                hasRemoteStatus = true,
                hasRemoteMedia = false,
                isCastConnected = true,
                hasPendingHandoff = false,
                hasMoreAppQueueItems = false,
                idleReason = CAST_IDLE_REASON_FINISHED,
            ),
        )
        assertTrue(
            shouldClearEmptyCastState(
                hasRemoteStatus = true,
                hasRemoteMedia = false,
                isCastConnected = true,
                hasPendingHandoff = false,
                hasMoreAppQueueItems = true,
                idleReason = CAST_IDLE_REASON_NONE,
            ),
        )
    }

    @Test
    fun loadFailureRetriesSmallerQueueWhileSessionStaysConnected() {
        assertEquals(
            CastLoadFailureAction.RetrySmallerQueue,
            decideCastLoadFailureAction(sessionConnected = true, failedReceiverItemCount = 80),
        )
        assertEquals(40, nextCastLoadRetryItemCount(80))
        assertEquals(
            CastLoadFailureAction.HoldOnReceiver,
            decideCastLoadFailureAction(sessionConnected = true, failedReceiverItemCount = 1),
        )
        assertNull(nextCastLoadRetryItemCount(1))
        assertEquals(
            CastLoadFailureAction.RestoreLocal,
            decideCastLoadFailureAction(sessionConnected = false, failedReceiverItemCount = 1),
        )
    }

    @Test
    fun finishedTrackAdvancesReceiverInsteadOfReloadingWholeQueue() {
        assertEquals(
            CastIdleDecision.AdvanceReceiverQueue,
            decideCastIdleAction(
                playerState = CAST_PLAYER_STATE_IDLE,
                idleReason = CAST_IDLE_REASON_FINISHED,
                hasPendingHandoff = false,
                currentIndex = 4,
                lastAppIndex = 156,
                nextItemAlreadyOnReceiver = true,
                currentErrorRetryCount = 0,
            ),
        )
    }

    @Test
    fun finishedTrackLoadsNextWindowWhenReceiverQueueIsExhausted() {
        assertEquals(
            CastIdleDecision.LoadNextWindow(5),
            decideCastIdleAction(
                playerState = CAST_PLAYER_STATE_IDLE,
                idleReason = CAST_IDLE_REASON_FINISHED,
                hasPendingHandoff = false,
                currentIndex = 4,
                lastAppIndex = 156,
                nextItemAlreadyOnReceiver = false,
                currentErrorRetryCount = 0,
            ),
        )
    }

    @Test
    fun mediaErrorRetriesSurviveBufferingAndPlayingOnTheSameTrack() {
        assertEquals(
            1,
            mediaErrorRetryCountFor(
                currentTrackId = "plex:1",
                previousTrackId = "plex:1",
                previousCount = 1,
            ),
        )
        assertEquals(
            0,
            mediaErrorRetryCountFor(
                currentTrackId = "plex:2",
                previousTrackId = "plex:1",
                previousCount = 1,
            ),
        )
    }

    @Test
    fun idleErrorRetriesThenSkipsInsteadOfSilentlyStopping() {
        assertEquals(
            CastIdleDecision.RetryCurrent,
            decideCastIdleAction(
                playerState = CAST_PLAYER_STATE_IDLE,
                idleReason = CAST_IDLE_REASON_ERROR,
                hasPendingHandoff = false,
                currentIndex = 4,
                lastAppIndex = 156,
                nextItemAlreadyOnReceiver = true,
                currentErrorRetryCount = 0,
            ),
        )
        assertEquals(
            CastIdleDecision.SkipFailedTrack(5),
            decideCastIdleAction(
                playerState = CAST_PLAYER_STATE_IDLE,
                idleReason = CAST_IDLE_REASON_ERROR,
                hasPendingHandoff = false,
                currentIndex = 4,
                lastAppIndex = 156,
                nextItemAlreadyOnReceiver = true,
                currentErrorRetryCount = CAST_MEDIA_ERROR_MAX_RETRIES,
            ),
        )
    }

    @Test
    fun pendingHandoffIgnoresIdleFinishedSoAutoplayDoesNotRaceAReload() {
        assertEquals(
            CastIdleDecision.Ignore,
            decideCastIdleAction(
                playerState = CAST_PLAYER_STATE_IDLE,
                idleReason = CAST_IDLE_REASON_FINISHED,
                hasPendingHandoff = true,
                currentIndex = 4,
                lastAppIndex = 156,
                nextItemAlreadyOnReceiver = false,
                currentErrorRetryCount = 0,
            ),
        )
    }

    @Test
    fun skipUsesReceiverQueueWhenTheTargetIsAlreadyLoaded() {
        assertEquals(
            CastSkipDecision.AdvanceReceiverQueue,
            decideCastSkipAction(targetIndex = 5, queueSize = 157, targetAlreadyOnReceiver = true),
        )
        assertEquals(
            CastSkipDecision.LoadWindow(5),
            decideCastSkipAction(targetIndex = 5, queueSize = 157, targetAlreadyOnReceiver = false),
        )
        assertEquals(
            CastSkipDecision.None,
            decideCastSkipAction(targetIndex = 157, queueSize = 157, targetAlreadyOnReceiver = false),
        )
    }

    @Test
    fun castingWhilePlayingHandsOffTheSongPlayingNowNotTheRememberedQueue() {
        // Play an artist, skip ahead a few songs, then cast: the local player is where playback
        // actually is, so a queue left over from an earlier cast must not win.
        assertEquals(
            CastHandoffSource.LocalPlayer,
            decideCastHandoffSource(
                hasLocalQueue = true,
                isLocalPlaybackActive = true,
                hasRememberedCastQueue = true,
            ),
        )
    }

    @Test
    fun interruptedCastSessionResumesFromTheReceiverPositionNotThePausedLocalPlayer() {
        assertEquals(
            CastHandoffSource.RememberedCastQueue,
            decideCastHandoffSource(
                hasLocalQueue = true,
                isLocalPlaybackActive = false,
                hasRememberedCastQueue = true,
            ),
        )
    }

    @Test
    fun pausedLocalQueueStillCastsWhenNothingIsRemembered() {
        assertEquals(
            CastHandoffSource.LocalPlayer,
            decideCastHandoffSource(
                hasLocalQueue = true,
                isLocalPlaybackActive = false,
                hasRememberedCastQueue = false,
            ),
        )
        assertEquals(
            CastHandoffSource.None,
            decideCastHandoffSource(
                hasLocalQueue = false,
                isLocalPlaybackActive = false,
                hasRememberedCastQueue = false,
            ),
        )
    }
}
