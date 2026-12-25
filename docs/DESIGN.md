---
name: Dusk OnePlus C00 Design System
version: 3.3-dusk.13
platform: android-tv
device:
  model: OnePlus TV C00 (Cebu)
  os: Android TV 10 (API 29, 32-bit armeabi-v7a)
  ui_resolution: 1920x1080
  ram: 1.73 GiB
principles:
  - Subtlety over spectacle: no neon glow, no heavy borders, no glossy blur passes
  - Single top-left studio light source (315 deg specular sheen, soft downward elevation shadow)
  - 10-foot living-room legibility over bright or moving 1080p video scenes
  - Hardware discipline: zero per-frame blurs or TextureView readbacks; cache layers on GPU textures

typography:
  family: Outfit (@font/outfit, light/regular/medium)
  scale:
    clock: { size_sp: 52, weight: light, tracking: -0.04, color: "#FFFFFFFF", shadow: { color: "#C4000000", dy: 2, radius: 9 } }
    ampm: { size_sp: 15, weight: medium, tracking: 0.08, transform: uppercase, color: "#E0FFFFFF", shadow: { color: "#CC000000", dy: 1.5, radius: 6 } }
    date: { size_sp: 14, weight: regular, tracking: 0.14, transform: uppercase, color: "#E0FFFFFF", shadow: { color: "#CC000000", dy: 1.5, radius: 6 } }
    weather_icon: { size_sp: 16, weight: regular, color: "#F2FFFFFF", shadow: { color: "#CC000000", dy: 1.5, radius: 6 } }
    weather_line: { size_sp: 14, weight: regular, color: "#EBFFFFFF", shadow: { color: "#D9000000", dy: 1.5, radius: 6 } }
    aqi_line: { size_sp: 14, weight: regular, color: "#EBFFFFFF", shadow: { color: "#D9000000", dy: 1.5, radius: 6 } }
    tile_name_below: { size_sp: 14, weight: medium, tracking: 0.02, color: "#F5FFFFFF", rest_alpha: 0.86, focus_alpha: 1.0, shadow: { color: "#D9000000", dy: 1.5, radius: 6 } }
    tile_label_inside: { size_sp: 13, weight: regular, color: "#FFFFFFFF" }

colors:
  base_background: "#101324"
  divider: "#4DFFFFFF"
  aqi_tiers_us:
    good_0_50: "#FF34C759"
    moderate_51_100: "#FFF5C542"
    poor_101_150: "#FFFF9500"
    unhealthy_151_200: "#FFFF453A"
    severe_201_300: "#FFBF5AF2"
    hazardous_301_plus: "#FFD92B4B"
  harmony_clamps:
    source: 48x27 poster/still sampled off UI thread (never TextureView readback)
    rim_accent: { sat_range: [0.14, 0.42], value: 0.96, blend_toward_white: 0.67 }
    ambient_wash: { sat_range: [0.16, 0.48], value: 0.44, top_alpha: "0x42", bottom_alpha: "0x48" }
    scrim_surface: { sat_range: [0.10, 0.34], value: 0.12 }
    default_fallback: { rim: "#FFEAF0F8", ambient: "#FF3E5066", scrim: "#FF111520" }

surfaces:
  glass_focus:
    style: silk
    rim_stroke_dp: 1.75
    inset_pad_dp: 6
    outer_halo_rings: 12
    corner_sheen: { angle: 315, stops: ["#22FFFFFF", "#08FFFFFF", "#00FFFFFF"] }
    cache: LAYER_TYPE_HARDWARE
  tile_card:
    design_size_dp: [180, 101]
    corner_radius_dp: 16
    resting_elevation_dp: 5
    focus_translation_z_dp: 5
    bg_default: ["#FF262629", "#FF18181B"]
    bg_icon_shaded: { hue_sat_cap: 0.28, top_value: 0.19, bottom_value: 0.11 }
    foreground_focused: { sheen_angle: 315, sheen: ["#24FFFFFF", "#04FFFFFF", "#12000000"], stroke_dp: 1.25, stroke_color: "#48FFFFFF" }
    foreground_resting: { veil: ["#06000000", "#0E000000", "#22000000"], stroke_dp: 1.0, stroke_color: "#24FFFFFF" }
  top_pill:
    height_dp: 42
    icon_circle_width_dp: 42
    corner_radius_dp: 21
    elevation_dp: 2
    focused_bg: "#F5FFFFFF"
    resting_gradient: ["#2EFFFFFF", "#14FFFFFF"]
    resting_stroke: { width_dp: 1, color: "#38FFFFFF" }
  quick_settings_drawer:
    width_dp: 356
    corner_radius_dp: 24
    elevation_dp: 16
    panel_alpha: "0xEB"
    border_stroke_alpha: "0x34"
    tile_height_dp: 56
    tile_corner_radius_dp: 16
    tile_text_focused: "#FF141820"
    tile_text_resting: "#F2FFFFFF"
    tile_subtext_focused: "#B3141820"
    tile_subtext_resting: "#99FFFFFF"

