# Mplay

Mplay is an offline-first Android music player with local audio library browsing and imported lyrics.

## Requirements
- Android 12 (API 31) or newer
- JDK 17, Android SDK 36, Gradle 8.11.1 for CI build

## Build APK with GitHub Actions
1. Upload this project to a GitHub repository.
2. Push the files to the `main` branch.
3. Open the repository's **Actions** tab.
4. Open the latest **Build Mplay APK** workflow run.
5. Download the `Mplay-debug-apk` artifact.

The workflow installs and invokes Gradle directly, so a local Gradle Wrapper JAR is not needed for the GitHub build.

## Permissions
Mplay requests audio access to read music on the device. Android may request notification permission for notification controls.

## Lyrics
Open the Lyrics tab and import an external `.lrc` or text file. Timestamped LRC lines can be tapped to seek playback. Plain text is displayed as static lyrics.

## Current scope
This initial source package includes local library browsing, playback service, player controls, imported lyrics, synced/static lyric display, favorites, and basic settings. It does not yet include automatic embedded-lyrics extraction, full playlist editing, or album-art decoding. Build and test on a real Android device before wider distribution.
