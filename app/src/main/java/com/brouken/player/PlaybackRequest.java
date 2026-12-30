package com.brouken.player;

import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** One launch. Discovery and delayed callbacks must never change the address of a Lampa report. */
final class PlaybackRequest {
    final Uri uri;
    final String type;
    final String apiTitle;
    final boolean apiAccess;
    final boolean returnResult;
    final long positionMs;
    final Map<String, String> headers = new HashMap<>();

    final Bundle item;
    final String playlistTitle;
    final PendingIntent callback;
    private final int index;
    private final int size;
    private final Bundle reportExtras = new Bundle();

    static PlaybackRequest parse(Intent intent) {
        if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text == null) return null;
            Uri uri = Uri.parse(text.trim());
            return uri.isAbsolute() ? new PlaybackRequest(uri, null, null) : null;
        }
        PlaybackRequest request = new PlaybackRequest(intent.getData(), intent.getType(), intent.getExtras());
        return request.uri == null ? null : request;
    }

    private PlaybackRequest(Uri data, String type, Bundle extras) {
        this.type = type;
        if (extras == null) extras = Bundle.EMPTY;
        Bundle playlist = extras.getBundle("playlist");
        if (BuildConfig.DEBUG && playlist == null && extras.getBoolean("demo_playlist") && data != null) {
            playlist = new Bundle();
            Bundle demo = new Bundle();
            demo.putString("episode_title", "Демо-серия 1");
            demo.putInt("season", 1);
            demo.putInt("episode", 1);
            demo.putInt("position_sec", extras.getInt("demo_pos", 0));
            playlist.putParcelableArray("items", new Bundle[]{demo});
        }
        Parcelable[] items = playlist == null ? null : playlist.getParcelableArray("items");
        size = items == null ? 0 : items.length;
        int start = playlist == null ? 0 : playlist.getInt("start_index", 0);
        index = start >= 0 && start < size ? start : 0;
        item = size > 0 && items[index] instanceof Bundle ? new Bundle((Bundle) items[index]) : null;
        String link = item == null ? null : item.getString("uri");
        uri = link == null || link.trim().isEmpty() ? data : Uri.parse(link);
        playlistTitle = item == null ? null : playlist.getString("title");
        Parcelable receiver = item == null ? null : playlist.getParcelable("result_callback");
        callback = receiver instanceof PendingIntent ? (PendingIntent) receiver : null;
        if (item != null) {
            for (String key : new String[]{"lampa_activity", "lampa_card"}) {
                String value = playlist.getString(key);
                if (value != null) reportExtras.putString(key, value);
            }
            readHeaders(playlist);
        }
        readHeaders(extras);
        apiTitle = extras.getString(PlayerActivity.API_TITLE);
        returnResult = extras.getBoolean(PlayerActivity.API_RETURN_RESULT);
        apiAccess = extras.containsKey(PlayerActivity.API_POSITION)
                || extras.containsKey(PlayerActivity.API_RETURN_RESULT)
                || extras.containsKey(PlayerActivity.API_SUBS)
                || extras.containsKey(PlayerActivity.API_SUBS_ENABLE);
        int seconds = item == null ? -1 : item.getInt("position_sec", -1);
        positionMs = seconds >= 0 ? seconds * 1000L : extras.getInt(PlayerActivity.API_POSITION, -1);
    }

    private void readHeaders(Bundle values) {
        String[] pairs = values.getStringArray("headers");
        if (pairs == null) return;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i] != null && pairs[i + 1] != null) {
                headers.put(pairs[i], pairs[i + 1]);
            }
        }
    }

    Intent report(boolean completed, long positionMs, long durationMs) {
        if (item == null) return null;
        long duration = Math.max(0, durationMs);
        long position = completed && duration > 0 ? duration : Math.max(0, positionMs);
        int seconds = (int) (position / 1000);
        int[] positions = new int[size];
        Arrays.fill(positions, -1);
        positions[index] = seconds;
        return new Intent()
                .putExtras(reportExtras)
                .putExtra("uri", uri.toString())
                .putExtra("index", index)
                .putExtra("position_sec", seconds)
                .putExtra("duration_sec", (int) (duration / 1000))
                .putExtra("positions_sec", positions)
                .putExtra("end_by", completed ? "completion" : "user");
    }
}
