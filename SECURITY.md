# Security policy

## Reporting a vulnerability

Please report security problems privately, not in a public issue:
[Report a vulnerability](https://github.com/rohit-wadhwa/calm-room/security/advisories/new) (GitHub private vulnerability reporting).

Include what you found, how to reproduce it, and which version (release tag or commit) you tested. You should get a reply within a week.

## Supported versions

Only the latest release gets fixes.

## What this project does to stay safe

- The app asks for no internet-facing permissions beyond network access, has no accounts, ads or analytics, and stores nothing outside its own folder.
- The JavaScript bridge only accepts HTTPS video URLs or files inside the app's own media folder, and live-camera ids must match YouTube's id format.
- `main` cannot be force-pushed or deleted, changes go through pull requests, and release tags cannot be moved.
- CodeQL, secret scanning with push protection, and Dependabot run on every push.
- Release APKs are built by GitHub Actions from a tag, signed with a key kept only as an encrypted repository secret.
