# Aftertone — Android music player

Original music management app with a customizable interface. The local player uses audio files that you select and import. The optional Spotify Remote screen controls playback in the separately installed official Spotify app. No music, accounts or subscription access is bundled.

## Android build
1. Install Android Studio, Android SDK 35, and JDK 17 (or compatible Android Studio embedded JDK).
2. Open the repository root in Android Studio. Use Gradle 8.9 with Android Gradle Plugin 8.7.3, selecting an installed Gradle distribution in Android Studio if prompted. The Gradle wrapper is not bundled.
3. Sync the project. Run on a connected Android 8.0+ device, or choose Build > Build App Bundle(s) / APK(s) > Build APK(s).
4. Install the generated debug APK from app/build/outputs/apk/debug/app-debug.apk.

## Browser preview
Open app/src/main/assets/index.html in a modern Chromium browser. Click Import tracks and choose local audio. Imported copies are stored in IndexedDB if available; favorites, playlists and theme are saved locally. For the most reliable browser storage, serve the file through a local HTTP web server, e.g. python -m http.server 8000 in the assets folder.

Features: local audio import, library search, favorites, metadata editing, playlists, recent tracks, queue, seek, next/previous, shuffle and queue repeat, six accents and dark/light mode. Device-specific supported audio codecs apply. The local library does not request media-wide storage access. The optional Spotify Remote SDK uses internet access for initial connection. Background playback across screen lock is not guaranteed (no Android foreground media service). The original offline project had static browser checks but no native-device verification. This branch adds remote controls; compile and test it on Android before relying on it.

Imported copies are removed from app storage when a track is deleted; the original device files are not deleted. Uninstalling the app clears its local collection.

## Spotify Remote (Android only)

1. Sign in to the official Spotify Android app and ensure your account and developer app are eligible under Spotify's current rules.
2. Open Aftertone > **Spotify controls**. Copy the package name (`com.rawnacc.aftertone`) and signing SHA-1 shown under Developer setup. Register both in your Spotify Developer Dashboard app settings. The exact fingerprint depends on the APK signer; re-register it if it changes after rebuilding.
3. In the same settings add the exact redirect URI `aftertone://callback`.
4. Paste your Spotify Developer Client ID into Aftertone and tap Connect to Spotify; approve the permission in Spotify. Only the Client ID is stored in local private app preferences. Never enter a Client Secret.
5. Start a track in Spotify. Aftertone displays the current track and artist and controls play/pause, next, previous and seeking where available. Open in Spotify links to the official app. Disconnecting leaves Spotify playback alone. When returning from another app, reconnect if needed.

The Spotify section does not stream or cache Spotify audio itself, bypass subscription limits, use the Web API, or expose account credentials. The app uses official App Remote SDK 0.8.0 with its built-in user authorization and requires Spotify to be installed. The HTML browser preview remains local-only. Spotify's account and developer terms apply.

## License
MIT for the original project code. The bundled unmodified Spotify App Remote SDK is Apache-2.0; see `third-party/spotify-app-remote/`. No audio content is provided under either license.
