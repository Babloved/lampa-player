package com.brouken.player;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class PlaybackRequestTest {
    private static Intent launch(int size, int start, int seconds) {
        Bundle[] items = new Bundle[size];
        for (int i = 0; i < size; i++) {
            items[i] = new Bundle();
            items[i].putString("uri", "https://example.invalid/" + i);
            if (seconds >= 0) items[i].putInt("position_sec", seconds);
        }
        Bundle playlist = new Bundle();
        playlist.putParcelableArray("items", items);
        playlist.putInt("start_index", start);
        playlist.putString("title", "Series");
        playlist.putString("lampa_card", "123");
        playlist.putStringArray("headers", new String[]{"X-Test", "original", "orphan"});
        return new Intent(Intent.ACTION_VIEW).putExtra("playlist", playlist);
    }

    @Test public void acceptsPlaylistOnlyAndKeepsOriginalIndex() {
        PlaybackRequest request = PlaybackRequest.parse(launch(3, 2, 0));
        assertEquals("https://example.invalid/2", request.uri.toString());
        Intent report = request.report(false, 1320000, 2700000);
        assertEquals(2, report.getIntExtra("index", -1));
        assertEquals("123", report.getStringExtra("lampa_card"));
        assertEquals("user", report.getStringExtra("end_by"));
        assertArrayEquals(new int[]{-1, -1, 1320}, report.getIntArrayExtra("positions_sec"));
    }

    @Test public void explicitZeroAndShortOffsetsOverrideTopLevelPosition() {
        for (int seconds : new int[]{0, 1, 30, 31, 1320}) {
            Intent intent = launch(1, 0, seconds).putExtra("position", 777000);
            assertEquals(seconds * 1000L, PlaybackRequest.parse(intent).positionMs);
        }
        assertEquals(-1, PlaybackRequest.parse(launch(1, 0, -1)).positionMs);
        assertEquals(4567, PlaybackRequest.parse(launch(1, 0, -1).putExtra("position", 4567)).positionMs);
    }

    @Test public void completionUsesDurationAndFallsBackToPositionIfUnknown() {
        PlaybackRequest request = PlaybackRequest.parse(launch(1, 5, 0));
        Intent report = request.report(true, 2689000, 2700000);
        assertEquals(0, report.getIntExtra("index", -1));
        assertEquals("completion", report.getStringExtra("end_by"));
        assertEquals(2700, report.getIntExtra("position_sec", -1));
        assertArrayEquals(new int[]{2700}, report.getIntArrayExtra("positions_sec"));
        Intent unknown = request.report(true, 2689000, Long.MIN_VALUE);
        assertEquals(2689, unknown.getIntExtra("position_sec", -1));
        assertEquals(0, unknown.getIntExtra("duration_sec", -1));
    }

    @Test public void replacingRequestDoesNotCarryHeadersOrResult() {
        PlaybackRequest a = PlaybackRequest.parse(launch(1, 0, 25)
                .putExtra("headers", new String[]{"X-Test", "override"})
                .putExtra("return_result", true));
        assertEquals("override", a.headers.get("X-Test"));
        assertTrue(a.returnResult);
        PlaybackRequest b = PlaybackRequest.parse(new Intent(Intent.ACTION_VIEW, Uri.parse("https://other.invalid/b")));
        assertTrue(b.headers.isEmpty());
        assertNull(b.playlistTitle);
        assertFalse(b.apiAccess);
        assertFalse(b.returnResult);
        assertNull(b.report(false, 0, 0));
    }

    @Test public void launcherDoesNotInterruptAndSharedTextOpensVideo() {
        assertNull(PlaybackRequest.parse(new Intent(Intent.ACTION_MAIN)));
        Intent shared = new Intent(Intent.ACTION_SEND).setType("text/plain");
        assertNull(PlaybackRequest.parse(shared.putExtra(Intent.EXTRA_TEXT, "not a link")));
        assertNotNull(PlaybackRequest.parse(shared.putExtra(Intent.EXTRA_TEXT, "https://example.invalid/a")));
    }
}
