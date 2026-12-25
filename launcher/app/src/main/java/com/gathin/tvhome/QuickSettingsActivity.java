package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Right-side Google-TV-style Quick Settings drawer: clock/date, Launcher & TV settings buttons,
 * 2x4 quick action tiles (Screensaver, Wi-Fi, Live Scene, Next Scene, Picture, Sound, Bluetooth, Apps),
 * and live AQI + weather details.
 */
public final class QuickSettingsActivity extends Activity {
    private static final String ACTION_PICTURE_SETTINGS = "com.android.settings.PICTURE_SETTINGS";
    private WeatherNow weatherNow;
    private UiSoundEngine soundEngine;
    private long lastDpadAt;
    private long lastMoveSoundAt;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_quick_settings);

        Config cfg = Config.load(this);
        float density = getResources().getDisplayMetrics().density;
        soundEngine = UiSoundEngine.acquire(this);
        soundEngine.configure(cfg.uiSounds, cfg.uiSoundVolume);
        View panel = findViewById(R.id.panel);
        if (cfg.wallpaperHarmony) {
            WallpaperPalette p = WallpaperPalette.loadLast(this);
            GradientDrawable drawerBg = new GradientDrawable();
            drawerBg.setShape(GradientDrawable.RECTANGLE);
            drawerBg.setColor(0xEB000000 | (p.scrimColor & 0xFFFFFF));
            drawerBg.setStroke(Math.max(1, Math.round(density)), (0x34 << 24) | (p.rimAccent & 0xFFFFFF));
            drawerBg.setCornerRadius(24f * density);
            panel.setBackground(drawerBg);
        }
        if (cfg.animations && cfg.tileShading) {
            panel.setTranslationX(36f * density);
            panel.setAlpha(0f);
            panel.animate().translationX(0f).alpha(1f).setDuration(170)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
        if (getResources().getBoolean(R.bool.rtl_menu_bar)) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panel.getLayoutParams();
            lp.gravity = Gravity.START;
            int endMargin = lp.getMarginEnd();
            lp.setMarginEnd(0);
            lp.setMargins(endMargin, lp.topMargin, 0, lp.bottomMargin);
            panel.setLayoutParams(lp);
        }

        findViewById(R.id.scrim).setOnClickListener(v -> finish());

        TextClock quickClock = findViewById(R.id.quickClock);
        ClockFormat.apply(quickClock, cfg.clockFormat);

        findViewById(R.id.btnQuickLauncher).setOnClickListener(v ->
                launch(new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS)));
        findViewById(R.id.btnQuickSystem).setOnClickListener(v ->
                launch(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));

        findViewById(R.id.tileScreensaver).setOnClickListener(v -> launchScreensaver());
        bindWifi();
        findViewById(R.id.tileWifi).setOnClickListener(v ->
                launch(SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS)));

        bindWallpaperSummary();
        findViewById(R.id.tileWallpaper).setOnClickListener(v -> showWallpaperPicker());
        findViewById(R.id.tileNextScene).setOnClickListener(v -> nextLiveScene());

        findViewById(R.id.tilePicture).setOnClickListener(v -> launchPicture());
        findViewById(R.id.tileSound).setOnClickListener(v ->
                launch(SystemSettings.intent(this, Settings.ACTION_SOUND_SETTINGS)));
        findViewById(R.id.tileBluetooth).setOnClickListener(v -> launchBluetooth());
        findViewById(R.id.tileApps).setOnClickListener(v ->
                launch(SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)));

        findViewById(R.id.quickWeatherCard).setOnClickListener(v -> openWeatherApp(cfg.weatherNow));

        weatherNow = WeatherNow.create(this, cfg.weatherNow, cfg.weatherShowPlace,
                new Handler(Looper.getMainLooper()), this::renderWeather);
        if (weatherNow != null) weatherNow.start();

        View[] focusables = {
                findViewById(R.id.btnQuickLauncher), findViewById(R.id.btnQuickSystem),
                findViewById(R.id.tileScreensaver), findViewById(R.id.tileWifi),
                findViewById(R.id.tileWallpaper), findViewById(R.id.tileNextScene),
                findViewById(R.id.tilePicture), findViewById(R.id.tileSound),
                findViewById(R.id.tileBluetooth), findViewById(R.id.tileApps),
                findViewById(R.id.quickWeatherCard)
        };
        for (View fv : focusables) {
            if (fv == null) continue;
            fv.setOnFocusChangeListener((v, focused) -> {
                if (cfg.animations && cfg.tileShading) {
                    v.animate().scaleX(focused ? 1.032f : 1f).scaleY(focused ? 1.032f : 1f)
                            .setDuration(focused ? 140 : 100).setInterpolator(new DecelerateInterpolator(1.5f)).start();
                }
                if (focused && soundEngine != null && lastDpadAt != 0 && lastMoveSoundAt != lastDpadAt
                        && SystemClock.uptimeMillis() - lastDpadAt <= 260L) {
                    lastMoveSoundAt = lastDpadAt;
                    soundEngine.playMove(panel.getLeft() + panel.getWidth() / 2f,
                            getWindow().getDecorView().getWidth());
                }
            });
        }

        findViewById(R.id.tileScreensaver).requestFocus();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT
                    || code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
                lastDpadAt = SystemClock.uptimeMillis();
            } else if (code == KeyEvent.KEYCODE_BACK && event.getRepeatCount() == 0 && soundEngine != null) {
                soundEngine.playDrawer(false);
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (soundEngine != null) {
            soundEngine.release();
            soundEngine = null;
        }
        if (weatherNow != null) weatherNow.shutdown();
    }

    private void bindWallpaperSummary() {
        TextView sub = findViewById(R.id.subWallpaper);
        SharedPreferences choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        String chosen = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        if (WallpaperRotation.CHOICE_NONE.equals(chosen)) {
            sub.setText(R.string.wallpaper_none);
            return;
        }
        if (WallpaperRotation.CHOICE_SCENIC.equals(chosen)) {
            sub.setText(R.string.wallpaper_scenic_auto);
            return;
        }
        if (chosen != null) {
            sub.setText(WallpaperRotation.friendlyName(chosen));
            return;
        }
        SharedPreferences rot = getSharedPreferences("wallpaper_rotation", MODE_PRIVATE);
        String currentVideo = rot.getString("video_image", "");
        if (!currentVideo.isEmpty()) {
            sub.setText("Auto \u00B7 " + WallpaperRotation.friendlyName(currentVideo));
        } else {
            sub.setText(R.string.wallpaper_theme_default);
        }
    }

    private void showWallpaperPicker() {
        File dir = Config.dir(this);
        List<File> videos = WallpaperRotation.videos(dir == null ? null : new File(dir, "videos"));
        List<File> images = new ArrayList<>(WallpaperRotation.images(dir == null ? null : new File(dir, "wallpapers")));

        List<String> keys = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        keys.add(null);
        labels.add(getString(R.string.wallpaper_theme_default));
        for (File v : videos) {
            keys.add(v.getName());
            labels.add("Live: " + WallpaperRotation.friendlyName(v.getName()));
        }
        if (!images.isEmpty()) {
            keys.add(WallpaperRotation.CHOICE_SCENIC);
            labels.add(getString(R.string.wallpaper_scenic_auto));
            for (File img : images) {
                keys.add(img.getName());
                labels.add(WallpaperRotation.friendlyName(img.getName()));
            }
        }
        keys.add(WallpaperRotation.CHOICE_NONE);
        labels.add(getString(R.string.wallpaper_none));

        SharedPreferences choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        int checked = current == null ? 0 : Math.max(0, keys.indexOf(current));

        new AlertDialog.Builder(this)
                .setTitle(R.string.quick_wallpaper)
                .setSingleChoiceItems(labels.toArray(new String[0]), checked, (dialog, which) -> {
                    dialog.dismiss();
                    String pick = keys.get(which);
                    SharedPreferences.Editor ed = choices.edit();
                    if (pick == null) ed.remove(Config.WALLPAPER_CHOICE_KEY);
                    else ed.putString(Config.WALLPAPER_CHOICE_KEY, pick);
                    ed.putLong(Config.SETTINGS_REVISION_KEY,
                            choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
                    finish();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void nextLiveScene() {
        if (soundEngine != null) soundEngine.playSelect();
        SharedPreferences choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        SharedPreferences rot = getSharedPreferences("wallpaper_rotation", MODE_PRIVATE);
        rot.edit().putBoolean("force_next_video", true).apply();
        // If pinned to a single scene or scenic/none, return to auto-rotate live videos so Next advances through all videos.
        if (choices.contains(Config.WALLPAPER_CHOICE_KEY)) {
            choices.edit().remove(Config.WALLPAPER_CHOICE_KEY)
                    .putLong(Config.SETTINGS_REVISION_KEY,
                            choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1)
                    .apply();
        }
        finish();
    }

    private void bindWifi() {
        TextView sub = findViewById(R.id.subWifi);
        ImageView icon = findViewById(R.id.iconWifi);
        String text = getString(R.string.offline);
        int iconRes = R.drawable.ic_wifi;
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            boolean online = false, wifi = false, ethernet = false;
            for (Network net : cm != null ? cm.getAllNetworks() : new Network[0]) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
                online = true;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) ethernet = true;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = true;
            }
            if (online && ethernet) {
                text = getString(R.string.ethernet);
                iconRes = R.drawable.ic_ethernet;
            } else if (online && wifi) {
                text = getString(R.string.connected);
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo info = wm != null ? wm.getConnectionInfo() : null;
                String ssid = info != null ? info.getSSID() : null;
                if (ssid != null) {
                    ssid = ssid.replace("\"", "").trim();
                    if (!ssid.isEmpty() && !ssid.contains("unknown") && !ssid.equals("0x")) text = ssid;
                }
            }
        } catch (Exception ignored) {
        }
        sub.setText(text);
        icon.setImageResource(iconRes);
    }

    private void renderWeather() {
        View aqiHeader = findViewById(R.id.quickAqiHeader);
        View aqiDot = findViewById(R.id.quickAqiDot);
        TextView aqiTitle = findViewById(R.id.quickAqiTitle);
        TextView aqiPm = findViewById(R.id.quickAqiPm);
        TextView aqiMeaning = findViewById(R.id.quickAqiMeaning);
        TextView weatherSummary = findViewById(R.id.quickWeatherSummary);

        WeatherNow.Line line = weatherNow == null ? null : weatherNow.line();
        if (line == null) {
            aqiHeader.setVisibility(View.GONE);
            aqiPm.setVisibility(View.GONE);
            aqiMeaning.setVisibility(View.GONE);
            weatherSummary.setText(R.string.quick_weather_empty);
            return;
        }
        if (line.hasAqi()) {
            Drawable dot = aqiDot.getBackground();
            if (dot != null) dot.mutate().setTint(line.aqiColor);
            aqiTitle.setText(line.aqiText);
            aqiHeader.setVisibility(View.VISIBLE);

            StringBuilder pm = new StringBuilder();
            if (line.pm25 >= 0) pm.append("PM2.5 ").append(line.pm25).append(" \u00B5g/m\u00B3");
            if (line.pm10 >= 0) {
                if (pm.length() > 0) pm.append(" \u00B7 ");
                pm.append("PM10 ").append(line.pm10).append(" \u00B5g/m\u00B3");
            }
            if (pm.length() > 0) {
                aqiPm.setText(pm.toString());
                aqiPm.setVisibility(View.VISIBLE);
            } else {
                aqiPm.setVisibility(View.GONE);
            }
            if (line.aqiMeaning != null && !line.aqiMeaning.isEmpty()) {
                aqiMeaning.setText(line.aqiMeaning);
                aqiMeaning.setVisibility(View.VISIBLE);
            } else {
                aqiMeaning.setVisibility(View.GONE);
            }
        } else {
            aqiHeader.setVisibility(View.GONE);
            aqiPm.setVisibility(View.GONE);
            aqiMeaning.setVisibility(View.GONE);
        }
        weatherSummary.setText(line.glyph.isEmpty() ? line.text : line.glyph + "  " + line.text);
    }

    private void launchScreensaver() {
        Intent dream = new Intent().setComponent(
                new ComponentName("com.android.systemui", "com.android.systemui.Somnambulator"));
        if (resolves(dream)) {
            launch(dream);
        } else {
            launch(SystemSettings.intent(this, Settings.ACTION_DREAM_SETTINGS));
        }
    }

    private void launchPicture() {
        Intent picture = new Intent(ACTION_PICTURE_SETTINGS);
        if (resolves(picture)) {
            launch(picture);
        } else {
            launch(SystemSettings.intent(this, Settings.ACTION_DISPLAY_SETTINGS));
        }
    }

    private void launchBluetooth() {
        Intent pair = new Intent().setComponent(
                new ComponentName("com.android.tv.settings", "com.android.tv.settings.accessories.AddAccessoryActivity"));
        if (resolves(pair)) {
            launch(pair);
            return;
        }
        Intent bt = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
        if (resolves(bt)) launch(bt);
        else launch(SystemSettings.intent(this, Settings.ACTION_SETTINGS));
    }

    private void openWeatherApp(String pkg) {
        if (pkg != null && !pkg.isEmpty()) {
            PackageManager pm = getPackageManager();
            Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (i == null) i = pm.getLaunchIntentForPackage(pkg);
            if (i != null) {
                launch(i);
                return;
            }
        }
        Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
    }

    private boolean resolves(Intent intent) {
        return getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null;
    }

    private void launch(Intent target) {
        if (soundEngine != null) soundEngine.playSelect();
        try {
            startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
