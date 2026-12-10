<div align="center">

<img src="design/wave-mark.svg" alt="Wave" width="112" />

# Wave

### Your music, in one space.

A native YouTube Music client for Android, with Spotify for your library, playlists and recommendations.

[![Latest release](https://img.shields.io/github/v/release/tmk301/wave?style=for-the-badge&label=release&color=14B8A6&labelColor=0B3C5D)](https://github.com/tmk301/wave/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/tmk301/wave/total?style=for-the-badge&label=downloads&color=14B8A6&labelColor=0B3C5D)](https://github.com/tmk301/wave/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-14B8A6?style=for-the-badge&labelColor=0B3C5D)](LICENSE)

[**How it works**](#how-it-works) · [**Download**](#download) · [**Features**](#features) · [**Build from source**](#build-from-source) · [**Credits**](#credits) · [**Legal**](#disclaimer-and-legal)

</div>

> [!IMPORTANT]
> Wave is an independent open-source project built on [Melo](https://github.com/aarush-io/melo) under GPL-3.0. It is not affiliated with, endorsed by or connected to Spotify, YouTube or Google.

---

## How it works

Wave is a YouTube Music client first. Every song plays from YouTube Music, signed in or not. Connect Spotify and Wave brings your Spotify world with it: your saved songs, albums, artists and playlists, and Spotify’s recommendations and mixes. When you play a Spotify track, Wave finds the same song on YouTube Music and plays that.

| | YouTube Music | Spotify |
| --- | --- | --- |
| Playback and streams | ✅ Every song | — Matched to YouTube Music |
| Search | ✅ | ✅ |
| Library and playlists | ✅ | ✅ |
| Recommendations and mixes | ✅ | ✅ |
| Account needed | Optional | Optional, for your library |

Local music on your phone plays too, and add-ons can bring lossless catalogues for search, playback and downloads.

---

## Download

Wave runs on Android 8.0 (API 26) and later, under package ID `com.tmk301.wave` (`com.tmk301.wave.tv` for Android TV), so it installs independently alongside other music players.

Each [release](https://github.com/tmk301/wave/releases/latest) provides:

| File | For |
| --- | --- |
| `Wave-vX.Y.Z-arm64-v8a.apk` | Most modern 64-bit Android phones. |
| `Wave-vX.Y.Z-armeabi-v7a.apk` | 32-bit Android devices. |
| `Wave-vX.Y.Z.apk` | Universal APK for every device; used by the in-app updater. |
| `Wave-TV-vX.Y.Z.apk` | Android TV build (`com.tmk301.wave.tv`). |

Wave keeps its own sign-in, settings and downloads, and checks `tmk301/wave` releases for updates.

---

## Features

### Home
- **Speed Dial.** Your pinned songs, albums, playlists and artists in a grid.
- **Artist dial and Mixes.** The artists you play most, and your YouTube Music and Spotify mixes.
- **I’m feeling lucky.** Start something tailored to your listening in one tap.
- **Explore and Podcasts.** Moods, genres and shows, with listening history close by.
- **Audiobooks.** Free public-domain books read by LibriVox volunteers.

### Library and search
- **One library.** Your YouTube Music library, Spotify playlists and saved music, downloads and local device files together.
- **Spotify playlists.** Open any Spotify playlist and play it matched song by song to YouTube Music.
- **Unified search.** Search YouTube Music and Spotify together or filter to a single source.
- **JioSaavn & Add-ons.** Optional search and lossless catalogue add-ons (see the [add-on developer guide](docs/ADDONS.md)).

### Player & Sound
- **Synced lyrics.** Word-by-word lyrics, translation, and shareable lyric cards and videos.
- **Canvas & Queue.** Looping artwork Canvas, reorderable queue, history, sleep timer and persistent shuffle.
- **Wave Together.** Listen in sync with friends via a room link or NFC tap.
- **AutoMix & Bit-perfect USB output.** Beat/vocal-aware transitions, crossfade, equalizer, loudness normalization and direct USB DAC output.

### Appearance & Integrations
- **Wave visual identity.** Concentric-ripples emblem, Wave color system (Navy `#0B3C5D`, Ocean `#1565C0`, Teal `#14B8A6`, Mint indicator `#CDEFEA`, Light `#F6FAFB`, Dark `#0E1416`), bundled **Be Vietnam Pro** typography, five launcher icon variants and Liquid Glass / Solid surfaces.
- **Discord Rich Presence & Scrobbling.** Last.fm, Libre.fm, ListenBrainz and sonosphere.fm.
- **Six languages.** English, French, German, Spanish, Italian and Brazilian Portuguese.
- **More:** Downloads, offline mode, Google account switching, Cast, Android Auto, home-screen widgets and local backups.

---

## Build from source

Requires JDK 21, Android SDK Platform 37, Build Tools 36.0.0+, NDK `27.0.12077973` and CMake `3.22.1`. See [docs/BUILDING.md](docs/BUILDING.md) for full instructions.

```powershell
# Development build, unit tests and lint
.\gradlew.bat :app:assemblePhoneDebug :app:testPhoneDebugUnitTest :sharedUi:testDebugUnitTest :app:lintPhoneDebug
```

---

## Credits

- **[Melo](https://github.com/aarush-io/melo)** — upstream open-source codebase and playback architecture (GPL v3).
- [BitChord](https://github.com/kushagrasinghx/BitChord) — inspiration and adapted features, including the Listen Together server (GPL v3).
- Mornye — bit-perfect USB and AAudio exclusive output (LGPL v3), built on [libusb](https://libusb.info) (LGPL v2.1) and [Oboe](https://github.com/google/oboe) (Apache 2.0).
- Orchard by SFG545 and AutoMix by David Finnegan — AutoMix's audio engine (AGPL v3), with [Beat This!](https://github.com/CPJKU/beat_this), [open-unmix](https://github.com/sigsep/open-unmix-pytorch), [Signalsmith Stretch](https://github.com/Signalsmith-Audio/signalsmith-stretch) and [ONNX Runtime](https://onnxruntime.ai).
- [Resona](https://github.com/code-saksham-hash/Resona) — YouTube Music integration.
- [Kizzy](https://github.com/dead8309/Kizzy) — Discord Rich Presence.
- [Be Vietnam Pro](https://github.com/google/fonts/tree/main/ofl/bevietnampro) — bundled UI typeface (SIL Open Font License, see [design/BeVietnamPro-OFL.txt](design/BeVietnamPro-OFL.txt)).

---

## Disclaimer and legal

Wave is an independent open-source player. It is not affiliated with, endorsed by or connected to Spotify, Google, YouTube, JioSaavn, Discord, Last.fm or any of their parent companies.

- **No music is hosted.** Wave has no servers holding music. It plays local files and streams directly from YouTube Music.
- **Spotify is metadata only.** Wave reads your Spotify library, playlists and recommendations; every Spotify track plays from its YouTube Music match.
- **Copyleft.** Wave is free software under the [GNU General Public License v3](LICENSE). Anyone may share or modify it under the same license.

For data handling details, see [PRIVACY.md](PRIVACY.md).
