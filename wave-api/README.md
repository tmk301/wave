# Wave API Proxy (Cloudflare Workers)

Lightweight HTTPS proxy for the Wave 3-in-1 Android app. Keeps all third-party API keys (`GEMINI_API_KEY`, `TMDB_API_KEY`, `TMDB_READ_ACCESS_API_KEY`) strictly on the server so zero secrets are ever shipped in the APK.

## Endpoints

- `GET /healthz` — Service status.
- `GET /api/movies?lang=vi` — Curated open-license movie catalog (Blender Open Movies CC BY + Internet Archive public domain), optionally enriched with TMDB metadata and attribution (cached 24h).
- `GET /api/news?topic=all&source=all` — Official Vietnamese RSS feeds (VnExpress, Tuoi Tre, Thanh Nien, Dan Tri) normalized to JSON (cached 10m).
- `POST /api/ai/summarize` — Summarizes an RSS article intro into 2–3 concise bullet points using Gemini (edge-cached 24h per `articleId`, IP rate-limited).

## Local Development

Create a gitignored `.dev.vars` file in `wave-api/` (or copy from `../.local/.env`):

```
GEMINI_API_KEY=...
TMDB_API_KEY=...
TMDB_READ_ACCESS_API_KEY=...
```

Then run:

```bash
npm install
npm run typecheck
npm test
npm run dev
```

## Deploy to Cloudflare Workers (Free Tier)

```bash
npx wrangler login
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put TMDB_API_KEY
npx wrangler secret put TMDB_READ_ACCESS_API_KEY
npm run deploy
```

Set the resulting `https://<worker>.workers.dev` URL in the root `local.properties` as `WAVE_API_BASE_URL=https://...` before building the Android APK.
