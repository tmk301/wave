# Wave Privacy Policy

Last updated: December 10, 2026

Wave has no account system of its own and no advertising SDK. It talks directly to the music services you use. This page lists everything the app can send, and where.

## Usage analytics and crash reports (disabled in default source builds)

Firebase Analytics and Firebase Crashlytics are only compiled in if a build explicitly includes `app/google-services.json`. Default builds of Wave from this repository do not include Firebase configuration and send no analytics or crash reports.

When a build is compiled with Firebase:
- **Usage analytics** stays off unless you choose **Agree and continue** on first launch, and can be changed anytime in **Settings → Privacy**. No track titles, artists, track IDs, searches, playlists or account details are sent.
- **Crash reports** can be turned off anytime in **Settings → Privacy → Send crash reports**. Reports contain only the error stack trace and basic device/version metadata, never account details or listening history.

## Live listener count (off by default)

Wave defaults to an empty `meloStatsEndpoint` and sends no presence pings unless explicitly configured at build time (`-PmeloStatsEndpoint=https://<host>/api/presence`).

## What the app sends, and to whom

| Destination | What | When |
| --- | --- | --- |
| Spotify (`*.spotify.com`, `*.scdn.co`, Spotify CDNs) | The same requests as the official Android app: device description for the client token, sign-in, library, catalog, playlists, audio, Canvas videos | When you use your Spotify account |
| YouTube (`music.youtube.com`, `www.youtube.com`, `*.googlevideo.com`, `i.ytimg.com`) | Search text, playlist and video ids, an anonymous visitor identifier issued by YouTube; for a Spotify track, its title and artist to find the match that plays | YouTube Music search, playlists, podcasts and audio, without a Google account |
| YouTube Music with a Google account (`accounts.google.com`, `music.youtube.com`) | Google’s sign-in page, shown in the app. Then the account’s cookies with each library and playlist request | Only if you connect a Google account |
| Spotify embed page (`open.spotify.com`) | A playlist id | Importing a Spotify playlist without a Spotify account |
| GitHub (`raw.githubusercontent.com`) | A request for a public player configuration file, no personal data | Resolving YouTube streams |
| Lyrics services: [lrc.red](https://lrc.red), BetterLyrics (`lyrics-api.boidu.dev`), LyricsPlus (community mirrors), Unison (`unison.boidu.dev`), [LRCLIB](https://lrclib.net), KuGou (`lyrics.kugou.com`) | Title, artist, album and duration of the playing track | Synced lyrics. Each one can be turned off in Settings → Lyrics sources. |
| Google Translate (`translate.googleapis.com`, `inputtools.google.com`) | The lines of the lyrics shown | Only when you translate or transliterate lyrics |
| Canvas sources: Spotify, Apple Music (`music.apple.com`, `amp-api.music.apple.com`), Tidal (`api.tidal.com`, `resources.tidal.com`), a community Canvas index (`vivimusicanvas.mkmdevilmi.workers.dev`) | Title and artist, or the track id, of the playing track | Looping artwork videos on the player |
| Scrobbling: Last.fm, Libre.fm, ListenBrainz, sonosphere.fm | Your session or token for that service, and the title, artist, album and time of each track you play | Only for the services you connect in Settings |
| Discord (`discord.com` and its gateway) | Your Discord session, and the track, artist and artwork shown in your status | Only if you sign in to Discord in Settings |
| JioSaavn (`www.jiosaavn.com`) | Search text, title and artist | Only if JioSaavn search is turned on |
| LibriVox / Internet Archive (`archive.org`) | Search text and audiobook ids | Browsing and playing audiobooks |
| Add-on servers you install | Search text, the title, artist, album and duration of a track, and any token in the add-on’s own address | Only for add-ons you add yourself. Each add-on’s own privacy policy applies. |
| GitHub (`api.github.com`, `github.com`) | A request for the list of releases in `tmk301/wave` | Checking for updates and downloading them |
| GitHub (`github.com` release downloads) | A request for AutoMix’s two analysis models, no personal data | Once, when you turn AutoMix on or choose Download in its settings |

Spotify receives a description of the device when the app registers (screen size, Android version, model, brand, manufacturer, volume steps, installer package), as it does from the official app. See [`protocol/02-client-token.md`](protocol/02-client-token.md). Your Spotify credentials are only sent to Spotify’s login service. Audio CDNs never receive them.

Each service’s own privacy policy applies to what it receives.

## What stays on the device

- The session credential, encrypted with an Android Keystore key.
- The Google account’s cookies, if one is connected, encrypted with another Android Keystore key, with its name and picture.
- Scrobbling and Discord sessions, if connected.
- The library, pages, artwork, Canvas and lyrics cache, and AutoMix track analysis.
- Downloaded and cached audio as delivered: encrypted for Spotify, plain for other sources.
- Settings, pins, playlists, listening history, audiobook progress, installed add-ons, YouTube Music matches of Spotify tracks and search history.

Sign out (Settings → Accounts) erases the Spotify credential and stops playback. Disconnecting the Google account erases its cookies, the app’s web cookies and the playlist pages read with it; the playlists stay on YouTube Music. A backup you export contains your settings and playlists, never the analytics or crash-report choice or account credentials. Clearing the app’s data erases everything.

## Permissions

| Permission | Use |
| --- | --- |
| Internet, network and Wi-Fi state | Talk to music services, follow connectivity |
| Foreground service, notifications | Background playback and download progress |
| Wake lock | Keep playing with the screen off |
| Vibrate | Haptic feedback |
| Modify audio settings | Equalizer, bit-perfect USB output and audio routing |
| Bluetooth, nearby Wi-Fi devices, Wi-Fi multicast, location (Android 12 and older only) | Find Cast devices and audio outputs. Location is never read; older Android versions require it for device scans. |
| Read audio / storage | Play local files |
| Install packages | Install a Wave update you chose to download |

Questions or corrections? [Open an issue in the Wave repository](https://github.com/tmk301/wave/issues).
