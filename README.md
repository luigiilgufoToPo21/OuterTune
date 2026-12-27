# OuterTune

<img src="./assets/outertune.webp" height="88" alt="OuterTune app icon">

**OuterTune is alive again.** This is the reborn version: a complete music player for Android with real-time YouTube Music and your local music.

[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](https://www.gnu.org/licenses/gpl-3.0)

## What is inside

OuterTune is a full Android music player:

- **YouTube Music in real time**
  - Login with your Google account
  - Home, search, playlists, albums, artists and radio
  - Streaming playback with background play and no ads
  - Song downloads for offline playback
- **Local music**
  - MP3, OGG, FLAC and other local audio files
  - Play local and YouTube Music songs in the same queue
  - Custom tag extractor for clean metadata
- **Player features**
  - Material 3 design
  - Multiple queues
  - Synchronized lyrics, including word-by-word karaoke lyrics (LRC, TTML)
  - Audio normalization, tempo and pitch control, audio effects
  - Android Auto support

## What changed in this revival

This version starts from the last full release base, **0.10.2-b1** (`12f61da0`), with YouTube Music complete. On top of it, 12 bugs are fixed:

- **#1171** — The like button in the song menu updates immediately.
- **#962** — Songs in a local album are sorted by track number.
- **#980** — Grid menu icons stay readable when labels wrap.
- **#1127** — No crash when saving an empty queue (for example after toggling Bluetooth radio).
- **#1168 / #1044** — The bottom navigation switches tabs from sub-pages.
- **#1172** — Remove multiple selected songs from a playlist.
- **#661** — Duplicate artist and genre links are skipped, so scans no longer crash.
- **#484** — Playlist names sort correctly with accented letters.
- **#554** — Song artists keep the order from the tags.
- **#839** — Bottom sheet menus no longer add extra window insets.
- **#984** — Dialog padding is balanced.

All reproducible bugs found in this pass are fixed: **0 remain open**. The **52 issues marked "to clarify"** and the feature requests are still open.

## Install

Download the APK directly: [OuterTune-0.10.2-b1-core-universal-debug-71.apk](https://github.com/luigiilgufoToPo21/OuterTune/raw/assets/v0.10.2-b1-rinascita/OuterTune-0.10.2-b1-core-universal-debug-71.apk). See also the [release page](https://github.com/luigiilgufoToPo21/OuterTune/releases/tag/v0.10.2-b1-rinascita).

> [!WARNING]
> This is a **debug APK**, signed with a debug key. It is for testing, not a store release. The package is `com.dd3boh.outertune.debug` and the version is `0.10.2-b1` (versionCode 71).

1. Download `OuterTune-0.10.2-b1-core-universal-debug-71.apk` on your phone from the direct link above.
2. If the previous **lite debug** app is installed (`com.dd3boh.outertune.debug`), uninstall it first. It has a higher versionCode and a different database version, so it cannot be upgraded in place.
3. Enable **Install unknown apps** for your browser or file manager.
4. Install the APK and open **OuterTune Debug**.
5. Open **Settings → Account → Login**. Complete the Google login and 2FA inside the WebView, then return to the app.

The APK needs Android 7.0 (Nougat) or higher.

## What is still to do

- Translations into all languages: this is the next phase.
- The 52 issues marked "to clarify" and the feature requests still need triage and work.
- YouTube Music playback depends on YouTube's private clients. It can break if YouTube changes them. Login, 2FA, PoToken and playback must be tested on a real phone.
- This debug APK is the `core` flavor. It was compiled and checked, but not tested on a physical device in the build environment.

## Building

See the [building and contribution notes](./CONTRIBUTING.md) for build instructions.

## Credits and license

OuterTune is a fork of [InnerTune](https://github.com/z-huang/InnerTune) and continues the work of [OuterTune](https://github.com/OuterTune/OuterTune). Thanks to all contributors.

The license is unchanged: **GNU General Public License v3.0 (GPL-3.0)**. See the [license](https://www.gnu.org/licenses/gpl-3.0).

This project is not affiliated with, funded by, authorized by or associated with YouTube, Google LLC or their affiliates. All trademarks belong to their owners.
