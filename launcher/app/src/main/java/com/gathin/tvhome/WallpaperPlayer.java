package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Displays and rotates a theme's local wallpaper images while Home is visible. */
final class WallpaperPlayer {
    interface PaletteListener {
        void onPalette(WallpaperPalette palette);
    }

    private static final class Decoded {
        final Bitmap bitmap;
        final WallpaperPalette palette;

        Decoded(Bitmap bitmap, WallpaperPalette palette) {
            this.bitmap = bitmap;
            this.palette = palette;
        }
    }

    private final Context context;
    private final FrameLayout root;
    private final ImageView prevImage;
    private final ImageView image;
    private final int backgroundColor;
    private final List<File> files;
    private final List<File> collectionFiles;
    private final List<File> videoFiles;
    private final File postersDir;
    private final File defaultPoster;
    private final long interval;
    private final Runnable rotationTick = this::update;
    private final String order;
    private final SharedPreferences preferences;
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final Random random = new Random();
    private final int width;
    /** config wallpaper_true_color: ARGB_8888 instead of RGB_565. */
    private final Bitmap.Config bitmapConfig;
    private final int height;
    /** wallpaper_dim as an ARGB black, painted into each picture once instead of a full-screen shade view. */
    private final int dimColor;
    /** The picture on screen, released once the next one has been drawn. */
    private Bitmap current;
    private boolean active;
    private boolean closed;
    private boolean loading;
    private boolean usingVideoPoster;
    private File activeVideo;
    private boolean wakeShufflePending;
    private static boolean coldLaunchShufflePending = true;
    private String displayed = "";
    /** wallpaper_captions: the shown picture's name from wallpapers/captions.txt; null when off or there are none. */
    private final TextView caption;
    private final Map<String, String> names;
    /** wallpaper_moods: the collection's groups by time of day; empty rotates through all of it. */
    private final Map<String, Set<String>> moods;
    /** config.xml latitude and longitude for the sun's times, and today's {sunrise, sunset} once worked out. */
    private final String latitude, longitude;
    private LocalDate sunDay;
    private int sun[];
    private final VideoWallpaperPlayer videoPlayer;
    private final PaletteListener paletteListener;
    private final boolean harmonyEnabled;
    private WallpaperPalette currentPalette = WallpaperPalette.DEFAULT;

    WallpaperPlayer(Context context, FrameLayout root, Config config) {
        this(context, root, config, null);
    }

    WallpaperPlayer(Context context, FrameLayout root, Config config, PaletteListener paletteListener) {
        this.context = context;
        this.root = root;
        this.paletteListener = paletteListener;
        this.harmonyEnabled = config.wallpaperHarmony;
        backgroundColor = config.backgroundColor;
        collectionFiles = new ArrayList<>(config.wallpapers);
        videoFiles = new ArrayList<>(config.videoWallpapers);
        File cfgDir = Config.dir(context);
        postersDir = cfgDir != null ? new File(cfgDir, "posters") : null;
        defaultPoster = config.wallpaper;
        preferences = context.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE);
        interval = config.wallpaperRotationSeconds * 1_000L;
        order = config.wallpaperOrder;
        boolean hasVideo = config.wallpaperEnabled && !videoFiles.isEmpty();
        if (hasVideo) {
            files = new ArrayList<>();
            usingVideoPoster = true;
            // Refresh the queue after an import, without losing it on ordinary Home launches.
            if (videoFiles.size() > 1) {
                String key = collectionKey(videoFiles);
                if (!key.equals(preferences.getString("video_collection", ""))) {
                    preferences.edit().putString("video_collection", key).remove("video_bag").apply();
                }
            }
            boolean coldShuffle = consumeColdShuffle();
            pickVideo(true, coldShuffle);
            File poster = posterFor(activeVideo);
            if (poster != null) files.add(poster);
        } else {
            files = new ArrayList<>(collectionFiles);
            usingVideoPoster = false;
        }
        bitmapConfig = config.wallpaperTrueColor ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
        // The dim is painted into the picture (decode), so no full-screen shade layer is drawn on every frame.
        dimColor = config.wallpaperDim > 0 ? (config.wallpaperDim * 255 / 100) << 24 : 0;
        moods = config.wallpaperMoods;
        latitude = moods.isEmpty() ? "" : context.getString(R.string.latitude);
        longitude = moods.isEmpty() ? "" : context.getString(R.string.longitude);
        // Playback state belongs to one collection. Changing the collection starts from its first
        // picture instead of resuming a filename that belonged to the previous one.
        String collection = collectionKey(collectionFiles);
        if (!collection.equals(preferences.getString("collection", ""))) {
            preferences.edit().putString("collection", collection)
                    .remove("image").remove("changed").apply();
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        prevImage = new ImageView(context);
        prevImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        prevImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        prevImage.setVisibility(View.GONE);
        image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        names = config.wallpaperCaptions && config.wallpaperEnabled && !collectionFiles.isEmpty()
                ? WallpaperCaptions.read(collectionFiles.get(0).getParentFile()) : Collections.emptyMap();
        caption = names.isEmpty() ? null : makeCaption(context, root);
        if (config.wallpaperEnabled && (!files.isEmpty() || hasVideo)) {
            FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            root.addView(prevImage, 0, full);
            root.addView(image, 1, full);
        }
        videoPlayer = hasVideo
                ? new VideoWallpaperPlayer(context, root, activeVideo, config.wallpaperDim,
                        root.indexOfChild(root.findViewById(R.id.sky)), this::onVideoFallback)
                : null;
        if (config.wallpaperEnabled && (!files.isEmpty() || hasVideo) && !files.isEmpty()) {
            showFirst();
        }
        if (videoPlayer != null && harmonyEnabled) {
            videoPlayer.setScrimColor(currentPalette.scrimColor);
        }
    }

