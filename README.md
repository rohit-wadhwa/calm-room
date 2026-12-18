# Calm Room

[![License: BSD-3-Clause](https://img.shields.io/badge/License-BSD_3--Clause-blue.svg)](LICENSE)
![Platform: Android TV / projector / web](https://img.shields.io/badge/platform-Android%20TV%20%C2%B7%20projector%20%C2%B7%20web-3ddc84)
[![Website](https://img.shields.io/badge/website-calm--room--rw.vercel.app-000000)](https://calm-room-rw.vercel.app/)
![No Gradle](https://img.shields.io/badge/build-no%20Gradle-informational)
[![Project page](https://img.shields.io/badge/project%20page-rohit--os.vercel.app-111819)](https://rohit-os.vercel.app/projects/calm-room/)

A calm ambient app for an Android projector or TV: a sky window (real weather footage, live sky cameras, a glass roof when the projector points at the ceiling) plus space scenes from real NASA photos. One `index.html` running in a small WebView wrapper. Works offline; live parts need Wi-Fi.

Built for a Beem 440 projector (Android 11, WebView Chrome 83) driven by its IR remote.

Project page, with a demo and the story behind it: [rohit-os.vercel.app/projects/calm-room](https://rohit-os.vercel.app/projects/calm-room/)

## See it

![Calm Room running on a projector: scene changes and the menu](docs/demo.gif)

![Calm Room menu on the projector](docs/menu.jpg)

![Eight weathers: clouds, clear, thunderstorm, rain, snow, fog, starry night, northern lights](docs/weathers.jpg)

| | |
|---|---|
| ![Clouds](docs/clouds.jpg) | ![Rain](docs/rain.jpg) |
| ![Snow](docs/snow.jpg) | ![Northern lights](docs/aurora.jpg) |
| ![Thunderstorm](docs/thunderstorm.jpg) | ![Loading screen](docs/loading.jpg) |

The full 40-second demo video (`calm-room-demo.mp4`) is attached to the [latest release](https://github.com/rohit-wadhwa/calm-room/releases/latest).

## Install

Download `calm-room.apk` from [Releases](https://github.com/rohit-wadhwa/calm-room/releases) and sideload it on an Android TV or projector (Android 7+), for example with `adb install calm-room.apk`. The sky videos are not in the APK; see [Sky videos](#sky-videos).

## Website

**Open it: [calm-room-rw.vercel.app](https://calm-room-rw.vercel.app/)**

The same `index.html` runs as a static site, full screen in a desktop browser or on an external monitor. Without the Android app it switches to browser mode: Sound, Menu and Full screen buttons in the top right corner (shown while the mouse moves), a Dim button (remembered), an About panel (I), the picture filling any screen shape, click the left or right half to change scene, click menu rows, and keyboard hints (arrows, Enter, Esc). Projector-only items (connect speaker, Bluetooth settings, opening the YouTube app) are hidden. Live sky cameras play through the YouTube IFrame API.

What the site leaves out, and what it does instead:

- **Sky videos** are not hosted yet, so the sky window draws its generated sky. To use real footage, upload the `sky-<weather>.mp4` files from `sky/out/` to a CDN folder and put its URL in the `calm-sky-base` meta tag in `index.html`.
- **Sounds** (`media/sound`, Mixkit) are not uploaded: their licence does not clearly cover redistribution on a public site. The soft drawn pad keeps playing instead.

Deploys: the Vercel project is connected to this repo (Vercel Git integration). Each pull request gets a preview and each push to `main` goes to production. `.vercelignore` is an allowlist, so only the page, its photos, `robots.txt`, `sitemap.xml` and `vercel.json` are uploaded; `media/sound` and `sky/` never leave this repo's working copy. `vercel.json` sets cache and security headers. On the website the sky window defaults to a wall window; the menu can switch it to a ceiling. Locally: `python3 -m http.server 8080` in this folder, then open http://localhost:8080 (on localhost the page uses `sky/out/` and `media/sound` if you built them).

## Build and install

```bash
android/build.sh install 192.168.1.50   # build and install on a TV or projector with network (ADB) debugging on
echo 192.168.1.50 > .calm-tv            # optional: remember the address (git-ignored), then just: android/build.sh install
```

Needs JDK 17 and the Homebrew Android command-line tools (aapt2, d8, apksigner, zipalign). No Gradle.

Run `sky/build_sounds.sh` once first: it downloads the Mixkit sound effects and makes `media/sound/*.mp3`. They are not in git because Mixkit's licence allows using them in an app but not passing the raw files on.

`android/calmroom.keystore` is not in git. The first build makes a new one; an APK signed with a different key will not install over an existing one, so uninstall first (that also deletes the sky videos on the device).

## Sky videos

```bash
sky/fetch.sh                 # download the Mixkit clips (kept out of git, ~500 MB)
python3 sky/build_sky.py     # build sky/out/sky-<weather>.mp4: seamless 2-3 min loops
sky/push.sh                  # copy them to /sdcard/Android/media/com.rw.calmroom/ on the projector
```

Without the videos the app draws a stand-in for each weather.

## What is in it

- **Sky window:** 8 weathers (clear, clouds, rain, thunderstorm, snow, fog, starry night, northern lights) plus a generated sky. The page draws birds, planes, raindrops, lightning, snow and fog on top of the video, with real recorded sounds (made by `sky/build_sounds.sh`).
- **Ceiling mode** (menu: Projector points at): the window becomes a glass roof. Rain falls toward you and splashes on the glass, snow lands and builds up at the edges, a bird walks on the glass seen from below.
- **Live sky camera:** public 24/7 YouTube streams (`LIVE_CAMS` in `index.html`), played muted behind the window frame. The app works out where the sun is at each camera and shows sunrises and sunsets first, then daylight, then star cameras at night. Stream ids change when owners restart them; refresh the list from YouTube's live search when cameras start failing.
- **Surprises** that change with the weather (kites, geese, meteors, the Space Station, lanterns and more). Menu: often, normal, rare or off.
- **Space scenes:** NASA photos in `media/` (public domain), newest Space Station photos fetched daily, and an Earth-from-orbit video.
- **Twinkling Stars:** a still night sky with the Milky Way, where each star slowly brightens and fades on its own cycle, and a shooting star now and then. Drawn in the page and kept cheap for the projector.
- **Light mode** (on by default in the app, menu: Screen): sky scenes show only the video and the window, with no birds or raindrops drawn on top, and drawn scenes run at 8 frames a second. It keeps the projector cooler and quieter. Separately, the app follows Android's thermal status: from the first warning level (75 °C on the Beem 440) drawn scenes slow to 4 frames a second, and at the throttling level (85 °C) everything slows to 1 frame a second and the music pauses until the projector cools. Turn it off for all the effects.

## Remote

| Button | Does |
|---|---|
| Left / right | change scene |
| Down then OK (on a sky scene) | window frame on / off |
| Up | quick bar: Dim, Sound, Music, Menu, About (◀ ▶ move, OK press) |
| Down | open the full menu |
| Play/Pause | next music station |
| OK | sound on / off; twice quickly holds the scene |
| Hold OK | connect the paired speaker |
| Back | close the menu, or exit |

**Music.** Menu → Sound → Music (or ▲ then ♪ on the remote) picks a station: Off, Lofi, Piano, Space or Bells (on the website also the ♪ Music button or M; S toggles sound). It is off by default and remembered. Every station is synthesised live in the page with Web Audio, so there are no music files and nothing to license; it plays under the rain and stops with Sound off and the sleep timer.

Testing a live camera: `adb shell am start -S -n com.rw.calmroom/.MainActivity --es cam 7` opens straight on camera 7 of `LIVE_CAMS`.

## Roadmap

Easiest first:

1. **Website (Vercel):** browser mode is done (see [Website](#website)). Left: host the sky videos on a CDN, decide about sounds, and a production domain.
2. **Chrome extension:** a new-tab page or a toolbar button that opens Calm Room full screen. Mostly packaging the website with a Manifest V3 `manifest.json`; live cameras need YouTube allowed in the extension's content security policy.
3. **Android TV app on Google Play:** the APK already runs on Android TV. Needs a Leanback launcher banner check, a Play Console listing, a privacy policy and target SDK updates.
4. **Fire TV and other TV stores:** later, if people ask.

## Contributing

Ideas, new live cameras and fixes are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Credits and thanks

- **Weather footage and sound effects:** [Mixkit](https://mixkit.co), under the [Mixkit free licences](https://mixkit.co/license/). They are downloaded by the scripts in `sky/` and are not part of this repository.
- **Space photos and the Earth-from-orbit video:** [NASA](https://images.nasa.gov) (with ESA, STScI and JPL for the Hubble, Webb and Juno images). NASA material is not copyrighted; see [NASA's media guidelines](https://www.nasa.gov/nasa-brand-center/images-and-media/). NASA does not endorse this app.
- **Live sky cameras:** the owners of each public YouTube stream listed in `LIVE_CAMS`. The app only embeds them with YouTube's own player; all rights stay with the stream owners.
- **Music:** generated in `index.html` (Web Audio). The Bells station plays the public-domain tunes *Silent Night* (Franz Gruber, 1818) and *Jingle Bells* (James Lord Pierpont, 1857) on its own music-box voice.
- **Sun position:** a standard approximate solar-position formula, so the app can show cameras where the sun is rising or setting.

## Support

Found it calming? [Buy me a coffee](https://www.buymeacoffee.com/rohit.wadhwa).

Problems: [open an issue](https://github.com/rohit-wadhwa/calm-room/issues).

## License

Code: BSD 3-Clause, see [LICENSE](LICENSE). Copyright (c) 2026 Rohit Wadhwa. Third-party media keeps its own licence, listed above.
