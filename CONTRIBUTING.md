# Contributing to Calm Room

Thanks for helping. Calm Room is a small hobby project, so keep changes small and calm.

## Good first contributions

- **A new live sky camera.** Add `{ id, n, lat, lon }` to `LIVE_CAMS` in `index.html`. The stream must be a public 24/7 YouTube live stream that allows embedding, point mostly at the sky, and show no people's faces up close. Add `stars: true` for night-sky cameras. Say in the pull request what it looks like at sunrise or sunset.
- **A new surprise** for the sky window (something that drifts past). It must be original drawing code, not a copy of a character, logo or game asset.
- **Fixes** for other Android TVs and projectors.

## Rules

- Media must be free to use: public domain, or a licence that allows it in an app. Do not commit Mixkit files; add their ids to `sky/fetch.sh` or `sky/build_sounds.sh` instead.
- No trackers, ads, analytics or new permissions.
- Keep the page working on the old WebView (Chrome 83): no optional chaining assignment, no top-level await, no CSS features newer than 2020.
- Never commit keystores, APKs, or `.env` files.

## How to test

1. Open `index.html` in a desktop browser for a quick look (arrow keys and Enter act as the remote).
2. `android/build.sh install <tv-ip>` to try it on a TV with network debugging on.
3. For a camera: `adb shell am start -S -n com.rw.calmroom/.MainActivity --es cam N`.

## Pull requests

One change per pull request, with a screenshot or short description of what it looks like on screen. By sending a pull request you agree that your contribution is released under the project's BSD 3-Clause licence.
