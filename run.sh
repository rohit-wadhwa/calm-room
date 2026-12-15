#!/bin/zsh
# Opens Calm Room on the projector's Chrome. Serves this folder on the Mac's Wi-Fi address
# (LAN only) for 3 minutes while the page loads, then stops; the page keeps running by itself.
cd "${0:A:h}"
TV="${1:-${CALM_TV:-$(cat ".calm-tv" 2>/dev/null)}}"; [ -n "$TV" ] || { echo "Give the TV address: ./run.sh <tv-ip>, or set CALM_TV, or put it in .calm-tv" >&2; exit 1; }
IP=$(ipconfig getifaddr en0); S="$TV:5555"
adb connect $S >/dev/null
WWW=$(mktemp -d); cp index.html "$WWW/" && cp -R media "$WWW/media"    # serve only the page and its media, never the keystore
python3 -m http.server 8080 --bind "$IP" --directory "$WWW" >/dev/null 2>&1 &
SRV=$!
sleep 1
adb -s $S shell am force-stop com.softwinner.TvdVideo </dev/null
adb -s $S shell am force-stop com.android.chrome </dev/null
adb -s $S shell am start -a android.intent.action.VIEW -d "http://$IP:8080/?t=$(date +%s)" com.android.chrome </dev/null >/dev/null
echo "Calm Room opening on the projector. Press OK on the remote to begin."
sleep 180; kill $SRV 2>/dev/null; rm -rf "$WWW"
