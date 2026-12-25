# Aftertone Indie Library — no Spotify dependency

Separate Android preview package `com.rawnacc.aftertoneindie.library` (1.1-library). Earlier Aftertone apps remain installed; their local data is not transferred. Original offline music imports, search, playlists and themes remain available.

## Online library
- Seven manually selected catalogue entries: historical classical compositions with CC0 recording licenses on their Wikimedia Commons / Musopen source pages.
- Browse the complete starter library immediately, or search offline metadata by composer, title, piano or classical. No reliance on Openverse availability. No audio is bundled and there is no commercial streaming catalogue.
- Before playing, review the original source and confirm the recording and composition rights and source availability. The playback service only accepts the curated catalogue IDs. Music is streamed from the listed HTTPS source on request; no Spotify access or ad bypass.
- Save catalogue entries in playlists; native foreground media playback provides play/pause, seek and stop. Imported files remain local. Network, codec and source availability can affect playback.

## Build and test
- JDK 17, Gradle 8.9, Android SDK 35. Run `gradle :app:assembleDebug` or use the GitHub Actions preview.
- Install on Android 8+. Open Discover online, check the seven starter entries, search for Piano and Chopin, review a source and test playback. Test seek, pause, stop, screen lock, playlist persistence and local import on device.
- This is a debug preview, not a released production app. No source audio is distributed with this repo. Original code is MIT licensed.
