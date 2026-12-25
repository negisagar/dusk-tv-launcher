#!/bin/zsh
# Restore Android TV / OnePlus TV stock Home and Google Backdrop screensaver. All user data stays in place.
set -eu
TV_IP="${TV_HOST:-${1:-}}"
if [[ -z "$TV_IP" ]]; then
  echo "Usage: TV_HOST=<tv-ip> $0   or   $0 <tv-ip>"
  exit 1
fi
TV="$TV_IP:5555"
adb connect "$TV" || true
if [[ "${2:-}" == "--check" || "${1:-}" == "--check" ]]; then
  adb -s "$TV" shell 'pm path com.google.android.tvlauncher; cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME; settings get secure screensaver_components'
  exit 0
fi
adb -s "$TV" shell 'pm default-state --user 0 com.google.android.tvlauncher || pm enable --user 0 com.google.android.tvlauncher
pm default-state --user 0 com.oneplus.tv.launcher || pm enable --user 0 com.oneplus.tv.launcher
cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity
settings put secure screensaver_components com.google.android.backdrop/.Backdrop
input keyevent KEYCODE_HOME'
adb disconnect "$TV"
