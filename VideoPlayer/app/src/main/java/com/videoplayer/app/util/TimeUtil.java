package com.videoplayer.app.util;

import java.util.Locale;

/**
 * Utility methods for formatting time and file sizes.
 */
public final class TimeUtil {

    private TimeUtil() {}

    /** Format milliseconds as HH:MM:SS or MM:SS. */
    public static String formatDuration(long ms) {
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    /** Format bytes as human-readable size string. */
    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024f);
        if (bytes < 1024 * 1024 * 1024) return String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f));
        return String.format(Locale.US, "%.2f GB", bytes / (1024f * 1024f * 1024f));
    }

    /** Format bytes-per-second as human-readable speed string. */
    public static String formatSpeed(long bps) {
        return formatSize(bps) + "/s";
    }
}
