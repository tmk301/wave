# Wave Design System, Brand Spec & Product Direction

Reference specification extracted from the 22-slide Wave design deck so every development session shares the exact visual system, UX principles, architecture direction and current implementation status without needing to re-open the presentation.

## 1. Current Shipped Baseline (`v1.0.0`)

- **Repository:** `tmk301/wave` (standalone public repository built on upstream `aarush-io/melo` 1.4.1 under GPL-3.0; `upstream` remote kept fetch-only).
- **Application IDs:** `com.tmk301.wave` (Phone / Tablet / Car) and `com.tmk301.wave.tv` (Android TV). Internal Kotlin package and Gradle `namespace` remain `in.melo` for clean upstream diffs.
- **Scope completed in `v1.0.0`:** Pure rebrand to Wave (no new product features added yet) + CI fixes (UI tokens and Android Lint passing with 0 errors).
  - Wave concentric-ripples emblem across 5 launcher icon variants + monochrome, animated splash screens, status bar (`ic_stat_melo.xml`), vector mark (`ic_melo_mark.xml`), top-bar animated Canvas mark (`MeloMark.kt`), and lyrics share cards.
  - Wave Material 3 palette applied in `sharedUi/.../theme/Palette.kt` and `app/.../ui/theme/Theme.kt`.
  - Bundled offline **Be Vietnam Pro** fonts (`app/src/main/res/font/be_vietnam_pro_*.ttf`, SIL OFL in `design/BeVietnamPro-OFL.txt`).
  - All 6 shipped languages updated to Wave (`TranslationsTest` passing).
  - Upstream `app/google-services.json`, default `meloStatsEndpoint`, and Melo Discord prompts removed.
  - Release packaging and in-app updater configured for `tmk301/wave` (`Wave-vX.Y.Z.apk` / `Wave-TV-vX.Y.Z.apk`).

---

## 2. Brand Identity (Canva Slide 1 & Slide 9)

- **Name:** Wave
- **Positioning / Tagline (planned 3-in-1 vision):** "Ứng dụng giải trí 3 trong 1" — Music · Movies · News (+ AI), Offline-first.
- **Voice & Tone:** Concise, friendly; in Vietnamese UI copy, address the user as "bạn".

### Logo & Concentric Ripples Geometry

Meaning: *"Concentric ripples: sound and content radiating out to users."*

- **Structure:** 1 solid center dot + 3 uniform concentric rings (source SVG: [`design/wave-mark.svg`](../design/wave-mark.svg)).
- **Normalized radii** (relative to outer radius `R = 1.0`):
  - Center dot: `r = 0.165`
  - Ring 1 (inner): `0.335` to `0.460` (stroke `0.125`)
  - Ring 2 (middle): `0.605` to `0.730` (stroke `0.125`)
  - Ring 3 (outer): `0.875` to `1.000` (stroke `0.125`)
- **Primary lockups:**
  - Light card / Slide 9: Teal `#14B8A6` concentric ripples with bold Navy `#0B3C5D` **Wave** wordmark.
  - Hero / Cover / Slide 1: White concentric ripples over diagonal Ocean Blue `#1565C0` → Teal `#14B8A6` (anchored by `#0B3C5D`).
  - Top app bar / Slide 12: Compact circular concentric-ripples mark horizontally paired with bold **Wave** wordmark.
- **5 Shipped App Icon Variants (`AppIcon.kt` & `launcher_colors.xml`):**
  - Default (`MINT`): Navy `#0B3C5D` background, `#CDEFEA` → `#14B8A6` ripples.
  - Ocean (`ICE`): Deep ocean `#061B33` background, `#93C5FD` → `#1565C0` ripples.
  - Twilight (`AMETHYST`): Deep midnight `#0D1021` background, `#D6CBE8` → `#8B5CF0` ripples.
  - Light (`EMERALD` — Slide 9 card): Wave Light `#F6FAFB` background, `#14B8A6` → `#0F766E` ripples.
  - Monochrome (`MONO`): Wave Dark `#0E1416` background, `#FFFFFF` → `#CDEFEA` ripples.

### Color Palette (Canva Slide 9)

| Token | Hex | Role |
| --- | --- | --- |
| Navy | `#0B3C5D` | Primary light-mode ink, mini player, dark buttons/active chips, dark containers |
| Ocean Blue | `#1565C0` | Links, secondary accents, action badges |
| Teal | `#14B8A6` | Brand mark, default accent, progress bars, AI-assisted content highlights |
| Mint Indicator | `#CDEFEA` | Active bottom-navigation tab pill, soft highlight containers |
| Light Background | `#F6FAFB` | App light canvas (white `#FFFFFF` cards float over it) |
| Dark Background | `#0E1416` | App dark canvas & splash screen background (note: slide prints `#OE1416`, intended `#0E1416`) |
| Deck Canvas Tint | `#F0FBFA` | Soft turquoise presentation surface tint |

