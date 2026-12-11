# Mplay — Offline Android Music Player

Native Android music player with **fullscreen synchronized lyrics** as the main feature.

- **Fully offline** (no INTERNET permission)
- Jetpack Compose + Material 3 (dark)
- Media3 ExoPlayer + MediaSessionService (background, notification, lock screen)
- Local music via MediaStore
- LRC + embedded lyrics
- Playlists & Favorites (Room)
- Portrait only

## Requirements

- Android 12+ (API 31)
- No PC / Android Studio needed for building

## How to build APK (GitHub Actions)

1. Create a new GitHub repository.
2. Push all files from this project to the `main` branch.
3. Go to **Actions** tab → workflow **Build Mplay APK** will run automatically.
4. When finished, open the workflow run → **Artifacts** → download **Mplay-debug-apk**.
5. Install the APK on your device (enable “Install from unknown sources” if needed).

You can also trigger the build manually via **Actions → Build Mplay APK → Run workflow**.h

## Project structure (SPCK Editor)

```
Mplay/
├── .github/workflows/android.yml
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/mplay/music/   ← all Kotlin sources
│       └── res/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── README.md
```

Copy every file with the exact path shown. Do not omit any file.

## Features

| Feature | Status |
|---------|--------|
| Scan local music (MediaStore) | ✅ |
| Songs / Albums / Artists | ✅ |
| Search | ✅ |
| Play / Pause / Next / Previous / Seek | ✅ |
| Shuffle / Repeat (off / one / all) | ✅ |
| Background playback + notification | ✅ |
| Lock screen controls | ✅ |
| LRC parser (multi-timestamp, offset, Unicode) | ✅ |
| Embedded lyrics | ✅ |
| Synchronized + Static lyrics | ✅ |
| Fullscreen lyrics (immersive, keep screen on) | ✅ |
| Manual LRC picker | ✅ |
| Playlists | ✅ |
| Favorites | ✅ |
| Settings (font size, spacing, sort, etc.) | ✅ |
| Dark minimal UI | ✅ |
| Portrait only | ✅ |
| No internet | ✅ |

## Permissions

- `READ_MEDIA_AUDIO` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 12)
- `POST_NOTIFICATIONS` (Android 13+)
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- `WAKE_LOCK` (optional keep-screen-on)

## Notes

- Album art is currently a placeholder (to keep dependencies minimal). Real album art can be added later with a local image loader.
- Debug APK is unsigned and ready for sideloading.
- For release signing, add a second job in the workflow using GitHub Secrets (not required for testing).

## License

Use freely for personal / educational purposes.
