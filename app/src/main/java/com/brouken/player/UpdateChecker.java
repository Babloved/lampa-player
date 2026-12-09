package com.brouken.player;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks the project's GitHub releases for a newer build and downloads its APK.
 *
 * The player is normally opened per file (Lampa starts a new instance for every episode), so the
 * check is throttled and its result cached for the process: the dialog is offered once per file
 * open, not once per HTTP request.
 */
class UpdateChecker {

    private static final String TAG = "JustLampa";
    private static final String REPO = "Babloved/lampa-player";
    private static final String API_LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String API_RELEASES = "https://api.github.com/repos/" + REPO + "/releases?per_page=10";
    private static final String USER_AGENT = "LampaPlayer";
    /** GitHub is checked at most once a day; the result is stored across launches. */
    private static final long CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L;
    /** After a failed request do not hammer GitHub: retry in an hour. */
    private static final long RETRY_INTERVAL_MS = 60 * 60 * 1000L;
    private static final String PREFS = "update";
    private static final String KEY_SKIPPED = "skippedVersion";
    private static final String KEY_LAST_CHECK = "lastCheckAt";
    private static final String KEY_VERSION_CODE = "latestVersionCode";
    private static final String KEY_VERSION_LABEL = "latestVersionLabel";
    private static final String KEY_APK_URL = "latestApkUrl";
    private static final String KEY_SHA256 = "latestSha256";
    private static final String KEY_NOTES = "latestNotes";
    private static final Pattern DOTTED_VERSION = Pattern.compile("(\\d+)\\.(\\d+)");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final int MAX_NOTES_LENGTH = 400;

    private static volatile boolean sFetching;
    private static final java.util.List<Callback> sPending = new java.util.ArrayList<>();

    static final class UpdateInfo {
        final int versionCode;
        final String versionLabel;
        final String apkUrl;
        final String sha256;
        final String notes;

        UpdateInfo(int versionCode, String versionLabel, String apkUrl, String sha256, String notes) {
            this.versionCode = versionCode;
            this.versionLabel = versionLabel;
            this.apkUrl = apkUrl;
            this.sha256 = sha256;
            this.notes = notes;
        }
    }

    interface Callback {
        void onResult(UpdateInfo info);
    }

    interface ProgressListener {
        void onProgress(long done, long total);
    }

    private UpdateChecker() {
    }

    /**
     * Latest release, checked at most once a day. The result (or the last known one) is stored in
     * preferences, so opening the next episode costs no network request at all.
     */
    static void checkAsync(final Context context, final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        final SharedPreferences preferences = prefs(context);
        final long now = System.currentTimeMillis();
        if (now - preferences.getLong(KEY_LAST_CHECK, 0) < CHECK_INTERVAL_MS) {
            final UpdateInfo stored = loadStored(preferences);
            main.post(() -> callback.onResult(stored));
            return;
        }
        final boolean startFetch;
        synchronized (UpdateChecker.class) {
            sPending.add(callback);
            startFetch = !sFetching;
            if (startFetch) {
                sFetching = true;
            }
        }
        if (!startFetch) {
            // The running check will notify every queued callback when it finishes.
            return;
        }
        final Context appContext = context.getApplicationContext();
        new Thread(() -> {
            UpdateInfo info = null;
            try {
                info = fetchLatest();
                if (info != null) {
                    Log.i(TAG, "latest release " + info.versionLabel
                            + ", installed " + BuildConfig.VERSION_NAME);
                } else {
                    Log.i(TAG, "no GitHub release found");
                }
            } catch (Throwable t) {
                Log.w(TAG, "update check failed: " + t.getMessage());
            } finally {
                final java.util.List<Callback> pending;
                synchronized (UpdateChecker.class) {
                    pending = new java.util.ArrayList<>(sPending);
                    sPending.clear();
                    sFetching = false;
                }
                final SharedPreferences.Editor editor = prefs(appContext).edit();
                final long checkedAt = System.currentTimeMillis();
                if (info != null) {
                    editor.putLong(KEY_LAST_CHECK, checkedAt);
                    editor.putInt(KEY_VERSION_CODE, info.versionCode);
                    editor.putString(KEY_VERSION_LABEL, info.versionLabel);
                    editor.putString(KEY_APK_URL, info.apkUrl);
                    editor.putString(KEY_SHA256, info.sha256);
                    editor.putString(KEY_NOTES, info.notes);
                } else {
                    // Keep the last known release in store, but retry sooner than in a day.
                    editor.putLong(KEY_LAST_CHECK,
                            checkedAt - CHECK_INTERVAL_MS + RETRY_INTERVAL_MS);
                }
                editor.apply();
                final UpdateInfo result = info != null ? info : loadStored(prefs(appContext));
                main.post(() -> {
                    for (Callback queued : pending) {
                        queued.onResult(result);
                    }
                });
            }
        }, "update-check").start();
    }

