#!/usr/bin/env bash
# Usage: tools/measure-jank.sh <serial> [swipe-up|close|scroll|tap-through]; refuses debug builds.
set -uo pipefail

serial="${1:-}"
gesture="${2:-swipe-up}"
release_package="com.openvuture.palvera"

if [[ -z "$serial" ]]; then
  echo "usage: tools/measure-jank.sh <serial> [swipe-up|close|scroll|tap-through]" >&2
  echo "connected:" >&2
  adb devices | tail -n +2 >&2
  exit 2
fi

adb_shell() { adb -s "$serial" shell "$@"; }

home_activity=$(adb_shell dumpsys window | grep -m1 mCurrentFocus || true)
if [[ "$home_activity" == *".debug/"* ]]; then
  echo "refusing to measure a debug build: $home_activity" >&2
  echo "install the release APK first:" >&2
  echo "  ./tools/package-apk.sh && adb -s $serial install -r dist/palvera-*-release.apk" >&2
  echo "  adb -s $serial shell cmd package set-home-activity $release_package/com.openvuture.palvera.HomeActivity" >&2
  exit 1
fi

# Read the real screen size rather than assuming a phone.
read -r width height < <(adb_shell wm size | sed 's/.*: //' | tr 'x' ' ')
mid_x=$((width / 2))

warm_and_run() {
  case "$gesture" in
    swipe-up)
      adb_shell input keyevent KEYCODE_HOME
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 88 / 100)) "$mid_x" $((height * 52 / 100)) 300
      ;;
    close)
      # Drag shut from the middle: the settle animation's release point is where the stall was.
      adb_shell input keyevent KEYCODE_HOME
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 88 / 100)) "$mid_x" $((height * 40 / 100)) 300
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 30 / 100)) "$mid_x" $((height * 55 / 100)) 250
      ;;
    scroll)
      adb_shell input swipe "$mid_x" $((height * 88 / 100)) "$mid_x" $((height * 38 / 100)) 250
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 70 / 100)) "$mid_x" $((height * 30 / 100)) 300
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 30 / 100)) "$mid_x" $((height * 70 / 100)) 300
      ;;
    tap-through)
      adb_shell input keyevent KEYCODE_HOME
      sleep 1
      adb_shell input swipe "$mid_x" $((height * 88 / 100)) "$mid_x" $((height * 52 / 100)) 300
      sleep 1
      adb_shell input keyevent KEYCODE_HOME
      ;;
    *)
      echo "unknown gesture: $gesture" >&2
      exit 2
      ;;
  esac
}

# A cold composition is not what anyone complains about; run it once untimed.
warm_and_run >/dev/null 2>&1
sleep 1

adb_shell dumpsys gfxinfo "$release_package" reset >/dev/null 2>&1
warm_and_run >/dev/null 2>&1
sleep 2

echo "gesture: $gesture on $serial (${width}x${height})"
adb_shell dumpsys gfxinfo "$release_package" \
  | grep -E "Total frames|Janky frames:|percentile|Slow UI thread|Missed Vsync|bitmap uploads|issue draw"

echo
echo "Budget is 8.3ms at 120Hz and 16.7ms at 60Hz. A 90th percentile above the budget, or any"
echo "'Slow UI thread', is main-thread work: composition, measure or layout. GPU percentiles"
echo "above it are drawing: overdraw, offscreen layers, blur."
