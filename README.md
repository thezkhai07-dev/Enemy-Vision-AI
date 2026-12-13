# Enemy Vision AI — Last-Seen Tracker

Android companion app for Arena of Valor / Liên Quân tactical note-taking.

## Features
- Track up to five enemy heroes manually.
- Record the last area where each enemy was actually seen.
- Record an observed direction and show elapsed time since they disappeared from vision.
- Display cautious freshness labels: recent, getting old, or stale.
- Simple lane/jungle reference map.

## Fair-play and privacy
This app does **not** reveal hidden enemies or bypass Fog of War. It does not connect to the game, inspect memory or files, capture the screen, inject code, hook game functions, or intercept network traffic. All enemy information is entered manually by the player. Any route note is an observation, not a live location or guaranteed prediction.

## Build APK
The GitHub Actions workflow builds a debug APK on pushes to `main`. Open the Actions tab, select **Build Enemy Vision AI APK**, and download the `Enemy-Vision-AI-debug` artifact from a successful run.

## Requirements
- Android 8.0 (API 26) or newer.