    private File posterFor(File video) {
        if (video != null && postersDir != null) {
            File match = new File(postersDir, WallpaperRotation.baseName(video.getName()) + ".jpg");
            if (match.isFile() && match.length() > 0) return match;
        }
        return defaultPoster;
    }

    private boolean consumeColdShuffle() {
        boolean cold = coldLaunchShufflePending && WallpaperRotation.ORDER_SHUFFLE.equals(order);
        coldLaunchShufflePending = false;
        return cold;
    }

    private File selectFromOrder(List<File> items, String previous, String bagKey) {
        if (WallpaperRotation.ORDER_SEQUENTIAL.equals(order)) {
            return WallpaperRotation.next(items, previous);
        }
        WallpaperRotation.BagPick pick = WallpaperRotation.pickFromBag(
                items, previous, preferences.getString(bagKey, ""), random);
        preferences.edit().putString(bagKey, pick.remainingBag).apply();
        return pick.picked;
    }

    private boolean pickVideo(boolean checkForce, boolean forceShuffle) {
        if (videoFiles.isEmpty()) return false;
        boolean forced = checkForce && preferences.getBoolean("force_next_video", false);
        if (forced) preferences.edit().remove("force_next_video").apply();
        boolean wakeShuffle = videoFiles.size() > 1
                && WallpaperRotation.ORDER_SHUFFLE.equals(order)
                && (forceShuffle || wakeShufflePending);
        if (wakeShufflePending) wakeShufflePending = false;
        String previous = preferences.getString("video_image", "");
        long changed = preferences.getLong("video_changed", 0);
        File selected = WallpaperRotation.find(videoFiles, previous);
        if (forced || wakeShuffle || selected == null
                || rotationDue(changed)) {
            selected = selectFromOrder(videoFiles, previous, "video_bag");
        }
        if (selected == null) return false;
        boolean changedFile = activeVideo == null || !selected.getName().equals(activeVideo.getName());
        activeVideo = selected;
        if (changedFile || !selected.getName().equals(previous) || changed == 0) {
            preferences.edit().putString("video_image", selected.getName())
                    .putLong("video_changed", System.currentTimeMillis()).apply();
        }
        if (changedFile) {
            Log.i("TvHome.Wallpaper", "Live scene " + selected.getName()
                    + " / " + videoFiles.size() + " clips, interval " + interval + " ms");
            File poster = posterFor(selected);
            files.clear();
            if (poster != null) files.add(poster);
            displayed = "";
        }
        return changedFile;
    }

