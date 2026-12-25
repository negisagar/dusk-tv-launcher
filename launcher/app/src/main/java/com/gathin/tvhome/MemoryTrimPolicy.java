package com.gathin.tvhome;

import android.content.ComponentCallbacks2;

/**
 * Memory trim policy for Home: free heavyweight full-screen wallpaper art on moderate background
 * pressure while keeping the app tile list and small icon artwork warm until extreme pressure,
 * avoiding multi-second full grid rebuilds on ordinary returns from streaming apps.
 */
final class MemoryTrimPolicy {
    private MemoryTrimPolicy() {
    }

    static boolean shouldTrimWallpaper(int level, boolean homeStarted) {
        if (homeStarted) return false;
        return level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL;
    }

    static boolean shouldDropTiles(int level, boolean homeStarted) {
        if (homeStarted) return false;
        return level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL;
    }

    static boolean shouldRelease(int level, boolean homeStarted) {
        return shouldTrimWallpaper(level, homeStarted);
    }
}
