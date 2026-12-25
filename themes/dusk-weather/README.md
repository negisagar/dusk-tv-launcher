# Dusk Weather Theme

Theme preset (`config.json`) plus 14 scenic fallback wallpapers (`wallpapers/*.jpg`).

Optional looping MP4 video backgrounds are intentionally not tracked in Git. To enable live video wallpapers, copy silent 1080p H.264 `.mp4` clips into `/sdcard/Android/data/com.gathin.tvhome/files/videos/` and optional matching `.jpg` startup posters into `files/posters/`:

```zsh
adb push themes/dusk-weather/config.json /sdcard/Android/data/com.gathin.tvhome/files/config.json
adb push themes/dusk-weather/wallpapers /sdcard/Android/data/com.gathin.tvhome/files/wallpapers
```
