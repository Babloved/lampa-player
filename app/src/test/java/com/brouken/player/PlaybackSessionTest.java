package com.brouken.player;

import android.content.Intent;
import android.os.Bundle;

import androidx.media3.common.PlaybackException;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class PlaybackSessionTest {
    private static final int TIMEOUT = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT;

    private PlaybackSession launch(int seconds) {
        Bundle item = new Bundle();
        item.putString("uri", "https://example.invalid/stream");
        if (seconds >= 0) item.putInt("position_sec", seconds);
        Bundle playlist = new Bundle();
        playlist.putParcelableArray("items", new Bundle[]{item});
        PlaybackRequest request = PlaybackRequest.parse(new Intent().putExtra("playlist", playlist));
        return new PlaybackSession(request, 1320000);
    }

    @Test public void onlyMissingPositionUsesLocalHistory() {
        assertEquals(1320000, launch(-1).positionMs);
        assertEquals(0, launch(0).positionMs);
        assertEquals(30000, launch(30).positionMs);
    }

    @Test public void timeoutKeepsProgressUntilReadyAndIsBounded() {
        PlaybackSession session = launch(-1);
        session.capture(1320000, 2700000);
        for (long delay : new long[]{300, 1500, 3000, 4500, 6000, -1}) {
            assertEquals(delay, session.retryDelayMs(TIMEOUT, null, true));
            session.capture(0, -1);
            assertEquals(1320000, session.positionMs);
            assertEquals(2700000, session.durationMs);
        }
        session.ready();
        assertFalse(session.recovering);
        session.capture(1380000, 2700000);
        assertEquals(300, session.retryDelayMs(TIMEOUT, null, true));
        assertEquals(1380000, session.positionMs);
    }

    @Test public void manualRetryIsDistinctFromExplicitRestart() {
        PlaybackSession session = launch(-1);
        assertEquals(-1, session.retryDelayMs(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE, null, true));
        session.manualRetry(false);
        assertTrue(session.recovering);
        assertEquals(1320000, session.positionMs);
        session.manualRetry(true);
        assertEquals(0, session.positionMs);
    }

    @Test public void localAndPermanentErrorsDoNotLoop() {
        assertEquals(-1, launch(-1).retryDelayMs(TIMEOUT, null, false));
        assertEquals(-1, launch(-1).retryDelayMs(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, null, true));
    }

    @Test public void completionIsFinalEvenIfPlayerIsReleased() {
        PlaybackSession session = launch(-1);
        session.capture(2699900, 2700000);
        Intent report = session.report(true);
        session.capture(0, 0);
        assertEquals(2700, report.getIntExtra("position_sec", -1));
        assertEquals(2700000, session.positionMs);
        assertNull(session.report(false));
        assertNull(session.report(true));
    }

    @Test public void backgroundAndExitCannotDuplicateProgress() {
        PlaybackSession session = launch(-1);
        assertNotNull(session.report(false));
        assertNull(session.report(false));
        session.capture(1340000, 2700000);
        assertNotNull(session.report(false));
        assertNotNull(session.report(true));
        assertNull(session.report(false));
    }
}
