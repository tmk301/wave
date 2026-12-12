import { discoverFeed, FeedDiscoveryError } from "./feedDiscovery.ts";
import {
  getStoredLyrics,
  MAX_SHARED_LRC_BYTES,
  saveStoredLyrics,
  validateSharedLrcPayload,
  validateSharedTrackId,
  type LyricsSqlStorage,
  type SharedLyricsEntry,
} from "./lyricsStore.ts";
import { fetchEnrichedMovies } from "./movies.ts";
import { fetchCustomFeed, fetchNewsFeed } from "./news.ts";
import { IpRateLimiter } from "./rateLimit.ts";
import { SsrfGuardError } from "./ssrf.ts";
import { GeminiProxyError, parseSummarizeBody, summarizeWithGemini, type SummarizeResponse } from "./summarize.ts";
import {
  parseTranslateSegmentsBody,
  parseWhisperRequest,
  runWhisperTranscription,
  translateSegmentsWithGemini,
  WHISPER_MODEL,
  WhisperProxyError,
  type WhisperAiRunner,
  type WhisperResponse,
} from "./whisper.ts";

export interface Env {
  AI?: WhisperAiRunner;
  GEMINI_API_KEY?: string;
  TMDB_API_KEY?: string;
  TMDB_READ_ACCESS_API_KEY?: string;
  GEMINI_MODEL?: string;
  AI_RATE_LIMIT_PER_MINUTE?: string;
  WHISPER_RATE_LIMIT_PER_MINUTE?: string;
  NEWS_CACHE_TTL_SEC?: string;
  MOVIES_CACHE_TTL_SEC?: string;
  AI_CACHE_TTL_SEC?: string;
  WHISPER_CACHE_TTL_SEC?: string;
  GEMINI_RELAY?: DurableObjectNamespace;
}

const MAX_POST_BYTES = 8192;
const DEFAULT_MOVIES_TTL = 86_400;
const DEFAULT_NEWS_TTL = 600;
const DEFAULT_DISCOVER_TTL = 1800;
const DEFAULT_AI_TTL = 86_400;
const DEFAULT_WHISPER_TTL = 86_400;
const SHARED_LYRICS_EDGE_TTL = 604_800;
const MAX_SHARED_LYRICS_POST_BYTES = MAX_SHARED_LRC_BYTES + 4096;

const aiLimiter = new IpRateLimiter(60_000, 20);
const whisperLimiter = new IpRateLimiter(60_000, 24);

function intEnv(raw: string | undefined, fallback: number): number {
  const parsed = Number.parseInt(raw ?? "", 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function jsonResponse(data: unknown, status = 200, cacheControl = "no-store", extraHeaders: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": cacheControl,
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
      "X-Content-Type-Options": "nosniff",
      ...extraHeaders,
    },
  });
}

function getEdgeCache(): Cache | null {
  return typeof caches !== "undefined" && "default" in caches ? (caches as unknown as { default: Cache }).default : null;
}

function clientIpOf(request: Request): string {
  return request.headers.get("CF-Connecting-IP") ?? request.headers.get("X-Forwarded-For")?.split(",")[0] ?? "local";
}