### Typography & Icons (Canva Slide 8 & Slide 9)

- **Typeface:** **Be Vietnam Pro** (clear Vietnamese diacritics; Bold for headings, Regular/Medium/SemiBold for body; bundled offline in `app/src/main/res/font/`).
- **Icons:** Material Symbols Rounded.
- **Accessibility floor:** Body/UI text `>= 14sp`, touch targets `>= 48dp`, Light and Dark themes supported.

---

## 3. UI/UX Design Principles & Target Screens (Canva Slides 10–12)

### Six UI/UX Principles (Slide 10)
1. **Cross-module consistency:** Music, Movies and News share card styles, color tokens and control placement.
2. **One-handed ergonomics:** Primary controls in the lower half, bottom navigation bar, touch targets `>= 48dp`.
3. **Uninterrupted media:** Persistent **Mini Player** docked above the bottom bar across all tabs.
4. **Max 3 taps:** Reach target content from Home in `<= 3` taps.
5. **Always communicate state:** Explicit Loading indicators, Offline banner (*"Đang offline"*), and AI labels (*"Tạo bởi AI"*).
6. **Respect the user:** Dark mode, readable `>= 14sp` type, user toggles for every AI feature, and one-tap history clearing.

### Target Navigation & Screen Blueprint (Slide 12 — Future Direction)
- **5-Tab Bottom Navigation:** `Trang chủ` (Home) · `Nhạc` (Music) · `Phim` (Movies) · `Tin tức` (News) · `Cá nhân` (Profile), active tab highlighted with `#CDEFEA` pill.
- **Trang chủ (Home):** Wave mark + wordmark top-left, search/notifications/avatar top-right, greeting, category chips (`Tất cả`, `Nhạc`, `Phim`, `Tin tức`), *"Tiếp tục xem"* resume carousel, post-MVP *"Dành cho bạn"* (`AI gợi ý`) section, persistent `#0B3C5D` Mini Player.
- **Tìm kiếm thông minh (Post-MVP):** Unified semantic search across Movies, Music and News with filter chips and *"Khớp: ..."* match badges.
- **Cá nhân · AI & riêng tư:** Wave account card (post-MVP), **AI & Privacy** toggle group (personalized recommendations, on-device AI lyrics, auto subtitles, AI news 3-bullet summary), downloaded storage link, and destructive clear-history action.

---

## 4. Planned 3-in-1 Product Requirements & Architecture (Canva Slides 3–21)

> [!NOTE]
> The items below capture the planned roadmap from the Canva deck. Do not implement them unless explicitly requested.

### MVP vs. Post-MVP Scope (Slides 5, 7, 19)
- **MVP scope:**
  - Common (`FR-01`–`FR-04`): No login required, 5-tab navigation, persistent mini player, settings (dark mode, AI toggles).
  - Music (`FR-05`–`FR-07`): Offline/local music playback, playlists/queue/shuffle, background playback with notification & headset controls (Wave already builds on Melo's full audio stack).
  - Movies (`FR-09`–`FR-12`): Browse open/public-domain films (Blender CC BY, Internet Archive + TMDB metadata with attribution), detail page, adaptive streaming, offline download & resume position.
  - News (`FR-13`–`FR-15`): Official RSS topic feed with pull-to-refresh, read & open original article, save for offline reading.
  - AI (`FR-16`, `FR-19`): Summarize RSS article intros into 2–3 bullets on a small proxy server, labeled *"Tạo bởi AI"*.
- **Post-MVP scope:** Cloud account & sync, *"Dành cho bạn"* personalized recommendations (`FR-18`), unified smart search (`FR-17`), on-device Whisper AI lyrics (`FR-08`) and server-generated movie subtitles, microservices scale-up (Slide 15).

### Non-Functional Targets (Slide 8)
- Cold start `< 2s`, tab switch `< 0.3s`, music playback start `< 1s`.
- Offline-first rule (*"Lưu trước – hiện ngay – cập nhật sau"*): read local cache immediately, sync in background, degrade gracefully with *"Đang offline"* banner and `WorkManager` retry (Slides 16–17).
- Security & resilience (Slides 8, 13, 18): HTTPS only, zero AI/external API keys shipped in APK, no scraping, small server proxy caches RSS/Gemini summaries and open movie lists, fallback to cached data with *"cập nhật lúc…"* timestamp, rate-limiting and exponential backoff.

### Testing Focus (Slide 20)
- Unit tests (`JUnit`), UI tests (`Espresso`), real-device matrix across screen sizes, orientation & dark mode, plus edge cases: mid-stream network loss, slow/blocked API, incoming call, headphone unplug pause, screen-off playback, low RAM/battery.
