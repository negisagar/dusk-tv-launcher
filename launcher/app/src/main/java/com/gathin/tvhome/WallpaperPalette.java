package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;

/**
 * Perceptual dark-room palette derived off the UI thread from the active wallpaper poster or still.
 * Produces restrained colors safe for a 65" TV: a soft tinted glass rim highlight, a muted horizon
 * atmosphere color, and a deep charcoal scrim tint so overlays breathe the wallpaper's warmth/coolness.
 */
final class WallpaperPalette {
    private static final String PREFS = "wallpaper_harmony";
    private static final String KEY_RIM = "rim_accent";
    private static final String KEY_AMBIENT = "ambient_color";
    private static final String KEY_SCRIM = "scrim_color";

    static final WallpaperPalette DEFAULT = new WallpaperPalette(0xFFEAF0F8, 0xFF3E5066, 0xFF111520);

    final int rimAccent;
    final int ambientColor;
    final int scrimColor;

    WallpaperPalette(int rimAccent, int ambientColor, int scrimColor) {
        this.rimAccent = rimAccent;
        this.ambientColor = ambientColor;
        this.scrimColor = scrimColor;
    }

    static WallpaperPalette fromBitmap(Bitmap bitmap) {
        if (bitmap == null || bitmap.getWidth() <= 0 || bitmap.getHeight() <= 0) return DEFAULT;
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        int cols = Math.min(32, w);
        int rows = Math.min(18, h);
        float[] weight = new float[24];
        float[] satSum = new float[24];
        float[] valSum = new float[24];
        float[] hsv = new float[3];
        float totalChroma = 0f;
        double sumR = 0, sumG = 0, sumB = 0;
        int samples = 0;

        for (int ry = 0; ry < rows; ry++) {
            int y = (int) ((ry + 0.5f) * h / rows);
            float wy = (ry >= rows / 6 && ry <= rows * 5 / 6) ? 1.25f : 0.75f;
            for (int rx = 0; rx < cols; rx++) {
                int x = (int) ((rx + 0.5f) * w / cols);
                int p = bitmap.getPixel(x, y);
                int r = Color.red(p);
                int g = Color.green(p);
                int b = Color.blue(p);
                sumR += r;
                sumG += g;
                sumB += b;
                samples++;

                Color.colorToHSV(p, hsv);
                float sat = hsv[1];
                float val = hsv[2];
                if (val < 0.08f || sat < 0.07f) continue;

                // Favor balanced mid-tones; avoid blown highlights and harsh primary extremes taking over.
                float midBrightness = 1f - Math.min(1f, Math.abs(val - 0.52f) * 1.15f);
                float wSample = (float) Math.pow(sat, 1.15) * (0.4f + 0.6f * midBrightness) * wy;
                int bin = ((int) (hsv[0] / 15f)) % 24;
                weight[bin] += wSample;
                satSum[bin] += sat * wSample;
                valSum[bin] += val * wSample;
                totalChroma += wSample;
            }
        }

        if (samples == 0 || totalChroma < 1.2f) {
            // Nearly monochrome/silver scene: derive cool-neutral tonal values from mean luminance.
            int mean = samples == 0 ? 0xFF8892A0 : Color.rgb((int) (sumR / samples), (int) (sumG / samples), (int) (sumB / samples));
            Color.colorToHSV(mean, hsv);
            float hue = hsv[1] > 0.03f ? hsv[0] : 216f;
            return buildFromHue(hue, 0.16f);
        }

        int best = 0;
        for (int i = 1; i < 24; i++) {
            if (weight[i] > weight[best]) best = i;
        }
        // Circular neighborhood blend (+-15 deg) for natural hue stability across scenes.
        int prev = (best + 23) % 24;
        int next = (best + 1) % 24;
        float bestW = weight[best];
        float avgSat = satSum[best] / Math.max(0.001f, bestW);
        float hue = best * 15f + 7.5f;
        float neighborBias = (weight[next] - weight[prev]) / Math.max(0.001f, bestW + weight[next] + weight[prev]);
        hue = (hue + neighborBias * 10f + 360f) % 360f;
        return buildFromHue(hue, avgSat);
    }

    private static WallpaperPalette buildFromHue(float hue, float rawSat) {
        // Keep yellows slightly warmer amber so dark-room greens/olives don't look muddy.
        float safeHue = (hue > 46f && hue < 76f && rawSat > 0.25f) ? 40f : hue;
        float[] hsv = new float[3];

        // 1. Focus rim/halo accent: refined pastel glass tint (never neon).
        hsv[0] = safeHue;
        hsv[1] = clamp(rawSat * 0.58f, 0.14f, 0.42f);
        hsv[2] = 0.96f;
        int rim = Color.HSVToColor(hsv);

        // 2. Horizon / ambient light glow: rich, muted mid-dark wash.
        hsv[0] = safeHue;
        hsv[1] = clamp(rawSat * 0.72f, 0.16f, 0.48f);
        hsv[2] = 0.44f;
        int ambient = Color.HSVToColor(hsv);

        // 3. Scrim & drawer surface: deep charcoal gently tinted toward wallpaper temperature.
        hsv[0] = safeHue;
        hsv[1] = clamp(rawSat * 0.52f, 0.10f, 0.34f);
        hsv[2] = 0.12f;
        int scrim = Color.HSVToColor(hsv);

        return new WallpaperPalette(rim, ambient, scrim);
    }

    static void save(Context context, WallpaperPalette p) {
        if (context == null || p == null) return;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_RIM, p.rimAccent)
                .putInt(KEY_AMBIENT, p.ambientColor)
                .putInt(KEY_SCRIM, p.scrimColor)
                .apply();
    }

    static WallpaperPalette loadLast(Context context) {
        if (context == null) return DEFAULT;
        SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new WallpaperPalette(
                sp.getInt(KEY_RIM, DEFAULT.rimAccent),
                sp.getInt(KEY_AMBIENT, DEFAULT.ambientColor),
                sp.getInt(KEY_SCRIM, DEFAULT.scrimColor));
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