export async function handleRequest(
  request: Request,
  env: Env,
  ctx?: ExecutionContext,
  fetcher: typeof fetch = fetch,
  limiter: IpRateLimiter = aiLimiter,
  whisperRateLimiter: IpRateLimiter = whisperLimiter,
  lyricsSql?: LyricsSqlStorage,
): Promise<Response> {
  if (request.method === "OPTIONS") {
    return new Response(null, {
      status: 204,
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type",
        "Access-Control-Max-Age": "86400",
      },
    });
  }

  const url = new URL(request.url);

  if (url.pathname === "/healthz" && request.method === "GET") {
    return jsonResponse({
      ok: true,
      service: "wave-api",
      geminiConfigured: Boolean(env.GEMINI_API_KEY?.trim()),
      tmdbConfigured: Boolean(env.TMDB_READ_ACCESS_API_KEY?.trim() || env.TMDB_API_KEY?.trim()),
      whisperConfigured: Boolean(env.AI),
      timestamp: new Date().toISOString(),
    });
  }

  if (url.pathname === "/api/movies" && request.method === "GET") {
    const lang = (url.searchParams.get("lang") ?? "vi").slice(0, 10);
    const ttl = intEnv(env.MOVIES_CACHE_TTL_SEC, DEFAULT_MOVIES_TTL);
    const cache = getEdgeCache();
    const cacheKey = new Request(`https://wave-api.internal/movies-v4?lang=${encodeURIComponent(lang)}`);

    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) return hit;
    }

    const payload = await fetchEnrichedMovies({
      lang,
      tmdbApiKey: env.TMDB_API_KEY,
      tmdbReadToken: env.TMDB_READ_ACCESS_API_KEY,
      fetcher,
    });
    const response = jsonResponse(payload, 200, `public, max-age=${ttl}`);
    if (cache) {
      const putPromise = cache.put(cacheKey, response.clone());
      if (ctx) ctx.waitUntil(putPromise);
      else await putPromise;
    }
    return response;
  }

  if (url.pathname === "/api/news" && request.method === "GET") {
    const topic = (url.searchParams.get("topic") ?? "all").toLowerCase();
    const source = (url.searchParams.get("source") ?? "all").toLowerCase();
    const limit = Number.parseInt(url.searchParams.get("limit") ?? "60", 10);
    const ttl = intEnv(env.NEWS_CACHE_TTL_SEC, DEFAULT_NEWS_TTL);
    const cache = getEdgeCache();
    const cacheKey = new Request(
      `https://wave-api.internal/news-v2?topic=${encodeURIComponent(topic)}&source=${encodeURIComponent(source)}&limit=${Number.isFinite(limit) ? limit : 60}`,
    );

    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) return hit;
    }

    const payload = await fetchNewsFeed({
      topic,
      source,
      limit: Number.isFinite(limit) ? limit : 60,
      fetcher,
    });
    const response = jsonResponse(payload, 200, `public, max-age=${ttl}`);
    if (cache && payload.articles.length > 0) {
      const putPromise = cache.put(cacheKey, response.clone());
      if (ctx) ctx.waitUntil(putPromise);
      else await putPromise;
    }
    return response;
  }

  if (url.pathname === "/api/news/discover" && request.method === "GET") {
    const rawUrl = (url.searchParams.get("url") ?? "").trim();
    if (!rawUrl) {
      return jsonResponse({ error: "Missing url query parameter" }, 400);
    }

    const cache = getEdgeCache();
    const cacheKey = new Request(`https://wave-api.internal/news-discover-v1?url=${encodeURIComponent(rawUrl.toLowerCase())}`);
    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) return hit;
    }

    try {
      const discovered = await discoverFeed(rawUrl, fetcher);
      const response = jsonResponse(discovered, 200, `public, max-age=${DEFAULT_DISCOVER_TTL}`);
      if (cache) {
        const putPromise = cache.put(cacheKey, response.clone());
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }
      return response;
    } catch (err) {
      if (err instanceof FeedDiscoveryError || err instanceof SsrfGuardError) {
        return jsonResponse({ error: err.message }, err.status);
      }
      return jsonResponse({ error: "Unable to discover RSS feed for this URL" }, 502);
    }
  }

  if (url.pathname === "/api/news/feed" && request.method === "GET") {
    const rawUrl = (url.searchParams.get("url") ?? "").trim();
    if (!rawUrl) {
      return jsonResponse({ error: "Missing url query parameter" }, 400);
    }
    const sourceId = (url.searchParams.get("sourceId") ?? "custom").slice(0, 64);
    const sourceName = (url.searchParams.get("name") ?? "Custom Feed").slice(0, 80);
    const topic = (url.searchParams.get("topic") ?? "thoi-su").toLowerCase().slice(0, 32);
    const limit = Number.parseInt(url.searchParams.get("limit") ?? "15", 10);
    const ttl = intEnv(env.NEWS_CACHE_TTL_SEC, DEFAULT_NEWS_TTL);

    const cache = getEdgeCache();
    const cacheKey = new Request(
      `https://wave-api.internal/news-custom-v2?url=${encodeURIComponent(rawUrl)}&sourceId=${encodeURIComponent(sourceId)}&name=${encodeURIComponent(sourceName)}&topic=${encodeURIComponent(topic)}&limit=${Number.isFinite(limit) ? limit : 15}`,
    );
    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) return hit;
    }

    try {
      const payload = await fetchCustomFeed({
        url: rawUrl,
        sourceId,
        sourceName,
        topic,
        limit: Number.isFinite(limit) ? limit : 15,
        fetcher,
      });
      const response = jsonResponse(payload, 200, `public, max-age=${ttl}`);
      if (cache && payload.articles.length > 0) {
        const putPromise = cache.put(cacheKey, response.clone());
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }
      return response;
    } catch (err) {
      if (err instanceof SsrfGuardError) {
        return jsonResponse({ error: err.message }, err.status);
      }
      return jsonResponse({ error: "Unable to fetch custom feed" }, 502);
    }
  }

  if (url.pathname === "/api/ai/summarize" && request.method === "POST") {
    const contentLength = Number.parseInt(request.headers.get("Content-Length") ?? "0", 10);
    if (contentLength > MAX_POST_BYTES) {
      return jsonResponse({ error: "Payload too large" }, 413);
    }

    const rawText = await request.text();
    if (rawText.length > MAX_POST_BYTES) {
      return jsonResponse({ error: "Payload too large" }, 413);
    }

    let parsedJson: unknown;
    try {
      parsedJson = JSON.parse(rawText);
    } catch {
      return jsonResponse({ error: "Invalid JSON body" }, 400);
    }

    const body = parseSummarizeBody(parsedJson);
    if (!body) {
      return jsonResponse({ error: "Missing required fields: articleId and title/description" }, 400);
    }

    const cache = getEdgeCache();
    const aiCacheKey = new Request(
      `https://wave-api.internal/ai-summary/${encodeURIComponent(body.articleId)}?lang=${encodeURIComponent(body.lang ?? "vi")}`,
    );
    if (cache) {
      const hit = await cache.match(aiCacheKey);
      if (hit) {
        const cachedPayload = (await hit.json()) as SummarizeResponse;
        return jsonResponse({ ...cachedPayload, cached: true }, 200, `public, max-age=${intEnv(env.AI_CACHE_TTL_SEC, DEFAULT_AI_TTL)}`);
      }
    }

    const limitResult = limiter.check(clientIpOf(request));
    if (!limitResult.allowed) {
      return jsonResponse(
        { error: "Rate limit exceeded", retryAfterSec: limitResult.retryAfterSec },
        429,
        "no-store",
        { "Retry-After": String(limitResult.retryAfterSec) },
      );
    }

    const apiKey = env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      return jsonResponse({ error: "AI summarization service is not configured on server" }, 503);
    }

    try {
      let result: SummarizeResponse;
      if (env.GEMINI_RELAY) {
        const id = env.GEMINI_RELAY.idFromName("wnam-gemini-relay-v1");
        const stub = env.GEMINI_RELAY.get(id, { locationHint: "wnam" });
        const relayRes = await stub.fetch("https://gemini-relay.internal/summarize", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(body),
        });
        if (!relayRes.ok) {
          const status = relayRes.status === 429 ? 429 : 502;
          return jsonResponse({ error: "Unable to summarize article right now" }, status);
        }
        result = (await relayRes.json()) as SummarizeResponse;
      } else {
        result = await summarizeWithGemini({
          request: body,
          apiKey,
          model: env.GEMINI_MODEL,
          fetcher,
        });
      }
      const ttl = intEnv(env.AI_CACHE_TTL_SEC, DEFAULT_AI_TTL);
      const response = jsonResponse(result, 200, `public, max-age=${ttl}`);
      if (cache) {
        const putPromise = cache.put(aiCacheKey, response.clone());
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }
      return response;
    } catch (err) {
      const status = err instanceof GeminiProxyError ? (err.status === 429 ? 429 : 502) : 502;
      return jsonResponse({ error: "Unable to summarize article right now" }, status);
    }
  }

  if (url.pathname === "/api/ai/whisper" && request.method === "POST") {
    if (!env.AI) {
      return jsonResponse({ error: "Whisper AI service is not configured on server" }, 503);
    }

    let parsed;
    try {
      parsed = await parseWhisperRequest(request);
    } catch (err) {
      const status = err instanceof WhisperProxyError ? err.status : 400;
      const message = err instanceof Error ? err.message : "Invalid Whisper request";
      return jsonResponse({ error: message }, status);
    }

    const ttl = intEnv(env.WHISPER_CACHE_TTL_SEC, DEFAULT_WHISPER_TTL);
    const cache = getEdgeCache();
    const cacheKey = new Request(
      `https://wave-api.internal/ai-whisper-v2/${encodeURIComponent(parsed.mediaId)}/${parsed.chunkIndex}?mode=${encodeURIComponent(parsed.mode)}&lang=${encodeURIComponent(parsed.language ?? "auto")}&translateTo=${encodeURIComponent(parsed.translateTo ?? "")}`,
    );

    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) {
        const cachedPayload = (await hit.json()) as WhisperResponse;
        return jsonResponse({ ...cachedPayload, cached: true }, 200, `public, max-age=${ttl}`);
      }
    }

    const limitResult = whisperRateLimiter.check(clientIpOf(request));
    if (!limitResult.allowed) {
      return jsonResponse(
        { error: "Whisper rate limit exceeded", retryAfterSec: limitResult.retryAfterSec },
        429,
        "no-store",
        { "Retry-After": String(limitResult.retryAfterSec) },
      );
    }

    try {
      const { language, segments } = await runWhisperTranscription({
        ai: env.AI,
        request: parsed,
      });

      const needsTranslation =
        Boolean(parsed.translateTo) &&
        segments.length > 0 &&
        !language.startsWith(parsed.translateTo!.slice(0, 2));

      if (needsTranslation && env.GEMINI_API_KEY?.trim()) {
        const translateBody = {
          segments: segments.map((seg, i) => ({ i, text: seg.text })),
          sourceLang: language,
          targetLang: parsed.translateTo!,
        };
        try {
          let translatedMap: Record<number, string> = {};
          if (env.GEMINI_RELAY) {
            const id = env.GEMINI_RELAY.idFromName("wnam-gemini-relay-v1");
            const stub = env.GEMINI_RELAY.get(id, { locationHint: "wnam" });
            const relayRes = await stub.fetch("https://gemini-relay.internal/translate-segments", {
              method: "POST",
              headers: { "Content-Type": "application/json" },
              body: JSON.stringify(translateBody),
            });
            if (relayRes.ok) {
              const payload = (await relayRes.json()) as { translations?: Record<string, string> };
              for (const [k, v] of Object.entries(payload.translations ?? {})) {
                translatedMap[Number(k)] = v;
              }
            }
          } else {
            translatedMap = await translateSegmentsWithGemini({
              request: translateBody,
              apiKey: env.GEMINI_API_KEY.trim(),
              model: env.GEMINI_MODEL,
              fetcher,
            });
          }
          for (let i = 0; i < segments.length; i++) {
            const tr = translatedMap[i];
            if (tr) segments[i].translatedText = tr;
          }
        } catch {
          // Graceful degradation: return original Whisper cues even if translation fails.
        }
      }

      const payload: WhisperResponse = {
        mediaId: parsed.mediaId,
        chunkIndex: parsed.chunkIndex,
        language,
        mode: parsed.mode,
        segments,
        aiGenerated: true,
        model: WHISPER_MODEL,
        cached: false,
        updatedAt: new Date().toISOString(),
      };
      const response = jsonResponse(payload, 200, `public, max-age=${ttl}`);
      if (cache && segments.length > 0) {
        const putPromise = cache.put(cacheKey, response.clone());
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }
      return response;
    } catch (err) {
      const status = err instanceof WhisperProxyError ? err.status : 502;
      const message = err instanceof Error ? err.message : "Unable to transcribe audio right now";
      return jsonResponse({ error: message }, status);
    }
  }

  if (url.pathname === "/api/ai/lyrics" && request.method === "GET") {
    const trackId = validateSharedTrackId(url.searchParams.get("trackId"));
    if (!trackId) {
      return jsonResponse({ error: "Invalid trackId" }, 400);
    }

    const cache = getEdgeCache();
    const cacheKey = new Request(`https://wave-api.internal/ai-lyrics-v1/${encodeURIComponent(trackId)}`);
    if (cache) {
      const hit = await cache.match(cacheKey);
      if (hit) return hit;
    }

    try {
      let entry: SharedLyricsEntry | null = null;
      if (env.GEMINI_RELAY) {
        const id = env.GEMINI_RELAY.idFromName("wnam-gemini-relay-v1");
        const stub = env.GEMINI_RELAY.get(id, { locationHint: "wnam" });
        const relayRes = await stub.fetch(`https://gemini-relay.internal/lyrics?trackId=${encodeURIComponent(trackId)}`, {
          method: "GET",
        });
        if (relayRes.ok) {
          entry = (await relayRes.json()) as SharedLyricsEntry;
        }
      } else if (lyricsSql) {
        entry = getStoredLyrics(lyricsSql, trackId);
      }

      if (!entry) {
        return jsonResponse({ found: false }, 404, "no-store");
      }

      const response = jsonResponse({ found: true, ...entry }, 200, `public, max-age=${SHARED_LYRICS_EDGE_TTL}`);
      if (cache) {
        const putPromise = cache.put(cacheKey, response.clone());
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }
      return response;
    } catch {
      return jsonResponse({ error: "Unable to read shared lyrics right now" }, 502);
    }
  }

  if (url.pathname === "/api/ai/lyrics" && request.method === "POST") {
    const contentLength = Number.parseInt(request.headers.get("Content-Length") ?? "0", 10);
    if (Number.isFinite(contentLength) && contentLength > MAX_SHARED_LYRICS_POST_BYTES) {
      return jsonResponse({ error: "Lyrics payload too large" }, 413);
    }

    const rawText = await request.text();
    if (rawText.length > MAX_SHARED_LYRICS_POST_BYTES) {
      return jsonResponse({ error: "Lyrics payload too large" }, 413);
    }

    let parsedJson: unknown;
    try {
      parsedJson = JSON.parse(rawText);
    } catch {
      return jsonResponse({ error: "Invalid JSON body" }, 400);
    }

    const payload = validateSharedLrcPayload(parsedJson);
    if (!payload) {
      return jsonResponse({ error: "Invalid shared Whisper lyrics payload" }, 400);
    }

    const limitResult = limiter.check(clientIpOf(request));
    if (!limitResult.allowed) {
      return jsonResponse(
        { error: "Rate limit exceeded", retryAfterSec: limitResult.retryAfterSec },
        429,
        "no-store",
        { "Retry-After": String(limitResult.retryAfterSec) },
      );
    }

    try {
      let stored = false;
      if (env.GEMINI_RELAY) {
        const id = env.GEMINI_RELAY.idFromName("wnam-gemini-relay-v1");
        const stub = env.GEMINI_RELAY.get(id, { locationHint: "wnam" });
        const relayRes = await stub.fetch("https://gemini-relay.internal/lyrics", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload),
        });
        if (!relayRes.ok) {
          return jsonResponse({ error: "Unable to save shared lyrics" }, 502);
        }
        const resBody = (await relayRes.json()) as { stored?: boolean };
        stored = Boolean(resBody.stored);
      } else if (lyricsSql) {
        stored = saveStoredLyrics(lyricsSql, payload);
      } else {
        return jsonResponse({ error: "Shared lyrics storage is not configured" }, 503);
      }

      const cache = getEdgeCache();
      if (cache && stored) {
        const cacheKey = new Request(`https://wave-api.internal/ai-lyrics-v1/${encodeURIComponent(payload.trackId)}`);
        const warmResponse = jsonResponse(
          { found: true, ...payload, createdAt: new Date().toISOString() },
          200,
          `public, max-age=${SHARED_LYRICS_EDGE_TTL}`,
        );
        const putPromise = cache.put(cacheKey, warmResponse);
        if (ctx) ctx.waitUntil(putPromise);
        else await putPromise;
      }

      return jsonResponse({ ok: true, stored }, 200);
    } catch {
      return jsonResponse({ error: "Unable to save shared lyrics right now" }, 502);
    }
  }

  return jsonResponse({ error: "Not found" }, 404);
}

