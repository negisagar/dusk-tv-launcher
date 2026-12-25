# Dusk — Android TV Home & Weather Glance

Minimalist Android TV launcher & Open-Meteo Weather/AQI add-on tuned for living-room 1080p TVs (including OnePlus TV C00 / Cebu, Android TV 10+), forked from [LostInInaka's CleanYourTV fork](https://github.com/LostInInaka/cleanyourtv/tree/2739941d11c3153692af027a23db368a2222169f) and upstream [Gathin23/cleanyourtv](https://github.com/Gathin23/cleanyourtv).

| Home Screen (Docked 5-Column Layout) | Obsidian App Grid & `icon_tiles` |
| :---: | :---: |
| ![Dusk Home](docs/screenshots/home.png) | ![Dusk App Grid](docs/screenshots/apps.png) |

## Key Enhancements (`3.3-dusk.14`)

- **Sub-200ms `HOT` Home Return:** [`MemoryTrimPolicy`](launcher/app/src/main/java/com/gathin/tvhome/MemoryTrimPolicy.java) frees full-screen wallpaper/video state on `TRIM_MEMORY_BACKGROUND`/`MODERATE` while keeping decoded app tiles warm until critical memory pressure, cutting streaming-app-to-Home transitions from ~2.1s down to `~150–209ms`.
- **Zero-Stall Async Hardware Decoder Teardown:** [`VideoWallpaperPlayer`](launcher/app/src/main/java/com/gathin/tvhome/VideoWallpaperPlayer.java) runs `MediaPlayer` `stop()`/`reset()`/`release()` asynchronously on a serialized single-thread `codecExecutor` with pending-release handoff gating so `onPause()` never blocks streaming apps and two OMX decoders never contend concurrently.
- **Single-Task OnePlus Button Routing:** [`HomeAliasActivity`](launcher/app/src/main/java/com/gathin/tvhome/HomeAliasActivity.java) funnels `LEANBACK_LAUNCHER` and `com.oneplus.tv.intent.category.HOME` into `MainActivity`'s single `Stack #0` Home task with zero focus/glass blanking on `REFOCUS`.
- **Cohesive Obsidian Tile Cards (`icon_tiles`):** Configures stark white OEM/Play Store banners (`icon_tiles` in `config.json` / `config.xml`) to render as subtly hue-tinted obsidian cards (`shadedBackdrop`) with centered marks and clean single-line labels beneath tiles.
- **Tactile Audio, Silk Motion & Wallpaper Harmony:** Self-contained PCM `SoundPool` navigation/selection engine (`UiSoundEngine`), off-thread palette extraction (`WallpaperPalette`), Google TV-style Quick Settings drawer (`QuickSettingsActivity`), and 150s non-repeating shuffle bag video rotation with scenic mood fallback.
- **Weather & US AQI Add-On (`addons/weather-glance`):** Open-Meteo weather + PM2.5/PM10/US AQI severity tier provider surfaced cleanly under the clock.

## Build & Run Unit Tests

```zsh
gradle -p launcher :app:testReleaseUnitTest :app:assembleRelease :weather:testReleaseUnitTest :weather:assembleRelease
```

Prebuilt release APKs (`Dusk-3.3-dusk.14.apk`, `WeatherGlance-1.1.apk`, and `SHA256SUMS`) are available on [GitHub Releases](../../releases).

## Design & Recovery

- See [docs/DESIGN.md](docs/DESIGN.md) for typography, spacing, harmony clamps, and layer rules.
- Use [`scripts/restore-stock-home.sh`](scripts/restore-stock-home.sh) (`TV_HOST=<tv-ip> ./scripts/restore-stock-home.sh`) to restore Android TV's stock Home & Backdrop screensaver at any time.
- **License:** MIT (`LICENSE`); Outfit typeface licensed under SIL OFL 1.1 (`launcher/FONT-LICENSE-OFL.txt`).
