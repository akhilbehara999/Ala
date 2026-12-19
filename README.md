<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="112" alt="Ala app icon">
</p>

<h1 align="center">Ala</h1>
<p align="center">Discover Indian music in your language · Android 7.0+ · GPL-3.0</p>

Ala is an independent music app by [Ak](https://github.com/akhilbehara999), built on [Meld](https://github.com/FrancescoGrazioso/Meld). Browse music in 27 Indian languages, explore new albums, and play tracks from YouTube Music.

<p align="center">
  <a href="https://github.com/akhilbehara999/Ala/raw/refs/heads/main/assets/Ala-Telugu.mp4">
    <img src="assets/ala-tour.gif" width="768" alt="Ala in Telugu — watch the 56-second Android tour">
  </a>
</p>

**[తెలుగులో చూడండి · Watch the Telugu reel](https://github.com/akhilbehara999/Ala/raw/refs/heads/main/assets/Ala-Telugu.mp4)** · 56 seconds · MP4

See how to find Telugu releases, play the Top 100, and install Ala from GitHub.

## Discover music

- **Home** opens with Indian charts when available and a regional mix otherwise. Recent listening helps select a language for recommendations.
- **Languages** lets you search in English or a native script. The five languages you opened most recently appear first.
- **Inside a language**, swipe through trending tracks, new releases, and albums. Scroll below the albums to play a ranked queue of up to 100 tracks. Rankings follow music search results and vary with catalog availability.
- **Playback** includes background listening, synced lyrics, offline downloads, and a sleep timer inherited from the upstream projects.

## Download for Android

[**Ala 1.0.0 · Preview 1**](https://github.com/akhilbehara999/Ala/releases/tag/ala-1.0.0-preview.1) · Android 7.0 or later

Choose the APK that matches your device. Open the downloaded file and follow Android’s installation prompts.

| APK | Device |
| --- | --- |
| [Ala-arm64-v8a.apk](https://github.com/akhilbehara999/Ala/releases/download/ala-1.0.0-preview.1/Ala-arm64-v8a.apk) | Most modern Android phones and tablets |
| [Ala-armeabi-v7a.apk](https://github.com/akhilbehara999/Ala/releases/download/ala-1.0.0-preview.1/Ala-armeabi-v7a.apk) | Older 32-bit ARM devices |
| [Ala-x86_64.apk](https://github.com/akhilbehara999/Ala/releases/download/ala-1.0.0-preview.1/Ala-x86_64.apk) | 64-bit Intel or AMD Android emulators and compatible devices |

These preview builds use the package ID `com.ala.app.debug`. Android requires a matching signing certificate for in-place updates. The native Opus extension is bundled on ARM devices only.

## Build from source

Install JDK 25, Android SDK Platform 37.2, and NDK 30.0.16248370. Configure your SDK path in Android Studio or set `ANDROID_HOME`.

```sh
git clone --recurse-submodules https://github.com/akhilbehara999/Ala.git
cd Ala
./gradlew :androidApp:assembleDebug -PalaOptimized=true -PalaAbi=arm64-v8a
```

Use an ABI from the table in place of `arm64-v8a`. Gradle writes the APK to `androidApp/build/outputs/apk/debug/`. Copy it before building the next variant. Omit `-PalaOptimized=true` for a debuggable development build.

## License and changes

Ala is distributed under the [GNU General Public License v3.0](LICENSE). Copyright and attribution notices for the upstream authors and third-party components are preserved. When redistributing modified builds, retain the applicable notices and license, identify your changes and their dates, and provide corresponding source under the GPL.

On 19 December 2026, Ak adapted [Meld at f1ed58b](https://github.com/FrancescoGrazioso/Meld/commit/f1ed58b1e0b4795d271f5fa9406661735b308a99) with Ala branding, separate application identifiers, Indian music discovery, language browsing, and optimized Android builds. The discovery features described here target Android.

## Credits

Ala is based on [Meld](https://github.com/FrancescoGrazioso/Meld) by Francesco Grazioso, a fork of [Metrolist](https://github.com/MetrolistGroup/Metrolist), originally created by [Mo Agamy](https://github.com/mostafaalagamy).

### Upstream Projects

- **InnerTune** — [Zion Huang](https://github.com/z-huang) · [Malopieds](https://github.com/Malopieds)
- **OuterTune** — [Davide Garberi](https://github.com/DD3Boh) · [Michael Zh](https://github.com/mikooomich)

### Libraries and Integrations

- [**Kizzy**](https://github.com/dead8309/Kizzy) — Discord Rich Presence implementation
- [**Better Lyrics**](https://better-lyrics.boidu.dev) — Time-synced lyrics with word-by-word highlighting
- [**SimpMusic Lyrics**](https://github.com/maxrave-dev/SimpMusic) — Lyrics data through the SimpMusic Lyrics API
- [**metroserver**](https://github.com/MetrolistGroup/metroserver) — Listen Together implementation
- [**MusicRecognizer**](https://github.com/aleksey-saenko/MusicRecognizer) — Music recognition and Shazam API integration

## Disclaimer

This project and its contents are not affiliated with, funded, authorized, endorsed by, or in any way associated with YouTube, Google LLC, Spotify AB, Qobuz, or any of their affiliates and subsidiaries.

Any trademark, service mark, trade name, or other intellectual property rights used in this project are owned by the respective owners.