export class GeminiRelay {
  state: DurableObjectState;
  env: Env;

  constructor(state: DurableObjectState, env: Env) {
    this.state = state;
    this.env = env;
  }

  async fetch(request: Request): Promise<Response> {
    const reqUrl = new URL(request.url);
    if (reqUrl.pathname === "/lyrics") {
      const sql = this.state.storage.sql as unknown as LyricsSqlStorage;
      if (request.method === "GET") {
        const trackId = validateSharedTrackId(reqUrl.searchParams.get("trackId"));
        if (!trackId) return jsonResponse({ error: "Invalid trackId" }, 400);
        const entry = getStoredLyrics(sql, trackId);
        return entry ? jsonResponse(entry, 200) : jsonResponse({ found: false }, 404);
      }
      if (request.method === "POST") {
        const body = validateSharedLrcPayload(await request.json());
        if (!body) return jsonResponse({ error: "Invalid shared lyrics payload" }, 400);
        const stored = saveStoredLyrics(sql, body);
        return jsonResponse({ ok: true, stored }, 200);
      }
      return jsonResponse({ error: "Method not allowed" }, 405);
    }

    const apiKey = this.env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      return jsonResponse({ error: "AI service is not configured on server" }, 503);
    }

    if (reqUrl.pathname === "/translate-segments") {
      const translateBody = parseTranslateSegmentsBody(await request.json());
      if (!translateBody) {
        return jsonResponse({ error: "Invalid translate-segments payload" }, 400);
      }
      try {
        const translations = await translateSegmentsWithGemini({
          request: translateBody,
          apiKey,
          model: this.env.GEMINI_MODEL,
        });
        return jsonResponse({ translations }, 200);
      } catch (err) {
        const status = err instanceof GeminiProxyError ? (err.status === 429 ? 429 : 502) : 502;
        return jsonResponse({ error: "Unable to translate segments right now" }, status);
      }
    }

    const body = parseSummarizeBody(await request.json());
    if (!body) {
      return jsonResponse({ error: "Invalid summarize payload" }, 400);
    }
    try {
      const result = await summarizeWithGemini({
        request: body,
        apiKey,
        model: this.env.GEMINI_MODEL,
      });
      return jsonResponse(result, 200);
    } catch (err) {
      const status = err instanceof GeminiProxyError ? (err.status === 429 ? 429 : 502) : 502;
      return jsonResponse({ error: "Unable to summarize article right now" }, status);
    }
  }
}

export default {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    return handleRequest(request, env, ctx);
  },
};
