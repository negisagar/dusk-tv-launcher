package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;

/**
 * Plays a local looping MP4 wallpaper behind Home's clock and tiles, releasing the MediaCodec decoder
 * asynchronously on a serialized background thread so pausing Home never stalls streaming app launches
 * and two hardware decoders never contend concurrently.
 */
final class VideoWallpaperPlayer implements TextureView.SurfaceTextureListener {
    private static final String TAG = "TvHome.VideoWallpaper";
    private static final long MAX_BYTES = 100L * 1024 * 1024;
    private static final long FADE_MS = 260L;

    private File file;
    private final TextureView videoView;
    private final View scrimView;
    private final int dimPercent;
    private int scrimColor = 0xFF111520;
    private final Runnable onFallback;
    private final Runnable revealTimeout = this::revealNow;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService codecExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "VideoWallpaperCodec");
        t.setDaemon(true);
        return t;
    });

    private Surface surface;
    private MediaPlayer player;
    private Future<?> pendingRelease;
    private boolean awaitingOpen;
    private boolean active;
    private boolean prepared;
    private boolean failed;
    private int videoW;
    private int videoH;

    VideoWallpaperPlayer(Context context, FrameLayout root, File file, int dimPercent, int insertBeforeIndex,
                         Runnable onFallback) {
        this.file = file;
        this.dimPercent = dimPercent;
        this.onFallback = onFallback;

        videoView = new TextureView(context);
        videoView.setFocusable(false);
        videoView.setClickable(false);
        videoView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        videoView.setAlpha(0f);
        videoView.setVisibility(View.GONE);
        videoView.setSurfaceTextureListener(this);
        videoView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (b - t != ob - ot) updateFraming();
            crop();
        });

        scrimView = new View(context);
        scrimView.setFocusable(false);
        scrimView.setClickable(false);
        scrimView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        scrimView.setAlpha(0f);
        scrimView.setVisibility(View.GONE);
        updateFraming();

        FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int idx = Math.max(0, Math.min(insertBeforeIndex, root.getChildCount()));
        root.addView(videoView, idx, full);
        root.addView(scrimView, idx + 1, full);
    }

    boolean isEnabled() {
        return !failed && file != null && file.isFile() && file.length() >= 1024 && file.length() <= MAX_BYTES;
    }

    void setFile(File nextFile) {
        if (nextFile == null && file == null) return;
        if (nextFile != null && file != null && nextFile.getAbsolutePath().equals(file.getAbsolutePath())) return;
        this.file = nextFile;
        updateFraming();
        this.failed = false;
        videoView.removeCallbacks(revealTimeout);
        releaseAsync();
        videoView.animate().cancel();
        scrimView.animate().cancel();
        videoView.setAlpha(0f);
        scrimView.setAlpha(0f);
        if (active && isEnabled()) {
            videoView.setVisibility(View.VISIBLE);
            scrimView.setVisibility(View.VISIBLE);
            if (surface != null) open();
        } else {
            hideViews();
        }
    }

    void start() {
        if (!isEnabled()) return;
        active = true;
        videoView.setVisibility(View.VISIBLE);
        scrimView.setVisibility(View.VISIBLE);
        if (surface != null && player == null) open();
    }

    void stop() {
        active = false;
        prepared = false;
        awaitingOpen = false;
        videoView.removeCallbacks(revealTimeout);
        hideViews();
        releaseAsync();
    }

    void close() {
        stop();
        final Surface oldSurface = surface;
        surface = null;
        if (oldSurface != null) {
            try {
                codecExecutor.execute(() -> safeReleaseSurface(oldSurface));
            } catch (RejectedExecutionException ignored) {
                safeReleaseSurface(oldSurface);
            }
        }
        codecExecutor.shutdown();
    }

    private void open() {
        if (!active || surface == null || player != null || !isEnabled()) return;
        Future<?> pending = pendingRelease;
        if (pending != null && !pending.isDone()) {
            if (!awaitingOpen) {
                awaitingOpen = true;
                try {
                    codecExecutor.execute(() -> mainHandler.post(() -> {
                        awaitingOpen = false;
                        open();
                    }));
                } catch (RejectedExecutionException ignored) {
                    awaitingOpen = false;
                }
            }
            return;
        }
        pendingRelease = null;
        openNow();
    }

    private void openNow() {
        if (!active || surface == null || player != null || !isEnabled()) return;
        MediaPlayer mp = new MediaPlayer();
        try {
            mp.setSurface(surface);
            mp.setDataSource(file.getAbsolutePath());
            mp.setVolume(0f, 0f);
            mp.setLooping(true);
            mp.setOnVideoSizeChangedListener((m, w, h) -> {
                if (player == m) {
                    videoW = w;
                    videoH = h;
                    crop();
                }
            });
            mp.setOnPreparedListener(m -> {
                if (player != m || !active) return;
                prepared = true;
                crop();
                m.start();
                videoView.postDelayed(revealTimeout, 180L);
            });
            mp.setOnInfoListener((m, what, extra) -> {
                if (player == m && active && what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    videoView.removeCallbacks(revealTimeout);
                    revealNow();
                    return true;
                }
                return false;
            });
            mp.setOnErrorListener((m, what, extra) -> {
                Log.w(TAG, "Video wallpaper error (" + what + "/" + extra + "); falling back to stills");
                failed = true;
                active = false;
                prepared = false;
                videoView.removeCallbacks(revealTimeout);
                releaseAsync();
                hideViews();
                if (onFallback != null) onFallback.run();
                return true;
            });
            player = mp;
            prepared = false;
            mp.prepareAsync();
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Cannot open video wallpaper", e);
            try {
                mp.release();
            } catch (RuntimeException ignored) {
            }
            player = null;
            failed = true;
            active = false;
            hideViews();
            if (onFallback != null) onFallback.run();
        }
    }

    private void revealNow() {
        if (!active || player == null) return;
        videoView.animate().cancel();
        scrimView.animate().cancel();
        videoView.animate().alpha(1f).setDuration(FADE_MS).start();
        scrimView.animate().alpha(1f).setDuration(FADE_MS).start();
    }

    private void hideViews() {
        videoView.animate().cancel();
        scrimView.animate().cancel();
        videoView.setAlpha(0f);
        scrimView.setAlpha(0f);
        videoView.setVisibility(View.GONE);
        scrimView.setVisibility(View.GONE);
    }

    private void releaseAsync() {
        MediaPlayer mp = player;
        final boolean wasPrepared = prepared;
        player = null;
        prepared = false;
        videoW = 0;
        videoH = 0;
        if (mp == null) return;
        clearListeners(mp);
        try {
            pendingRelease = codecExecutor.submit(() -> disposePlayer(mp, wasPrepared));
        } catch (RejectedExecutionException ignored) {
            disposePlayer(mp, wasPrepared);
        }
    }

    private static void clearListeners(MediaPlayer mp) {
        try {
            mp.setOnVideoSizeChangedListener(null);
            mp.setOnPreparedListener(null);
            mp.setOnInfoListener(null);
            mp.setOnErrorListener(null);
        } catch (RuntimeException ignored) {
        }
    }

    private static void disposePlayer(MediaPlayer mp, boolean wasPrepared) {
        if (wasPrepared) {
            try {
                if (mp.isPlaying()) mp.stop();
            } catch (RuntimeException ignored) {
            }
        }
        try {
            mp.reset();
        } catch (RuntimeException ignored) {
        }
        try {
            mp.release();
        } catch (RuntimeException ignored) {
        }
    }

    private static void safeReleaseSurface(Surface s) {
        try {
            s.release();
        } catch (RuntimeException ignored) {
        }
    }

    private void crop() {
        int viewW = videoView.getWidth();
        int viewH = videoView.getHeight();
        if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return;
        float scale = Math.max((float) viewW / videoW, (float) viewH / videoH);
        Matrix matrix = new Matrix();
        matrix.setScale(videoW * scale / viewW, videoH * scale / viewH, viewW / 2f, viewH / 2f);
        videoView.setTransform(matrix);
    }

    // Keep the lip print above the dock. Fade to a solid colour at 7/8 height,
    // where this video's lower edge sits, so the startup poster cannot show through.
    private boolean liftVideo() {
        return file != null && "08-sabrina-kiss.mp4".equals(file.getName());
    }

    void setScrimColor(int argb) {
        int opaque = 0xFF000000 | argb;
        if (scrimColor == opaque) return;
        scrimColor = opaque;
        scrimView.setBackground(makeScrim(dimPercent, liftVideo(), scrimColor));
    }

    private void updateFraming() {
        scrimView.setBackground(makeScrim(dimPercent, liftVideo(), scrimColor));
        videoView.setTranslationY(liftVideo() ? -videoView.getHeight() / 8f : 0f);
    }

    private static GradientDrawable makeScrim(int dimPercent, boolean lifted, int scrimRgb) {
        int base = Math.max(0, Math.min(90, dimPercent)) * 255 / 100;
        int r = Color.red(scrimRgb), g = Color.green(scrimRgb), b = Color.blue(scrimRgb);
        int top = Color.argb(Math.max(base, 0x7A), r, g, b);
        int mid = Color.argb(base, r, g, b);
        int bottom = Color.argb(Math.max(base, 0x56), r, g, b);
        int[] shades = lifted
                ? new int[]{top, top, mid, mid, mid, mid, bottom, scrimRgb, scrimRgb}
                : new int[]{top, mid, bottom};
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, shades);
        gd.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        return gd;
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture st, int width, int height) {
        surface = new Surface(st);
        if (active && player == null) open();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture st, int width, int height) {
        crop();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
        releaseAsync();
        final Surface oldSurface = surface;
        surface = null;
        if (oldSurface != null) {
            try {
                codecExecutor.execute(() -> safeReleaseSurface(oldSurface));
            } catch (RejectedExecutionException ignored) {
                safeReleaseSurface(oldSurface);
            }
        }
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture st) {
    }
}
