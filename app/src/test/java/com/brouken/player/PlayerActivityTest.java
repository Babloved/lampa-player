package com.brouken.player;

import android.app.Dialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;

import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.Tracks;
import androidx.media3.exoplayer.ExoPlaybackException;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PlayerActivityTest {
    private ActivityController<PlayerActivity> controller;
    private PlayerActivity activity;

    private ShadowActivity shadowOf(PlayerActivity owner) {
        return Shadow.extract(owner);
    }

    private Intent episode(String name, int seconds) {
        Bundle item = new Bundle();
        item.putString("uri", "file:///test/" + name + ".mkv");
        item.putInt("position_sec", seconds);
        Bundle list = new Bundle();
        list.putParcelableArray("items", new Bundle[]{item});
        list.putString("title", name);
        return new Intent(Intent.ACTION_VIEW).putExtra("playlist", list);
    }

    @Before public void open() {
        PreferenceManager.getDefaultSharedPreferences(RuntimeEnvironment.getApplication())
                .edit().putBoolean("firstRun", false).commit();
        controller = Robolectric.buildActivity(PlayerActivity.class, episode("A", 1320));
        activity = controller.create().start().resume().get();
    }

    @After public void close() {
        if (activity != null) controller.pause().stop().destroy();
    }

    @Test public void playlistOnlyDeliveryReplacesOldItemAndPosition() {
        assertEquals(1320000, PlayerActivity.player.getCurrentPosition());
        activity.onNewIntent(episode("B", 0));
        assertEquals(0, PlayerActivity.player.getCurrentPosition());
        assertEquals("file:///test/B.mkv", PlayerActivity.player.getCurrentMediaItem().localConfiguration.uri.toString());
        assertFalse(activity.isFinishing());
    }

    @Test public void temporaryPauseDoesNotReportButFinishDoes() {
        controller.pause();
        assertNull(shadowOf(activity).getResultIntent());
        controller.resume();
        activity.finish();
        Intent result = shadowOf(activity).getResultIntent();
        assertEquals("user", result.getStringExtra("end_by"));
        assertEquals(1320, result.getIntExtra("position_sec", -1));
    }

    @Test public void completionReportedBeforeDelayAndCannotFinishNewItem() {
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_ENDED);
        Intent result = shadowOf(activity).getResultIntent();
        assertEquals("completion", result.getStringExtra("end_by"));
        Runnable closeA = ReflectionHelpers.getField(activity, "pendingClose");
        activity.onNewIntent(episode("B", 15));
        closeA.run();
        assertFalse(activity.isFinishing());
        assertEquals(15000, PlayerActivity.player.getCurrentPosition());
        assertNull(shadowOf(activity).getResultIntent());
    }

    @Test public void completionSurvivesBackAndReturnResult() {
        activity.onNewIntent(episode("B", 25).putExtra("return_result", true));
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_ENDED);
        assertFalse(activity.isFinishing());
        activity.finish();
        Intent result = shadowOf(activity).getResultIntent();
        assertEquals("completion", result.getStringExtra("end_by"));
        assertEquals(25, result.getIntExtra("position_sec", -1));
        assertEquals("file:///test/B.mkv", result.getStringExtra("uri"));
    }

    @Test public void stopAndResumeRememberPositionAndPause() {
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_READY);
        PlayerActivity.player.pause();
        PlayerActivity.player.seekTo(1400000);
        controller.pause().stop();
        assertEquals(1400, shadowOf(activity).getResultIntent().getIntExtra("position_sec", -1));
        controller.restart().start().resume();
        listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_READY);
        assertEquals(1400000, PlayerActivity.player.getCurrentPosition());
        assertFalse(PlayerActivity.player.getPlayWhenReady());
    }

    private Runnable simulateTimeout() {
        // Keep ExoPlayer on a local fixture. Inject the network error into its listener.
        activity.mPrefs.mediaUri = Uri.parse("https://example.invalid/stream");
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_READY);
        PlayerActivity.player.stop();
        listener.onPlayerError(ExoPlaybackException.createForSource(new IOException(),
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT));
        return ReflectionHelpers.getField(activity, "pendingRetry");
    }

    @Test public void timeoutDoesNotRewindOrForcePlaybackAndReadyHidesSpinner() {
        Runnable retry = simulateTimeout();
        assertEquals(View.VISIBLE, activity.findViewById(R.id.loading).getVisibility());
        PlayerActivity.player.pause();
        retry.run();
        assertEquals(1320000, PlayerActivity.player.getCurrentPosition());
        assertFalse(PlayerActivity.player.getPlayWhenReady());
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_READY);
        assertEquals(View.GONE, activity.findViewById(R.id.loading).getVisibility());
        assertEquals(View.VISIBLE, activity.findViewById(R.id.exo_play_pause).getVisibility());
    }

    @Test public void lateRetryCannotReopenA() {
        Runnable retryA = simulateTimeout();
        activity.onNewIntent(episode("B", 37));
        PlayerActivity.player.stop();
        retryA.run();
        assertEquals("file:///test/B.mkv", PlayerActivity.player.getCurrentMediaItem().localConfiguration.uri.toString());
        assertEquals(37000, PlayerActivity.player.getCurrentPosition());
    }

    @Test public void restartRequiresExplicitConfirmation() {
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlayerError(ExoPlaybackException.createForSource(new IOException(),
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE));
        Dialog dialog = ReflectionHelpers.getField(activity, "sourceErrorDialog");
        assertTrue(dialog.isShowing());
        assertEquals(1320000, PlayerActivity.player.getCurrentPosition());
        dialog.findViewById(R.id.player_dialog_restart).performClick();
        assertEquals(0, PlayerActivity.player.getCurrentPosition());
        assertFalse(activity.isFinishing());
    }

    @Test public void newItemRestoresAttachedSurfaceAfterRepeatedLargeSeeks() {
        View original = activity.playerView.getVideoSurfaceView();
        Object parent = original.getParent();
        assertNotNull(parent);
        for (int i = 0; i < 20; i++) {
            View previous = activity.playerView.getVideoSurfaceView();
            activity.playerView.recreateVideoSurface();
            assertNull(previous.getParent());
            assertSame(parent, activity.playerView.getVideoSurfaceView().getParent());
        }
        activity.onNewIntent(episode("B", 15));
        assertSame(original, activity.playerView.getVideoSurfaceView());
        assertSame(parent, original.getParent());
    }

    @Test public void unsupportedAlternativeDoesNotBlockUsableVideoAndNoticeResets() {
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        Format video = new Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build();
        Tracks.Group usable = new Tracks.Group(new TrackGroup("good", video), false,
                new int[]{C.FORMAT_HANDLED}, new boolean[]{false});
        Tracks.Group bad = new Tracks.Group(new TrackGroup("bad", video), false,
                new int[]{C.FORMAT_UNSUPPORTED_SUBTYPE}, new boolean[]{false});
        listener.onTracksChanged(new Tracks(Arrays.asList(bad, usable)));
        assertNull(ReflectionHelpers.getField(activity, "formatNotice"));
        listener.onTracksChanged(new Tracks(Collections.singletonList(bad)));
        View notice = ReflectionHelpers.getField(activity, "formatNotice");
        assertNotNull(notice.getParent());
        assertEquals(0f, PlayerActivity.player.getVolume(), 0f);
        activity.onNewIntent(episode("B", 0));
        assertNull(notice.getParent());
        assertEquals(1f, PlayerActivity.player.getVolume(), 0f);
    }

    private Intent withReceiver(String name, int seconds) {
        Intent launch = episode(name, seconds);
        Intent receiver = new Intent("report." + name).setPackage(activity.getPackageName());
        launch.getBundleExtra("playlist").putParcelable("result_callback",
                PendingIntent.getBroadcast(activity, 0, receiver, PendingIntent.FLAG_MUTABLE));
        return launch;
    }

    @Test public void eachEpisodeOnlyReportsToItsOwnCallback() {
        activity.onNewIntent(withReceiver("B", 80));
        controller.pause().resume();
        activity.onNewIntent(withReceiver("C", 100));
        Player.Listener listener = ReflectionHelpers.getField(activity, "playerListener");
        listener.onPlaybackStateChanged(Player.STATE_ENDED);
        activity.finish();
        ShadowApplication app = Shadow.extract(activity.getApplication());
        int seen = 0;
        for (Intent report : app.getBroadcastIntents()) {
            if ("report.B".equals(report.getAction())) {
                assertEquals(0, seen++);
                assertEquals("user", report.getStringExtra("end_by"));
                assertEquals(80, report.getIntExtra("position_sec", -1));
            } else if ("report.C".equals(report.getAction())) {
                assertEquals(1, seen++);
                assertEquals("completion", report.getStringExtra("end_by"));
                assertEquals(100, report.getIntExtra("position_sec", -1));
            }
        }
        assertEquals(2, seen);
    }

    @Test public void zeroOverridesHistoryEvenForSameUri() {
        activity.mPrefs.updatePosition(1320000L);
        activity.onNewIntent(episode("A", 0));
        assertEquals(0, PlayerActivity.player.getCurrentPosition());
    }
}
