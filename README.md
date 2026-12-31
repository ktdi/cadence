# Cadence

Cadence is a fully offline Android music player inspired by Musicolet. It keeps the features people rely on — especially independent multi-queue playback — and wraps them in a modern Material 3 interface.

The app targets **Android 7.0 (API 24) and above**. It never requests the `INTERNET` permission and does not include ads, analytics, or network calls.

## Features

### Multi-queue engine
- Up to **20 independent queues**
- Create, rename, duplicate, reorder, clear, and delete queues
- Instant queue switching; each queue stores track order, current index, playback position, shuffle, and repeat in Room
- Play next, add to queue, and send to another queue

### Library
- Instant cached library load from Room, then incremental MediaStore sync using track id, date modified, and size
- Fast MediaStore scanner with manual rescan
- Minimum duration filter and folder exclude filters, opened from the Folders tab filter button or the library ⋮ menu
- Songs, folders (flat list and directory tree with breadcrumbs), albums, artists, album artists, genres, and playlists
- Settings to hide any of those library tabs (at least one stays visible) and to reorder them with Move Up / Move Down
- Settings to show Albums, Artists, Album artists, and Genres as a grid or a one-per-row list
- Settings to place the library tabs at the top or just above the mini-player
- Smart playlists: Favorites, Recently Added, Most Played, Recently Played, Never Played
- Local M3U / M3U8 import and export through the Storage Access Framework
- Instant search across songs, albums, artists, folders, and genres

### Playback
- Background playback with AndroidX Media3 `MediaLibraryService`
- Media notification, lock-screen controls, and Bluetooth / AVRCP metadata
- Gapless playback, configurable crossfade (0–12s), speed (0.5x–2.0x) and pitch
- A-B repeat, audio focus handling, pause on headset unplug
- Configurable headset single / double / triple click actions
- Equalizer, bass boost, virtualizer, reverb, and ReplayGain
- Sleep timer by minutes, after N tracks, or at the end of the current track, with volume fade-out

### Lyrics, tags, backup
- Embedded lyrics and sidecar `.lrc` files
- Synced karaoke view with auto-scroll, tap-to-seek, timing offset, and an in-app editor
- Single-track and batch tag editor, including cover art via the Photo Picker
- Scoped-storage writes: direct write on Android 9, `RecoverableSecurityException` on Android 10, `MediaStore.createWriteRequest` on Android 11+
- Local backup and restore of queues, playlists, favorites, play history, EQ presets, preferences, and library tab order/visibility

### Interface
- Material 3, edge-to-edge layout, light / dark / AMOLED themes
- Material You dynamic color on Android 12+ and custom accent colors
- Album-art Palette theming on Now Playing
- Mini-player with swipe to skip and tap / swipe up to expand
- Multi-select batch actions
- Home screen playback widget
- Responsive layout for compact 3" and 4" screens, with spacious sizing on standard phones
- Compact library tabs and a shorter bottom navigation bar so more of the library stays on screen

## Architecture

- Kotlin, Jetpack Compose, Material 3
- MVVM / unidirectional data flow with `StateFlow`
- Room for queues, playlists, favorites, history, presets, and the cached MediaStore library
- DataStore Preferences for settings
- Manual dependency injection through `AppContainer`
- Pure domain engines (`QueueEngine`, `LrcParser`, `M3uCodec`, `SmartPlaylistEngine`, `ReplayGainParser`) covered by JVM unit tests

## Build

Requirements:

- JDK 17 or newer
- Android SDK with `platforms;android-35` and `build-tools;35.0.0`

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Install on a device

1. Enable **Install unknown apps** for your file manager or `adb`.
2. Copy the APK to an Android 7.0+ device, or run:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

3. Open Cadence and grant audio access:
   - Android 7–12: storage / media permission
   - Android 13+: music and audio, plus notifications
4. Cadence scans the local library and stays offline after that.

## Permissions

| Permission | Why |
| --- | --- |
| `READ_EXTERNAL_STORAGE` (API 28–32) | Read local audio |
| `WRITE_EXTERNAL_STORAGE` (API 28) | Write tags on Android 9 |
| `READ_MEDIA_AUDIO` (API 33+) | Read local audio |
| `POST_NOTIFICATIONS` (API 33+) | Playback notification |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Background playback |
| `WAKE_LOCK` | Keep playback alive |
| `MODIFY_AUDIO_SETTINGS` | Equalizer and audio effects |

`INTERNET` is not declared. The merged manifest is checked to confirm it stays absent.
