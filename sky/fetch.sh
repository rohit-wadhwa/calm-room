#!/bin/bash
# Downloads the Mixkit free-licence clips build_sky.py needs into src/video (file name = Mixkit id).
# They are kept out of git (about 500 MB); run this once on a fresh checkout, then python3 build_sky.py.
cd "$(dirname "$0")" && mkdir -p src/video
for id in 118 1706 3352 4033 4037 4038 4040 9606 9624 9680 9704 9782 14428 15972 17978 20749 21576 21584 21585 25106 26108 26112 32463 35040 39768 39770 46101 46203 47268 47698 47947 48328 48918 50936 50943 50944 51102 51105; do
  [ -s src/video/$id.mp4 ] || curl -fsSL -o src/video/$id.mp4 "https://assets.mixkit.co/videos/$id/$id-720.mp4" || echo "failed: $id"
done
ls src/video | wc -l
