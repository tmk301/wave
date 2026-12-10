# Working in this repository

- Work on the current branch. Do not create branches or worktrees unless asked.
- Melo carries no Spotify native runtime and runs on every Android ABI. Spotify is the metadata source (catalogue, library, playlists); every Spotify track plays through its YouTube Music match. Do not reintroduce the Orbit engine, the Spotify HLS path or Widevine.
- The client uses the native Android protocols. Do not substitute Spotify for Developers OAuth, the Web API, App Remote, a playback WebView or a dependency on the installed Spotify app.
- The Android client constants in network messages are those of the analysed package. They are not a developer app registration.
- A moving position, the PLAYING state or a full buffer does not prove there is sound. New tests must check the decoded signal after seeks and across track transitions.
- Keep three things apart: contracts checked statically, tests with doubles, and successes against the real services. Playlist writes use Playlist4 over HTTP (`playlist/v2/.../changes`); call them working only after a run against a real account (`SpotifyPlaylistWriteTest`).
- Shuffle reorders the queue inside `SpotifyPlayer`. Media3's own shuffle mode stays off.
- YouTube Music tracks use `ytm://track/` addresses and Spotify tracks use `ytm://match/` addresses (resolved by `TrackMatcher`), both read by `YouTubeDataSource` (progressive, byte ranges). `MeloMediaSourceFactory` knows only this path, local files and, as the one addition, add-on streams (`addon://` rows, and YouTube-queued tracks when Direct Source Stream is on; plain files, DASH or HLS, read through `AddonMediaSource`). Add-on streams never get a DRM session: encrypted answers are refused, and a failing add-on stream falls back to the YouTube path at the same position.
- Everything in the repository is written in English. The app ships English (default), French, German, Spanish, Italian and Brazilian Portuguese strings; a new string goes in all six (`TranslationsTest` checks it).

## Wave project context

- This repository is **Wave** (`tmk301/wave`, `applicationId = com.tmk301.wave` / `com.tmk301.wave.tv`, internal Kotlin package/namespace `in.melo`), built on upstream Melo under GPL-3.0.
- Read [docs/WAVE_DESIGN.md](docs/WAVE_DESIGN.md) for the Wave brand identity (concentric-ripples logo geometry, color palette `#0B3C5D`/`#1565C0`/`#14B8A6`/`#CDEFEA`/`#F6FAFB`/`#0E1416`, bundled Be Vietnam Pro typography), UX principles, and planned 3-in-1 roadmap extracted from the Canva deck.
- If a gitignored `LOCAL_DEV.md` exists in the repo root, read it before running ADB/device or release commands on this machine (it records local toolchain paths, emulator ADB serials, and non-Android USB devices to avoid).
