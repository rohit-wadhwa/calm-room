#!/bin/bash
# Rebuilds media/sound/*.mp3 from Mixkit free-licence sound effects (Mixkit id -> app name, loudness target).
# The raw files are not kept in git: Mixkit's licence allows using them inside the app, not redistributing them.
# Needs curl and ffmpeg. Run once on a fresh checkout, before android/build.sh.
set -e
cd "$(dirname "$0")/.." && mkdir -p sky/src/audio media/sound
mk() { id=$1; out=$2; lufs=$3; f=sky/src/audio/$id.mp3
  [ -s "$f" ] || curl -fsSL -o "$f" "https://assets.mixkit.co/active_storage/sfx/$id/$id-preview.mp3"
  d=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$f")
  ffmpeg -v error -y -i "$f" -af "loudnorm=I=$lufs:TP=-2:LRA=11,afade=t=in:d=1.5,afade=t=out:st=$(echo "$d-1.5" | bc):d=1.5" -ar 44100 -ac 2 -b:a 112k "media/sound/$out.mp3"
  echo "$out <- mixkit $id"; }
mk 1247 rain -22;  mk 1248 glass -24;  mk 2658 wind -26;     mk 1238 breeze -26
mk 2472 birds -26; mk 2467 birds2 -26; mk 1153 blizzard -27; mk 2475 crickets -28; mk 2459 crickets2 -28
for id in 1296 1297 1278 1298 1292 1294; do mk $id thunder-$id -18; done
