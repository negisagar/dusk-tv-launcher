package com.gathin.tvhome;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.SystemClock;
import android.util.SparseBooleanArray;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Low-latency tactile UI sound engine for D-pad navigation, tile selection, boundary thuds, and
 * Quick Settings drawer transitions. Uses short synthesized PCM samples pre-decoded into RAM so
 * Home stays quiet across system apps while remaining responsive on TV speakers and ARC output.
 */
final class UiSoundEngine {
    private static final int MAX_STREAMS = 4;
    private static final long MOVE_COOLDOWN_MS = 42L;
    private static final long EDGE_COOLDOWN_MS = 130L;
    private static final float MAX_STEREO_PAN = 0.28f;

    private static UiSoundEngine shared;
    private static int refCount;

    private final Context appContext;
    private final AudioManager audioManager;
    private final Random random = new Random();
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private final SparseBooleanArray loaded = new SparseBooleanArray();

    private SoundPool pool;
    private int navId;
    private int selectId;
    private int edgeId;
    private int drawerId;

    private volatile boolean enabled = true;
    private volatile float volume = 0.34f;
    private long lastMoveAt;
    private long lastEdgeAt;
    private boolean released;

    private UiSoundEngine(Context context) {
        this.appContext = context.getApplicationContext();
        this.audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        this.pool = new SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build();
        this.pool.setOnLoadCompleteListener((sp, sampleId, status) -> {
            if (status == 0) {
                synchronized (loaded) {
                    loaded.put(sampleId, true);
                }
            }
        });
        loader.execute(() -> {
            SoundPool p = pool;
            if (p == null || released) return;
            navId = p.load(appContext, R.raw.sfx_nav, 1);
            selectId = p.load(appContext, R.raw.sfx_select, 1);
            edgeId = p.load(appContext, R.raw.sfx_edge, 1);
            drawerId = p.load(appContext, R.raw.sfx_drawer, 1);
        });
    }

    static synchronized UiSoundEngine acquire(Context context) {
        if (shared == null || shared.released) {
            shared = new UiSoundEngine(context);
        }
        refCount++;
        return shared;
    }

    void release() {
        synchronized (UiSoundEngine.class) {
            refCount = Math.max(0, refCount - 1);
            if (refCount > 0 || released) return;
            released = true;
            if (shared == this) shared = null;
        }
        loader.shutdownNow();
        if (pool != null) {
            pool.release();
            pool = null;
        }
    }

    void configure(boolean enabled, int volumePercent) {
        this.enabled = enabled;
        int clamped = Math.max(0, Math.min(100, volumePercent));
        this.volume = clamped / 100f;
    }

    void playMove(float centerX, int screenWidth) {
        if (!canPlay()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastMoveAt < MOVE_COOLDOWN_MS) return;
        lastMoveAt = now;
        float pan = 0f;
        if (screenWidth > 0) {
            float norm = (centerX / screenWidth) * 2f - 1f;
            pan = Math.max(-MAX_STEREO_PAN, Math.min(MAX_STEREO_PAN, norm * MAX_STEREO_PAN));
        }
        float left = volume * (1f - Math.max(0f, pan));
        float right = volume * (1f + Math.min(0f, pan));
        float rate = 0.965f + random.nextFloat() * 0.07f;
        trigger(navId, left, right, 1, rate);
    }

    void playSelect() {
        if (!canPlay()) return;
        trigger(selectId, volume, volume, 2, 1f);
    }

    void playEdge() {
        if (!canPlay()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastEdgeAt < EDGE_COOLDOWN_MS) return;
        lastEdgeAt = now;
        float g = volume * 0.58f;
        float rate = 0.97f + random.nextFloat() * 0.05f;
        trigger(edgeId, g, g, 0, rate);
    }

    void playDrawer(boolean open) {
        if (!canPlay()) return;
        float g = volume * 0.75f;
        trigger(drawerId, g, g, 2, open ? 1.07f : 0.87f);
    }

    private boolean canPlay() {
        if (!enabled || volume <= 0.005f || released || pool == null) return false;
        if (audioManager == null) return true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            return false;
        }
        return !audioManager.isMusicActive();
    }

    private void trigger(int sampleId, float left, float right, int priority, float rate) {
        SoundPool p = pool;
        if (p == null || sampleId == 0) return;
        synchronized (loaded) {
            if (!loaded.get(sampleId, false)) return;
        }
        p.play(sampleId, left, right, priority, 0, rate);
    }
}