    private static UpdateInfo loadStored(final SharedPreferences preferences) {
        final int code = preferences.getInt(KEY_VERSION_CODE, -1);
        final String label = preferences.getString(KEY_VERSION_LABEL, null);
        final String url = preferences.getString(KEY_APK_URL, null);
        if (code < 0 || label == null || url == null) {
            return null;
        }
        return new UpdateInfo(code, label, url,
                preferences.getString(KEY_SHA256, null),
                preferences.getString(KEY_NOTES, ""));
    }

    static boolean isNewer(final UpdateInfo info) {
        return info != null && info.versionCode > installedVersionCode();
    }

    /** Version of the running build, e.g. "0.221-pcm" → 221. */
    static int installedVersionCode() {
        return versionCodeFrom(BuildConfig.VERSION_NAME);
    }

    static String installedVersion() {
        return BuildConfig.VERSION_NAME;
    }

    static void skip(final Context context, final UpdateInfo info) {
        if (info == null || info.versionLabel == null) {
            return;
        }
        prefs(context).edit().putString(KEY_SKIPPED, info.versionLabel).apply();
    }

    static boolean isSkipped(final Context context, final UpdateInfo info) {
        return info != null && info.versionLabel != null
                && info.versionLabel.equals(prefs(context).getString(KEY_SKIPPED, null));
    }

    // Downloading and installing.

    private static SharedPreferences prefs(final Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static File updatesDir(final Context context) {
        return new File(context.getCacheDir(), "updates");
    }

    /**
     * Downloads the release APK into the app cache and verifies it: package name and, when the
     * release provides one, the SHA-256 digest from the GitHub asset metadata.
     */
    static File download(final Context context, final UpdateInfo info,
                         final ProgressListener listener) throws IOException {
        final File dir = updatesDir(context);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Не удалось создать каталог для загрузки");
        }
        final File apk = new File(dir, "update.apk");
        if (apk.exists() && !apk.delete()) {
            Log.w(TAG, "old update apk could not be deleted");
        }
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(info.apkUrl).openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(30000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            final int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub вернул HTTP " + code);
            }
            final long total = connection.getContentLengthLong();
            final MessageDigest digest = sha256Digest();
            try (InputStream in = new BufferedInputStream(connection.getInputStream());
                 FileOutputStream out = new FileOutputStream(apk)) {
                final byte[] buffer = new byte[64 * 1024];
                long done = 0;
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    if (digest != null) {
                        digest.update(buffer, 0, read);
                    }
                    done += read;
                    if (listener != null) {
                        listener.onProgress(done, total);
                    }
                }
            }
            if (digest != null && info.sha256 != null) {
                final String actual = toHex(digest.digest());
                if (!actual.equalsIgnoreCase(info.sha256)) {
                    apk.delete();
                    throw new IOException("Контрольная сумма APK не совпадает");
                }
            }
            if (!isValidUpdate(context, apk, info)) {
                apk.delete();
                throw new IOException("Скачанный файл не является APK этого приложения");
            }
            return apk;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    static boolean canInstall(final Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                || context.getPackageManager().canRequestPackageInstalls();
    }