    /**
     * The picture Home opens with is decoded right here, on the main thread, as the single wallpaper always was:
     * Home's first frame already has it instead of drawing the plain colour and the picture popping in later.
     * Only the later changes of a rotation decode in the background.
     */
    private void showFirst() {
        String previous = preferences.getString("image", "");
        List<File> playable = playable();
        File first = WallpaperRotation.find(playable, previous);
        boolean coldShuffle = !usingVideoPoster && playable.size() > 1 && consumeColdShuffle();
        if (first == null || coldShuffle) {
            first = usingVideoPoster ? WallpaperRotation.pick(playable, previous, order, random)
                    : selectFromOrder(playable, previous, "still_bag");
        }
        while (first != null) {
            Decoded decoded = decode(first);
            if (decoded != null) {
                show(decoded.bitmap, false);
                applyPalette(decoded.palette);
                // The picture covers the whole screen: the root's plain colour under it is overdraw.
                root.setBackground(null);
                displayed = first.getName();
                showCaption(false);
                if (!usingVideoPoster && !displayed.equals(previous)) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                }
                return;
            }
            files.remove(first);   // unreadable or over 4K: try another, or keep the plain colour
            playable = playable();
            first = WallpaperRotation.pick(playable, previous, order, random);
        }
    }

    private void onVideoFallback() {
        if (closed) return;
        if (activeVideo != null && videoFiles.size() > 1) {
            videoFiles.remove(activeVideo);
            activeVideo = null;
            if (pickVideo(false, true) && videoPlayer != null) {
                videoPlayer.setFile(activeVideo);
                update();
                return;
            }
        }
        usingVideoPoster = false;
        files.clear();
        files.addAll(collectionFiles);
        displayed = "";
        update();
    }

    /** Called on ACTION_SCREEN_ON so turning the TV back on always rotates to a new shuffled scene. */
    void onScreenOn() {
        if (closed || !WallpaperRotation.ORDER_SHUFFLE.equals(order)) return;
        wakeShufflePending = true;
        if (active) update();
    }

    void start() {
        active = true;
        if (usingVideoPoster && videoPlayer != null) {
            if (pickVideo(true, false)) videoPlayer.setFile(activeVideo);
            if (videoPlayer.isEnabled()) videoPlayer.start();
        }
        update();
    }

    void stop() {
        root.removeCallbacks(rotationTick);
        active = false;
        if (videoPlayer != null) videoPlayer.stop();
    }

    /** Drops the wallpaper texture when Home is hidden and Android asks the process to free memory. */
    void releaseForMemoryPressure() {
        if (videoPlayer != null) videoPlayer.stop();
        if (current == null) return;
        image.animate().cancel();
        prevImage.setImageDrawable(null);
        prevImage.setVisibility(View.GONE);
        image.setImageDrawable(null);
        // The renderer may still have a queued frame that references this hardware bitmap. Drop our references and
        // let Android reclaim its native buffer after rendering releases it instead of recycling it mid-frame.
        current = null;
        displayed = "";
        root.setBackgroundColor(backgroundColor);
    }

    /** The pictures the rotation picks from now: wallpaper_moods' group for the time of day, or the whole collection. */
    private List<File> playable() {
        if (usingVideoPoster || moods.isEmpty()) return files;
        LocalDateTime now = LocalDateTime.now();
        if (!now.toLocalDate().equals(sunDay)) {
            sunDay = now.toLocalDate();
            sun = WallpaperMood.sun(sunDay, latitude, longitude, ZoneId.systemDefault());
        }
        return WallpaperMood.select(files, moods, WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]));
    }

    void close() {
        root.removeCallbacks(rotationTick);
        active = false;
        closed = true;
        if (videoPlayer != null) videoPlayer.close();
        decoder.shutdownNow();
    }

    private boolean rotationDue(long last) {
        long now = System.currentTimeMillis();
        return interval > 0 && (last == 0 || now < last || now - last >= interval);
    }

    // Schedule at the scene deadline independently of the one-minute weather and clock tick.
    private void scheduleRotation() {
        root.removeCallbacks(rotationTick);
        if (!active || closed || interval <= 0 || (usingVideoPoster ? videoFiles : files).size() < 2) return;
        long last = preferences.getLong(usingVideoPoster ? "video_changed" : "changed", 0);
        long remaining = last + interval - System.currentTimeMillis();
        root.postDelayed(rotationTick, remaining > 0 ? Math.min(remaining, interval) : interval);
    }

    void update() {
        if (!active || closed) return;
        if (usingVideoPoster && videoPlayer != null && pickVideo(true, false)) {
            videoPlayer.setFile(activeVideo);
        }
        scheduleRotation();
        if (loading || files.isEmpty()) return;
        File selected;
        String previous = preferences.getString("image", "");
        long changed = preferences.getLong("changed", 0);
        if (usingVideoPoster) {
            selected = files.get(0);
        } else {
            // A picture outside the time of day's group (the group changed) is replaced at once, not after the interval.
            List<File> playable = playable();
            selected = WallpaperRotation.find(playable, previous);
            boolean wakeShuffle = playable.size() > 1
                    && WallpaperRotation.ORDER_SHUFFLE.equals(order)
                    && wakeShufflePending;
            if (wakeShufflePending) wakeShufflePending = false;
            if (wakeShuffle || selected == null || rotationDue(changed)) {
                selected = selectFromOrder(playable, previous, "still_bag");
            }
        }
        if (selected == null || selected.getName().equals(displayed)) return;
        File next = selected;
        loading = true;
        decoder.execute(() -> {
            Decoded decoded = decode(next);
            root.post(() -> {
                loading = false;
                if (closed || !active) {
                    if (decoded != null && decoded.bitmap != null) decoded.bitmap.recycle();
                    return;
                }
                if (decoded == null || decoded.bitmap == null) {
                    files.remove(next);
                    Log.w("TvHome.Wallpaper", "Skipping unreadable image: " + next.getName());
                    update();
                    return;
                }
                show(decoded.bitmap, !usingVideoPoster && current != null);
                applyPalette(decoded.palette);
                displayed = next.getName();
                showCaption(true);
                if (!usingVideoPoster && (!displayed.equals(previous) || changed == 0)) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                    scheduleRotation();
                }
            });
        });
    }

    WallpaperPalette currentPalette() {
        return currentPalette;
    }

    private void applyPalette(WallpaperPalette palette) {
        if (!harmonyEnabled || palette == null) return;
        currentPalette = palette;
        WallpaperPalette.save(context, palette);
        if (videoPlayer != null) videoPlayer.setScrimColor(palette.scrimColor);
        if (paletteListener != null) paletteListener.onPalette(palette);
    }

    /**
     * Small light text under the top-right buttons, above everything else and never focusable. It sits where the
     * top bar ends in every layout, so it does not cover the clock, the stats line or the tiles.
     */
    private static TextView makeCaption(Context context, FrameLayout root) {
        float dp = context.getResources().getDisplayMetrics().density;
        TextView text = new TextView(context);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setTextColor(0xD9FFFFFF);
        text.setShadowLayer(6 * dp, 0, dp, 0xCC000000);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setMaxWidth(Math.round(520 * dp));
        text.setFocusable(false);
        text.setAlpha(0f);
        try {
            text.setTypeface(UiFont.get(context, R.string.font_regular));
        } catch (Exception ignored) {
            // the system font is fine
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        params.topMargin = Math.round(110 * dp);
        params.setMarginEnd(Math.round(62 * dp));
        root.addView(text, params);
        return text;
    }

    /** The displayed picture's name, faded across a change; a picture without a name hides the caption. */
    private void showCaption(boolean fade) {
        if (caption == null) return;
        String name = usingVideoPoster || (videoPlayer != null && videoPlayer.isEnabled()) ? null : names.get(displayed);
        caption.animate().cancel();
        if (name == null) {
            caption.setAlpha(0f);
            return;
        }
        caption.setContentDescription(name);
        if (!fade || caption.getAlpha() == 0f) {
            caption.setText(name);
            caption.setAlpha(1f);
            return;
        }
        caption.animate().alpha(0f).setDuration(250).withEndAction(() -> {
            caption.setText(name);
            caption.animate().alpha(1f).setDuration(350).start();
        }).start();
    }

    /** Names plus sizes: enough to notice a different collection without hashing every image. */
    private static String collectionKey(List<File> images) {
        StringBuilder key = new StringBuilder();
        for (File file : images) key.append(file.getName()).append(':').append(file.length()).append(';');
        return key.toString();
    }

    /** Puts a picture on screen (with an optional crossfade) and releases the previous one safely. */
    private void show(Bitmap bitmap, boolean crossfade) {
        Bitmap old = current;
        current = bitmap;
        // The wallpaper covers the whole root; avoid drawing the fallback colour under it.
        root.setBackground(null);
        image.animate().cancel();
        if (crossfade && old != null && old != bitmap) {
            prevImage.setImageBitmap(old);
            prevImage.setVisibility(View.VISIBLE);
            image.setAlpha(0f);
            image.setImageBitmap(bitmap);
            image.animate().alpha(1f).setDuration(650).withEndAction(() -> {
                prevImage.setImageDrawable(null);
                prevImage.setVisibility(View.GONE);
                old.recycle();
            }).start();
        } else {
            prevImage.setImageDrawable(null);
            prevImage.setVisibility(View.GONE);
            image.setAlpha(1f);
            image.setImageBitmap(bitmap);
            if (old != null && old != bitmap) image.postDelayed(old::recycle, 500);
        }
    }

    private Decoded decode(File file) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int width = options.outWidth, height = options.outHeight;
            if (width <= 0 || height <= 0) return null;
            int sample = WallpaperSize.sampleSize(width, height, this.width, this.height);
            if (!WallpaperSize.accepted(width / sample, height / sample)) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(width / sample, height / sample, this.width, this.height);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = bitmapConfig;
            options.inMutable = dimColor != 0;
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), options);
            if (decoded == null) return null;
            WallpaperPalette palette = harmonyEnabled ? WallpaperPalette.fromBitmap(decoded) : WallpaperPalette.DEFAULT;
            if (dimColor != 0) new Canvas(decoded).drawColor(dimColor);
            // One copy in GPU memory instead of a software bitmap plus its texture; the decode stays off the UI
            // thread for rotations, and Home's return no longer uploads 4-8 MB to the GPU.
            Bitmap gpu = decoded.copy(Bitmap.Config.HARDWARE, false);
            if (gpu == null) return new Decoded(decoded, palette);
            decoded.recycle();
            return new Decoded(gpu, palette);
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }
}
