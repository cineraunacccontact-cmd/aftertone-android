# Aftertone Independent — no Spotify dependency

A separate Android preview package (`com.rawnacc.aftertone.independent`) so earlier Aftertone builds and their local libraries can remain installed. Original offline music import, search, playlists and themes remain available. No advertisements are injected by Aftertone.

## Online discovery
- Search metadata from Openverse, filtered to music records marked CC0 or Public Domain Mark. No music is bundled in the app. No Spotify login, Web API, Premium patch or ad bypass is present.
- Openverse is a discovery index, not a rights guarantee or streaming service. Before playback, review the recording's original source and verify that both the composition and the recording are public domain/CC0 and the provider permits playback. If uncertain, don't play it. Each track requires confirmation; no automatic audio download or bulk access occurs. HTTPS sources only; unsupported or unavailable streams show an error. Attribution (title, creator, source, and metadata rights mark) is visible before playback.
- Save metadata into named online playlists; playback is manually selected and rights checked for each recording. Online audio plays in a native foreground media playback service with play/pause, seek, stop, notification controls and audio focus. Offline imports remain separate and are not uploaded; local browser playback may still have limitations while the phone is locked. Switching to a local track stops online playback.
- A catalogue without ads from Aftertone is not Spotify's commercial music catalogue or a promise that third-party sources never contain ads. Openverse results and sources can change.

## Build and test
1. Install JDK 17, Gradle 8.9, Android SDK 35 and Android Studio, or use the included GitHub Actions Android preview build.
2. Run `gradle :app:assembleDebug`, install `app/build/outputs/apk/debug/app-debug.apk` on Android 8+.
3. Use Aftertone Independent home > Discover online > Open music. Test a query, review the source, and play a verified recording. Confirm pause, seek, screen-off playback, stop, playlist persistence and offline file import on device.

The app uses Android's native MediaPlayer for user-confirmed CC0/public-domain media; only metadata is retrieved during catalogue search. No third-party accounts, music or recordings are distributed with the source. Original code is MIT licensed.
