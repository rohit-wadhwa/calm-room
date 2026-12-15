#!/bin/zsh
# Copies the sky window videos into Calm Room's media folder on the projector (./push.sh <tv-ip>, or $CALM_TV, or ../.calm-tv).
# The app reads them from there with no storage permission. Reinstalling with build.sh keeps them; uninstalling deletes them.
set -e
cd "${0:A:h}"
TV="${1:-${CALM_TV:-$(cat "../.calm-tv" 2>/dev/null)}}"; [ -n "$TV" ] || { echo "Give the TV address: ./push.sh <tv-ip>, or set CALM_TV, or put it in .calm-tv" >&2; exit 1; }
T="$TV:5555"; D=/sdcard/Android/media/com.rw.calmroom   # Android 11 keeps adb out of Android/data
adb connect $T >/dev/null
adb -s $T shell am start -n com.rw.calmroom/.MainActivity >/dev/null; sleep 3   # the app creates its folder
for f in out/sky-*.mp4; do echo "push $f"; adb -s $T push "$f" $D/; done
adb -s $T shell ls -l $D
