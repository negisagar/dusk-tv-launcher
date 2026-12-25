package com.gathin.tvhome;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WallpaperRotationTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private File writeBytes(File dir, String name, int bytes) throws IOException {
        File f = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(new byte[bytes]);
        }
        return f;
    }

    @Test
    public void orderValidation() {
        assertTrue(WallpaperRotation.validOrder(WallpaperRotation.ORDER_SEQUENTIAL));
        assertTrue(WallpaperRotation.validOrder(WallpaperRotation.ORDER_SHUFFLE));
        assertFalse(WallpaperRotation.validOrder("random"));
        assertFalse(WallpaperRotation.validOrder(null));
    }

    @Test
    public void filtersCorruptOrInvalidVideosAndSortsResults() throws IOException {
        File dir = tmp.newFolder("videos");
        writeBytes(dir, "02-beta.mp4", 2048);
        writeBytes(dir, "01-alpha.mp4", 4096);
        writeBytes(dir, "03-corrupt.mp4", 512);
        writeBytes(dir, "notes.txt", 4096);

        List<File> videos = WallpaperRotation.videos(dir);
        assertEquals(2, videos.size());
        assertEquals("01-alpha.mp4", videos.get(0).getName());
        assertEquals("02-beta.mp4", videos.get(1).getName());
    }

    @Test
    public void chosenVideosHandlesSpecialAndNamedPicks() throws IOException {
        File dir = tmp.newFolder("picks");
        File a = writeBytes(dir, "01-leaves.mp4", 2048);
        File b = writeBytes(dir, "02-aquarium.mp4", 2048);
        List<File> col = Arrays.asList(a, b);

        assertNull(WallpaperRotation.chosenVideos(col, null, null));
        assertTrue(WallpaperRotation.chosenVideos(col, null, WallpaperRotation.CHOICE_NONE).isEmpty());
        assertTrue(WallpaperRotation.chosenVideos(col, null, WallpaperRotation.CHOICE_SCENIC).isEmpty());

        List<File> picked = WallpaperRotation.chosenVideos(col, null, "02-aquarium.mp4");
        assertNotNull(picked);
        assertEquals(1, picked.size());
        assertEquals("02-aquarium.mp4", picked.get(0).getName());
    }

    @Test
    public void shuffleBagCoversEveryItemWithoutImmediateRepeat() throws IOException {
        File dir = tmp.newFolder("bag");
        List<File> items = Arrays.asList(
                writeBytes(dir, "01-a.mp4", 2048),
                writeBytes(dir, "02-b.mp4", 2048),
                writeBytes(dir, "03-c.mp4", 2048),
                writeBytes(dir, "04-d.mp4", 2048)
        );
        Random rng = new Random(42L);
        String bag = "";
        String previous = "";
        Set<String> seenCycle = new HashSet<>();

        for (int i = 0; i < items.size() * 3; i++) {
            WallpaperRotation.BagPick res = WallpaperRotation.pickFromBag(items, previous, bag, rng);
            assertNotNull(res.picked);
            assertNotEquals("repeated immediately at step " + i, previous, res.picked.getName());
            previous = res.picked.getName();
            bag = res.remainingBag;
            seenCycle.add(previous);
            if ((i + 1) % items.size() == 0) {
                assertEquals("full cycle should visit all 4 items", 4, seenCycle.size());
                seenCycle.clear();
            }
        }
    }

    @Test
    public void dueIntervalAppliesTwoSecondDriftSlack() {
        long interval = 150_000L;
        assertTrue(WallpaperRotation.due(0L, 10_000L, interval));
        assertFalse(WallpaperRotation.due(10_000L, 10_000L + 140_000L, interval));
        assertTrue(WallpaperRotation.due(10_000L, 10_000L + 148_500L, interval));
        assertFalse(WallpaperRotation.due(10_000L, 200_000L, 0L));
    }
}
