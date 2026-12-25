package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LayoutAndConfigTest {

    @Test
    public void bannerAspectRatioRejectsSmallSquareBanners() {
        assertTrue(AppAdapter.isBannerShaped(0, 0));
        assertTrue(AppAdapter.isBannerShaped(320, 180));
        assertTrue(AppAdapter.isBannerShaped(140, 100));
        assertFalse(AppAdapter.isBannerShaped(64, 64));
        assertFalse(AppAdapter.isBannerShaped(128, 128));
        assertFalse(AppAdapter.isBannerShaped(139, 100));
    }

    @Test
    public void cornerRadiusAndTileSizingScaleProportionally() {
        assertEquals(32f, AppAdapter.cornerRadius(400, 2f), 0.01f);
        assertEquals(32f, AppAdapter.cornerRadius(360, 2f), 0.01f);
        assertEquals(16f, AppAdapter.cornerRadius(180, 2f), 0.01f);

        int fiveColW = AppAdapter.tileWidthPx(1720, 5, 2f);
        assertTrue("5-column tile shrinks cleanly below 180dp", fiveColW > 160 && fiveColW < 360);
        assertEquals(Math.round(fiveColW * 101f / 180f), AppAdapter.tileHeightPx(fiveColW));
    }

    @Test
    public void dockSlotsPreserveEmptySlotsAndFocusBounds() {
        assertEquals(2, DockSlots.empty(3, 5, 10, false));
        assertEquals(0, DockSlots.empty(3, 5, 10, true));
        assertEquals(0, DockSlots.empty(5, 5, 10, false));
        assertEquals(2, DockSlots.focusable(4, 3, 2));
        assertEquals(6, DockSlots.focusable(6, 3, 2));

        Set<String> dock = new HashSet<>(Arrays.asList("yt", "nf"));
        List<String> reordered = DockSlots.dockFirst(Arrays.asList("yt", "gridA", "nf", "gridB"), 3, dock);
        assertEquals(Arrays.asList("yt", "nf", "gridA", "gridB"), reordered);
        assertEquals(2, DockSlots.dockCount(Arrays.asList("yt", "gridA", "nf", "gridB"), 3, dock));
    }

    @Test
    public void orderEncodeDecodeRoundtripAndValidation() {
        Order order = new Order("yt,nf", Arrays.asList("com.a/.Main", "com.b/.Main", "com.c/.Main"), 2);
        String encoded = Order.encode(order);
        Order decoded = Order.decode(encoded);

        assertNotNull(decoded);
        assertEquals("yt,nf", decoded.dock);
        assertEquals(2, decoded.docked);
        assertEquals(order.keys, decoded.keys);

        Map<String, Integer> ranks = Order.ranks(decoded, Arrays.asList("yt", "nf"));
        assertEquals(Integer.valueOf(0), ranks.get("com.a/.Main"));
        assertTrue(Order.compare(ranks, "com.a/.Main", "com.b/.Main") < 0);
        assertTrue(Order.compare(ranks, "com.a/.Main", "com.unknown/.Main") < 0);
        assertTrue(Order.ranks(decoded, Collections.singletonList("yt")).isEmpty());

        assertNull(Order.decode("wrong-header\ndock yt\n"));
        assertNull(Order.decode("tvhome-order 1\ndock yt\ndocked -1\n"));
        assertNull(Order.decode("tvhome-order 1\ndock yt\ncom.a/.Main\ncom.a/.Main\n"));
    }

    @Test
    public void configParsingAndOpenOnStartRules() {
        Map<String, String> map = Config.packageMap(Arrays.asList(
                "org.smarttube.stable=YouTube",
                "bad-entry-without-equals",
                "=missingpkg",
                "pkgonly=",
                "org.smarttube.stable=YouTube HD"
        ));
        assertEquals(1, map.size());
        assertEquals("YouTube HD", map.get("org.smarttube.stable"));

        assertEquals(Config.GLOW_HORIZON, Config.glowStyle(" HORIZON "));
        assertEquals(Config.GLOW_RADIAL, Config.glowStyle("other"));
        assertEquals(Config.GLASS_SILK, Config.glassStyle("Silk"));
        assertEquals(Config.GLASS_DEFAULT, Config.glassStyle("unknown"));
        assertTrue(Config.settingsChanged(1L, 2L));

        assertTrue(OpenOnStart.due(5, 4, "com.netflix.ninja", "com.gathin.tvhome"));
        assertFalse(OpenOnStart.due(5, 5, "com.netflix.ninja", "com.gathin.tvhome"));
        assertFalse(OpenOnStart.due(5, 4, "com.gathin.tvhome", "com.gathin.tvhome"));
        assertTrue(OpenOnStart.opensNow(false, 1000L, 1000L));
        assertFalse(OpenOnStart.opensNow(false, 999L, 1000L));
    }
}