layout:
  columns: 5
  dock_row: true
  rows_below_dock: 0
  dock_band: false
  fade_rows: true
  fade_top_height_dp: 48
  always_show_names: true
  weather_show_place: false
  root_padding_dp: { horizontal: 56, top: 26 }
  grid_padding_dp: { horizontal: 65, top_min: 10, bottom: 40 }
  dock_bottom_room_dp: 6

motion:
  reduced_motion: true
  animations: true
  focus_overshoot: false
  focus_spring: { stiffness: 620, damping_ratio: 0.88, min_visible_px: 0.5 }
  tile_focus_scale: 1.075
  tile_focus_ms: 165
  tile_unfocus_ms: 120
  banner_inner_zoom: 1.028
  ok_press_detent_scale: 0.94
  ok_press_detent_ms: 55
  directional_nudge_dp: 1.6
  pill_focus_scale: 1.045
  drawer_focus_scale: 1.032
  scroll_scrim_extra_dim_max: 0.18
  wallpaper_rotation_seconds: 150
  wallpaper_order: shuffle

audio:
  ui_sounds: true
  ui_sound_volume: 34
  usage: USAGE_MEDIA
  content_type: CONTENT_TYPE_SONIFICATION
  max_streams: 4
  move_cooldown_ms: 42
  edge_cooldown_ms: 130
  pitch_drift_range: [0.965, 1.035]
  max_stereo_pan_width: 0.28
  samples_44k_mono:
    nav: { file: res/raw/sfx_nav.wav, duration_ms: 30, character: damped warm felted wood tap }
    select: { file: res/raw/sfx_select.wav, duration_ms: 72, character: tactile switch detent + soft G4/D5 settle }
    edge: { file: res/raw/sfx_edge.wav, duration_ms: 40, gain_multiplier: 0.58, character: soft cushioned 155->88 Hz wall thud }
    drawer: { file: res/raw/sfx_drawer.wav, duration_ms: 76, gain_multiplier: 0.75, open_rate: 1.07, close_rate: 0.87 }
---

# Dusk on OnePlus C00 — Design Specification

## 1. Visual Philosophy & Contrast Discipline
Dusk runs behind 1080p looping live video scenes on a 65-inch display in a dim or mixed-light living room. Every detail obeys three restraints:
- **Spotlight, not glow-stick:** Unfocused cards carry a subtle dark depth veil (`tile_foreground` resting state) and whisper rim (`#24FFFFFF`). Focusing removes the veil, lifts the card `5dp` on Z, adds a `315°` top-left corner sheen, and wraps the card in `GlassView`'s `silk` halo (`1.75dp` tinted stroke + corner glint). Even pure white logos (`YouTube`, `Netflix`) stay comfortable to look at while unfocused.
- **Keep `reduced_motion: true` for scrolling, use `Motion.silk` for focus:** On the MediaTek MT5895 GPU (`1.73 GiB` RAM), full-screen grid animations or `withLayer()` tile animations steal frame budget from the hardware H.264 decoder. Always keep list/grid scrolls and entrance fades disabled via `reduced_motion: true`, while letting `GlassView` (hardware layer cached) glide on `Motion.silk` (`620f / 0.88`) and animating simple tile `scale`/`translation` properties without offscreen buffers.
- **No raw white bloat or location clutter:** The top-left weather and AQI lines hide the city name (`weather_show_place: false`), render `AQI <value> · <tier>` cleanly in the exact `14sp` Outfit Regular weight as weather, and stay legible over bright scenes via layered dark shadows (`#C4000000`–`#D9000000`) plus `wallpaper_dim: 22` top/bottom edge scrims.

