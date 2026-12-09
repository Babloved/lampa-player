package com.brouken.player;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.media3.common.Format;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;

/**
 * Remembers which audio track ("озвучка") was chosen for a film or series.
 *
 * Lampa opens every episode as a separate launch with a different URL, so the player cannot rely
 * on its own state: the choice is stored per title and re-applied when the next episode loads.
 */
class TrackMemory {

    private static final String PREFS_NAME = "trackMemory";
    private static final String PREF_KEY_AUDIO = "audioTracks";
    private static final int MAX_ENTRIES = 100;

    /** Identifier of an audio track that survives a new file of the same release. */
    static final class Choice {
        final String id;
        final String language;
        final String label;
        final int index;

        Choice(String id, String language, String label, int index) {
            this.id = id;
            this.language = language;
            this.label = label;
            this.index = index;
        }

        @Override
        public String toString() {
            return "id=" + id + " language=" + language + " label=" + label + " index=" + index;
        }
    }

    private final SharedPreferences mSharedPreferences;

    TrackMemory(Context context) {
        mSharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    Choice recall(final String key) {
        if (key == null) {
            return null;
        }
        final JSONObject entry = read().optJSONObject(key);
        if (entry == null) {
            return null;
        }
        return new Choice(entry.optString("id", null),
                entry.optString("language", null),
                entry.optString("label", null),
                entry.optInt("index", -1));
    }

    void remember(final String key, final Format format, final int index) {
        if (key == null) {
            return;
        }
        final JSONObject all = read();
        try {
            final JSONObject entry = new JSONObject();
            if (format.id != null) {
                entry.put("id", format.id);
            }
            if (format.language != null) {
                entry.put("language", format.language);
            }
            if (format.label != null) {
                entry.put("label", format.label);
            }
            entry.put("index", index);
            entry.put("stamp", System.currentTimeMillis());
            all.put(key, entry);
            prune(all);
            mSharedPreferences.edit().putString(PREF_KEY_AUDIO, all.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private JSONObject read() {
        try {
            return new JSONObject(mSharedPreferences.getString(PREF_KEY_AUDIO, "{}"));
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** Keeps the store small: the oldest titles are dropped first. */
    private void prune(final JSONObject all) {
        while (all.length() > MAX_ENTRIES) {
            String oldestKey = null;
            long oldestStamp = Long.MAX_VALUE;
            final Iterator<String> keys = all.keys();
            while (keys.hasNext()) {
                final String key = keys.next();
                final JSONObject entry = all.optJSONObject(key);
                final long stamp = entry != null ? entry.optLong("stamp", 0) : 0;
                if (stamp < oldestStamp) {
                    oldestStamp = stamp;
                    oldestKey = key;
                }
            }
            if (oldestKey == null) {
                return;
            }
            all.remove(oldestKey);
        }
    }
}