    static void openUnknownSourcesSettings(final Context context) {
        try {
            final Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.getPackageName()));
            context.startActivity(intent);
        } catch (Exception e) {
            try {
                context.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            } catch (Exception ignored) {
                Log.w(TAG, "cannot open unknown sources settings: " + e.getMessage());
            }
        }
    }

    /** Hands the downloaded APK to the system package installer. */
    static void install(final Context context, final File apk) {
        final Uri uri = FileProvider.getUriForFile(context,
                context.getPackageName() + ".fileprovider", apk);
        final Intent intent = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    /** The downloaded file must be this app and not older than the release it claims to be. */
    private static boolean isValidUpdate(final Context context, final File apk, final UpdateInfo info) {
        try {
            final PackageInfo archive = context.getPackageManager()
                    .getPackageArchiveInfo(apk.getAbsolutePath(), 0);
            return archive != null
                    && context.getPackageName().equals(archive.packageName)
                    && archive.versionCode >= info.versionCode;
        } catch (Throwable t) {
            return false;
        }
    }

    private static MessageDigest sha256Digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }

    private static String toHex(final byte[] bytes) {
        final StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            builder.append(String.format(Locale.ROOT, "%02x", b));
        }
        return builder.toString();
    }

    // GitHub API.

    private static UpdateInfo fetchLatest() throws IOException, JSONException {
        JSONObject release = getJsonObject(API_LATEST);
        if (release == null) {
            // "latest" is 404 when every release is a draft or prerelease.
            final JSONArray releases = getJsonArray(API_RELEASES);
            if (releases != null) {
                for (int i = 0; i < releases.length(); i++) {
                    final JSONObject candidate = releases.optJSONObject(i);
                    if (candidate == null || candidate.optBoolean("draft")
                            || candidate.optBoolean("prerelease")) {
                        continue;
                    }
                    if (findApkAsset(candidate) != null) {
                        release = candidate;
                        break;
                    }
                }
            }
        }
        if (release == null) {
            return null;
        }
        final JSONObject asset = findApkAsset(release);
        if (asset == null) {
            return null;
        }
        final String tag = release.optString("tag_name", "");
        final int code = versionCodeFrom(tag);
        if (code < 0) {
            return null;
        }
        final String url = asset.optString("browser_download_url", null);
        if (url == null || url.length() == 0) {
            return null;
        }
        return new UpdateInfo(code, versionLabel(tag), url, digestOf(asset), notesOf(release));
    }

    private static JSONObject findApkAsset(final JSONObject release) {
        final JSONArray assets = release.optJSONArray("assets");
        if (assets == null) {
            return null;
        }
        for (int i = 0; i < assets.length(); i++) {
            final JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            final String name = asset.optString("name", "");
            if (name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                return asset;
            }
        }
        return null;
    }

    private static String digestOf(final JSONObject asset) {
        final String digest = asset.optString("digest", "");
        if (digest.startsWith("sha256:")) {
            return digest.substring("sha256:".length()).trim();
        }
        return null;
    }

    private static String notesOf(final JSONObject release) {
        String notes = release.optString("body", "");
        if (notes == null) {
            return "";
        }
        notes = notes.trim();
        if (notes.length() > MAX_NOTES_LENGTH) {
            notes = notes.substring(0, MAX_NOTES_LENGTH) + "…";
        }
        return notes;
    }

    private static String versionLabel(final String tag) {
        final String label = tag == null ? "" : tag.trim();
        return label.replaceFirst("^[vV]", "");
    }

    /** "0.221" → 221; "v1.5" → 1000005; "v221" → 221. */
    private static int versionCodeFrom(final String text) {
        if (text == null) {
            return -1;
        }
        final Matcher dotted = DOTTED_VERSION.matcher(text);
        if (dotted.find()) {
            try {
                final int major = Integer.parseInt(dotted.group(1));
                final int minor = Integer.parseInt(dotted.group(2));
                return major == 0 ? minor : major * 1_000_000 + minor;
            } catch (NumberFormatException ignored) {
                // Fall through to the plain number.
            }
        }
        final Matcher digits = DIGITS.matcher(text);
        int last = -1;
        while (digits.find()) {
            try {
                last = Integer.parseInt(digits.group());
            } catch (NumberFormatException ignored) {
            }
        }
        return last;
    }

    private static JSONObject getJsonObject(final String url) throws IOException, JSONException {
        final String body = get(url);
        return body == null ? null : new JSONObject(body);
    }

    private static JSONArray getJsonArray(final String url) throws IOException, JSONException {
        final String body = get(url);
        return body == null ? null : new JSONArray(body);
    }

    private static String get(final String url) throws IOException {
        final HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            final int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                if (code != HttpURLConnection.HTTP_NOT_FOUND) {
                    Log.w(TAG, "GitHub API " + url + " -> HTTP " + code);
                }
                return null;
            }
            try (InputStream in = connection.getInputStream()) {
                return readAll(in);
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String readAll(final InputStream in) throws IOException {
        final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        final byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