## 2. Dynamic Wallpaper Color Harmony
- **Never sample video frames directly:** `TextureView` readbacks (`PixelCopy`) stall UI rendering. All color extraction runs off the main thread in `WallpaperPlayer` on the decoded startup poster/still (`WallpaperPalette.fromBitmap`) before creating the `HARDWARE` texture.
- **Guard saturation & brightness:** Saturation and value are clamped (`rim_accent` blended toward white, `scrim_surface` held at `12%` brightness) so red, yellow, or bright cyan wallpapers shift the atmosphere, `silk` halo, `VideoWallpaperPlayer` scrim, and Quick Settings drawer (`#panel`) cohesively without oversaturating on TV picture modes.
- **Sabrina Kiss exception:** `08-sabrina-kiss.mp4` shifts upward by `1/8` display height in `VideoWallpaperPlayer.updateFraming()` so the kiss stays above the 5-tile dock; its lower fade uses the active `scrimColor` so the crop never leaves a mismatched band.

## 3. Tactile Audio & Etiquette
- **Independent of system sound effects:** OnePlus C00 keeps `system/sound_effects_enabled = 0`. Never rely on `View.playSoundEffect()`. All Home and Quick Settings feedback routes through `UiSoundEngine` (`SoundPool`, `USAGE_MEDIA`) so TV volume/mute keys govern it naturally across speakers and HDMI ARC.
- **Silence outside deliberate remote presses:** Navigation ticks (`sfx_nav`) fire only when a `DPAD_*` key landed within `260 ms` and deduplicate against layout/refit passes (`lastMoveSoundAt != lastDpadAt`). Audio automatically suppresses when TV `STREAM_MUSIC` is muted or external audio playback is active (`AudioManager.isMusicActive()`).

## 4. Layout & Safe Zones
- **Overscan & clean bottom resting state:** Outer root keeps `56dp` side padding and `26dp` top padding; the grid uses `65dp` horizontal padding and `BOTTOM_ROOM_DP = 6` so the 5 dock apps (`SmartTube`, `Netflix`, `Prime Video`, `JioHotstar`, `PlayStation 5`) sit cleanly without peeking row 2 at rest. Pressing **Down** reveals all apps in a 5-column grid while fading row 1 under the header (`TopFade` `48dp`) and deepening the backdrop scrim (`scrollDimView` up to `+18%`).
- **OnePlus & Home buttons:** `com.google.android.tvlauncher` and `com.oneplus.tv.launcher` stay disabled only for user `0`; `.MainActivity` handles both `HOME` and `com.oneplus.tv.intent.category.HOME`. Keep `Restore OnePlus Home.command` and [Dusk/Weather/config.json](Dusk/Weather/config.json) synced with any launcher key additions.

## 5. Key Implementation Files
| Responsibility | File |
|---|---|
| Theme preset & runtime flags | [Dusk/Weather/config.json](Dusk/Weather/config.json) |
| Config schema & SharedPreferences overrides | [.work/launcher/app/src/main/java/com/gathin/tvhome/Config.java](.work/launcher/app/src/main/java/com/gathin/tvhome/Config.java) |
| Synthesized UI audio & `SoundPool` engine | [.work/launcher/app/src/main/java/com/gathin/tvhome/UiSoundEngine.java](.work/launcher/app/src/main/java/com/gathin/tvhome/UiSoundEngine.java) |
| Poster/still perceptual color extraction | [.work/launcher/app/src/main/java/com/gathin/tvhome/WallpaperPalette.java](.work/launcher/app/src/main/java/com/gathin/tvhome/WallpaperPalette.java) |
| Focus halo (`silk` / `rim` / `halo`) | [.work/launcher/app/src/main/java/com/gathin/tvhome/GlassView.java](.work/launcher/app/src/main/java/com/gathin/tvhome/GlassView.java) |
| Spring parameters (`silk` & `reduce`) | [.work/launcher/app/src/main/java/com/gathin/tvhome/Motion.java](.work/launcher/app/src/main/java/com/gathin/tvhome/Motion.java) |
| Tile shading, icon gradients, press detent | [.work/launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java](.work/launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java) |
| Resting vs focused tile spotlight drawable | [.work/launcher/app/src/main/res/drawable/tile_foreground.xml](.work/launcher/app/src/main/res/drawable/tile_foreground.xml) |
| Wallpaper scrim & Sabrina `1/8` framing | [.work/launcher/app/src/main/java/com/gathin/tvhome/VideoWallpaperPlayer.java](.work/launcher/app/src/main/java/com/gathin/tvhome/VideoWallpaperPlayer.java) |
| Home integration, springs & scroll dim | [.work/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java](.work/launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java) |
| Harmonized Quick Settings drawer | [.work/launcher/app/src/main/java/com/gathin/tvhome/QuickSettingsActivity.java](.work/launcher/app/src/main/java/com/gathin/tvhome/QuickSettingsActivity.java) |
