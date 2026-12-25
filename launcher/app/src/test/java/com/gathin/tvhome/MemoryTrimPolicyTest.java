package com.gathin.tvhome;

import android.content.ComponentCallbacks2;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MemoryTrimPolicyTest {

    @Test
    public void keepsEverythingWhileHomeIsStarted() {
        int[] levels = {
                ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN,
                ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE,
                ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW,
                ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL,
                ComponentCallbacks2.TRIM_MEMORY_BACKGROUND,
                ComponentCallbacks2.TRIM_MEMORY_MODERATE,
                ComponentCallbacks2.TRIM_MEMORY_COMPLETE
        };
        for (int level : levels) {
            assertFalse("wallpaper trim level " + level, MemoryTrimPolicy.shouldTrimWallpaper(level, true));
            assertFalse("tile drop level " + level, MemoryTrimPolicy.shouldDropTiles(level, true));
            assertFalse("shouldRelease level " + level, MemoryTrimPolicy.shouldRelease(level, true));
        }
    }

    @Test
    public void ordinaryAppSwitchKeepsTilesWarmWhileFreeingWallpaper() {
        assertFalse(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN, false));
        assertFalse(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN, false));

        assertTrue(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND, false));
        assertFalse(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND, false));

        assertTrue(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_MODERATE, false));
        assertFalse(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_MODERATE, false));

        assertTrue(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW, false));
        assertFalse(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW, false));
    }

    @Test
    public void dropsTilesOnlyUnderCriticalOrCompleteMemoryPressure() {
        assertTrue(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_COMPLETE, false));
        assertTrue(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_COMPLETE, false));

        assertTrue(MemoryTrimPolicy.shouldTrimWallpaper(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL, false));
        assertTrue(MemoryTrimPolicy.shouldDropTiles(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL, false));
    }
}
