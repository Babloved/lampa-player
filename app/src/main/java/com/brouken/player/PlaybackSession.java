package com.brouken.player;

import android.content.Intent;

import androidx.media3.common.PlaybackException;
import androidx.media3.datasource.HttpDataSource;

/** Main-thread state for a single video, independent of player recreation on Home / return. */
final class PlaybackSession {
    private static final long[] RETRY_DELAYS_MS = {300, 1500, 3000, 4500, 6000};

    final PlaybackRequest request;
    long positionMs;
    long durationMs;
    boolean completed;
    boolean recovering;
    private int retries;
    private long reportedPositionMs = -1;

    PlaybackSession(PlaybackRequest request, long savedPositionMs) {
        this.request = request;
        positionMs = request != null && request.positionMs >= 0
                ? request.positionMs : Math.max(0, savedPositionMs);
    }

    boolean hasPlaylist() {
        return request != null && request.item != null;
    }

    void capture(long position, long duration) {
        if (completed) return;
        // The player can report a placeholder zero while reopening a broken stream.
        if (!recovering) positionMs = Math.max(0, position);
        if (duration > 0) durationMs = duration;
    }

    Intent report(boolean completion) {
        if (!hasPlaylist() || completed) return null;
        if (completion) {
            completed = true;
            if (durationMs > 0) positionMs = durationMs;
        } else if (positionMs == reportedPositionMs) {
            return null;
        }
        reportedPositionMs = positionMs;
        return request.report(completion, positionMs, durationMs);
    }

    void ready() {
        retries = 0;
        recovering = false;
    }

    void manualRetry(boolean fromStart) {
        if (fromStart) positionMs = 0;
        retries = 0;
        recovering = true;
    }

    /** Negative means user action is required. Never rewind automatically. */
    long retryDelayMs(int code, Throwable cause, boolean network) {
        recovering = true;
        if (!network || retries >= RETRY_DELAYS_MS.length) return -1;
        switch (code) {
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
                if (!(cause instanceof HttpDataSource.InvalidResponseCodeException)) return -1;
                int status = ((HttpDataSource.InvalidResponseCodeException) cause).responseCode;
                if (status != 408 && status != 429 && (status < 500 || status >= 600)) return -1;
                break;
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:
            case PlaybackException.ERROR_CODE_IO_UNSPECIFIED:
                break;
            default:
                return -1;
        }
        return RETRY_DELAYS_MS[retries++];
    }
}
