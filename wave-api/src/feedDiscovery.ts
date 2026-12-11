import { decodeHtmlEntities, parseFeedItems, type FeedFormat } from "./news.ts";
import { assertSafePublicUrl, isSafePublicUrl, safeFetchText, SsrfGuardError } from "./ssrf.ts";

export interface DiscoveredFeed {
  feedUrl: string;
  siteUrl: string;
  title: string;
  format: FeedFormat;
  sampleCount: number;
  sampleTitles: string[];
}

export class FeedDiscoveryError extends Error {
  public readonly status: number;

  constructor(message: string, status = 422) {
    super(message);
    this.status = status;
  }
}

const COMMON_FEED_PATHS = [
  "/rss",
  "/feed",
  "/feed.xml",
  "/rss.xml",
  "/atom.xml",
  "/index.xml",
  "/rss/tin-moi-nhat.rss",
];

function extractHtmlTitle(html: string): string {
  const match = html.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
  if (!match) return "";
  return decodeHtmlEntities(match[1].replace(/\s+/g, " ").trim()).slice(0, 120);
}

export function extractAlternateFeedLinks(html: string, baseUrl: string): string[] {
  const links: string[] = [];
  const seen = new Set<string>();
  const linkRegex = /<link\b[^>]*>/gi;
  let match: RegExpExecArray | null;

  while ((match = linkRegex.exec(html)) !== null) {
    const tag = match[0];
    const rel = tag.match(/\brel=["']([^"']+)["']/i)?.[1]?.toLowerCase() ?? "";
    if (!rel.split(/\s+/).includes("alternate")) continue;

    const type = tag.match(/\btype=["']([^"']+)["']/i)?.[1]?.toLowerCase() ?? "";
    const isFeedType =
      type.includes("rss") ||
      type.includes("atom") ||
      type.includes("feed+json") ||
      type === "application/xml" ||
      type === "text/xml";
    if (!isFeedType) continue;

    const hrefRaw = tag.match(/\bhref=["']([^"']+)["']/i)?.[1];
    if (!hrefRaw) continue;
    try {
      const resolved = new URL(decodeHtmlEntities(hrefRaw.trim()), baseUrl);
      if (!isSafePublicUrl(resolved)) continue;
      const canonical = resolved.toString();
      if (!seen.has(canonical)) {
        seen.add(canonical);
        links.push(canonical);
      }
    } catch {
      // Ignore malformed hrefs.
    }
  }
  return links;
}

function fallbackTitleFromHost(url: string): string {
  try {
    return new URL(url).hostname.replace(/^www\./i, "");
  } catch {
    return "Custom Feed";
  }
}

export async function discoverFeed(rawInput: string, fetcher: typeof fetch = fetch): Promise<DiscoveredFeed> {
  const initialUrl = assertSafePublicUrl(rawInput);
  const spec = {
    sourceId: "custom",
    sourceName: fallbackTitleFromHost(initialUrl.toString()),
    topic: "thoi-su",
    url: initialUrl.toString(),
  };

  let initialRes;
  try {
    initialRes = await safeFetchText(initialUrl.toString(), {
      fetcher,
      timeoutMs: 6_000,
      maxBytes: 1_500_000,
      truncateOnOverflow: true,
    });
  } catch (err) {
    if (err instanceof SsrfGuardError) {
      throw new FeedDiscoveryError(err.message, err.status);
    }
    throw new FeedDiscoveryError("Could not reach website", 502);
  }

  // Case 1: The user entered a direct RSS / Atom / JSON Feed URL.
  const directParsed = parseFeedItems(initialRes.text, spec, 5);
  if (directParsed.items.length > 0 && directParsed.format) {
    const siteUrl = new URL(initialRes.url).origin;
    return {
      feedUrl: initialRes.url,
      siteUrl,
      title: directParsed.feedTitle || fallbackTitleFromHost(initialRes.url),
      format: directParsed.format,
      sampleCount: directParsed.items.length,
      sampleTitles: directParsed.items.slice(0, 3).map((item) => item.title),
    };
  }

  // Case 2: HTML page -> discover <link rel="alternate"> candidates first, then common paths.
  const htmlTitle = extractHtmlTitle(initialRes.text);
  const alternateCandidates = extractAlternateFeedLinks(initialRes.text, initialRes.url);
  const origin = new URL(initialRes.url).origin;
  const fallbackCandidates = COMMON_FEED_PATHS.map((path) => `${origin}${path}`);

  const candidates: string[] = [];
  const tried = new Set<string>([initialRes.url]);
  for (const url of [...alternateCandidates, ...fallbackCandidates]) {
    if (!tried.has(url)) {
      tried.add(url);
      candidates.push(url);
    }
  }

  for (const candidateUrl of candidates.slice(0, 8)) {
    try {
      const res = await safeFetchText(candidateUrl, { fetcher, timeoutMs: 4_000 });
      const parsed = parseFeedItems(res.text, { ...spec, url: res.url }, 5);
      if (parsed.items.length > 0 && parsed.format) {
        return {
          feedUrl: res.url,
          siteUrl: origin,
          title: parsed.feedTitle || htmlTitle || fallbackTitleFromHost(res.url),
          format: parsed.format,
          sampleCount: parsed.items.length,
          sampleTitles: parsed.items.slice(0, 3).map((item) => item.title),
        };
      }
    } catch {
      // Probe next candidate.
    }
  }

  throw new FeedDiscoveryError("No valid RSS, Atom, or JSON Feed found on this website", 422);
}
