package com.videoplayer.app.util;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Central access point for all app preferences.
 */
public final class PreferenceUtil {

    private static final String PREFS_NAME = "vp_prefs";

    private static final String KEY_BACKGROUND_PLAYBACK = "background_playback";
    private static final String KEY_DECODER = "decoder";
    private static final String KEY_DOWNLOAD_PATH = "download_path";
    private static final String KEY_RESUME_PREFIX = "resume_";
    private static final String KEY_BUFFER_MIN_MS = "buffer_min_ms";
    private static final String KEY_BUFFER_MAX_MS = "buffer_max_ms";
    private static final String KEY_CACHE_SIZE_MB = "cache_size_mb";

    private PreferenceUtil() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isBackgroundPlaybackEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_BACKGROUND_PLAYBACK, true);
    }

    public static void setBackgroundPlayback(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_BACKGROUND_PLAYBACK, enabled).apply();
    }

    /** Returns "auto", "hardware", or "software" */
    public static String getDecoder(Context ctx) {
        return prefs(ctx).getString(KEY_DECODER, "auto");
    }

    public static void setDecoder(Context ctx, String decoder) {
        prefs(ctx).edit().putString(KEY_DECODER, decoder).apply();
    }

    public static String getDownloadPath(Context ctx) {
        return prefs(ctx).getString(KEY_DOWNLOAD_PATH, "");
    }

    public static void setDownloadPath(Context ctx, String path) {
        prefs(ctx).edit().putString(KEY_DOWNLOAD_PATH, path).apply();
    }

    public static long getResumePosition(Context ctx, String videoId) {
        return prefs(ctx).getLong(KEY_RESUME_PREFIX + videoId, 0);
    }

    public static void saveResumePosition(Context ctx, String videoId, long posMs) {
        prefs(ctx).edit().putLong(KEY_RESUME_PREFIX + videoId, posMs).apply();
    }

    public static int getBufferMinMs(Context ctx) {
        return prefs(ctx).getInt(KEY_BUFFER_MIN_MS, 15000);
    }

    public static int getBufferMaxMs(Context ctx) {
        return prefs(ctx).getInt(KEY_BUFFER_MAX_MS, 50000);
    }

    public static int getCacheSizeMb(Context ctx) {
        return prefs(ctx).getInt(KEY_CACHE_SIZE_MB, 512);
    }
}
