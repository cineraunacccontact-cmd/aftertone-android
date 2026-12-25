# Aftertone — Offline Android music player

Original music management app with a customizable interface. Uses only audio files that the user selects and imports. No songs, Spotify streaming, subscriptions, or third-party accounts are bundled.

## Android build
1. Install Android Studio, Android SDK 35, and JDK 17 (or compatible Android Studio embedded JDK).
2. Open the repository root in Android Studio. Use Gradle 8.9 with Android Gradle Plugin 8.7.3, selecting an installed Gradle distribution in Android Studio if prompted. The Gradle wrapper is not bundled.
3. Sync the project. Run on a connected Android 8.0+ device, or choose Build > Build App Bundle(s) / APK(s) > Build APK(s).
4. Install the generated debug APK from app/build/outputs/apk/debug/app-debug.apk.

## Browser preview
Open app/src/main/assets/index.html in a modern Chromium browser. Click Import tracks and choose local audio. Imported copies are stored in IndexedDB if available; favorites, playlists and theme are saved locally. For the most reliable browser storage, serve the file through a local HTTP web server, e.g. python -m http.server 8000 in the assets folder.

Features: local audio import, library search, favorites, metadata editing, playlists, recent tracks, queue, seek, next/previous, shuffle and queue repeat, six accents and dark/light mode. Device-specific supported audio codecs apply. The app does not request media-wide storage access or internet permission. Background playback across screen lock is not guaranteed (no Android foreground media service). Native APK compilation and on-device testing were not available in the build workspace; browser preview passed static syntax and structure checks but could not be run in this workspace.

Imported copies are removed from app storage when a track is deleted; the original device files are not deleted. Uninstalling the app clears its local collection.

## License
MIT for the original project code. No audio content is provided under this license.
