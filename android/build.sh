#!/bin/bash
# Builds and (with "install") installs the Calm Room app on the projector. No Gradle: aapt2 + javac + d8 + apksigner.
set -e
cd "$(dirname "$0")"
# Defaults are the Homebrew paths on a Mac; CI sets CALM_JDK and CALM_SDK.
export JAVA_HOME="${CALM_JDK:-/opt/homebrew/opt/openjdk@17}"; SDK="${CALM_SDK:-/opt/homebrew/share/android-commandlinetools}"
BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar; J=$JAVA_HOME/bin
rm -rf out && mkdir -p out/classes out/assets
cp ../index.html out/assets/ && cp -R ../media out/assets/media
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/app.unsigned.apk -I $JAR --manifest AndroidManifest.xml -A out/assets out/res.zip
$J/javac -source 8 -target 8 -nowarn -cp $JAR -d out/classes src/com/rw/calmroom/MainActivity.java
$BT/d8 --lib $JAR --min-api 21 --output out $(find out/classes -name '*.class')
(cd out && zip -q -j app.unsigned.apk classes.dex)
$BT/zipalign -f 4 out/app.unsigned.apk out/app.aligned.apk
[ -f calmroom.keystore ] || [ -n "$CI" ] || $J/keytool -genkeypair -keystore calmroom.keystore -storepass android -keypass android -alias calmroom -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Calm Room" 2>/dev/null
$BT/apksigner sign --ks calmroom.keystore --ks-pass pass:android --key-pass pass:android --out calm-room.apk out/app.aligned.apk
rm -rf out calm-room.apk.idsig; ls -la calm-room.apk
# ./build.sh install <tv-ip> -> install on an Android TV or projector with network (ADB) debugging on.
# Without <tv-ip> it uses $CALM_TV, then the address in ../.calm-tv (git-ignored).
if [ "$1" = install ]; then TV="${2:-${CALM_TV:-$(cat "../.calm-tv" 2>/dev/null)}}"; [ -n "$TV" ] || { echo "Give the TV address: ./build.sh install <tv-ip>, or set CALM_TV, or put it in .calm-tv" >&2; exit 1; }
  T="$TV:5555"; adb connect $T >/dev/null; adb -s $T install -r calm-room.apk; fi
