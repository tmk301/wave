import { fetchEnrichedMovies } from "./movies.ts";
import { fetchNewsFeed } from "./news.ts";
import { IpRateLimiter } from "./rateLimit.ts";
import { GeminiProxyError, parseSummarizeBody, summarizeWithGemini, type SummarizeResponse } from "./summarize.ts";

export interface Env {
  GEMINI_API_KEY?: string;
  TMDB_API_KEY?: string;
  TMDB_READ_ACCESS_API_KEY?: string;
  GEMINI_MODEL?: string;
  AI_RATE_LIMIT_PER_MINUTE?: string;
  NEWS_CACHE_TTL_SEC?: string;
  MOVIES_CACHE_TTL_SEC?: string;
  AI_CACHE_TTL_SEC?: string;
  GEMINI_RELAY?: DurableObjectNamespace;
}

const MAX_POST_BYTES = 8192;
const DEFAULT_MOVIES_TTL = 86_400;
const DEFAULT_NEWS_TTL = 600;
const DEFAULT_AI_TTL = 86_400;

const aiLimiter = new IpRateLimiter(60_000, 20);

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

export async function handleRequest(
  request: Request,
  env: Env,
  ctx?: ExecutionContext,
  fetcher: typeof fetch = fetch,
  limiter: IpRateLimiter = aiLimiter,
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
      timestamp: new Date().toISOString(),
    });
  }

  if (url.pathname === "/api/movies" && request.method === "GET") {
    const lang = (url.searchParams.get("lang") ?? "vi").slice(0, 10);
    const ttl = intEnv(env.MOVIES_CACHE_TTL_SEC, DEFAULT_MOVIES_TTL);
    const cache = getEdgeCache();
    const cacheKey = new Request(`https://wave-api.internal/movies-v2?lang=${encodeURIComponent(lang)}`);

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
      `https://wave-api.internal/news?topic=${encodeURIComponent(topic)}&source=${encodeURIComponent(source)}&limit=${Number.isFinite(limit) ? limit : 60}`,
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

    const clientIp = request.headers.get("CF-Connecting-IP") ?? request.headers.get("X-Forwarded-For")?.split(",")[0] ?? "local";
    const limitResult = limiter.check(clientIp);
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
    const apiKey = this.env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      return jsonResponse({ error: "AI summarization service is not configured on server" }, 503);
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
