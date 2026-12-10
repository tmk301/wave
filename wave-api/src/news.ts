import { OFFICIAL_RSS_FEEDS, type NewsSourceId, type NewsTopicId, type RssFeedSpec } from "./rssFeeds.ts";

export interface NewsApiItem {
  id: string;
  title: string;
  description: string;
  link: string;
  imageUrl?: string;
  sourceId: NewsSourceId;
  sourceName: string;
  topic: NewsTopicId;
  publishedAtMs: number;
}

export interface NewsResponse {
  articles: NewsApiItem[];
  updatedAt: string;
  failedFeeds: number;
}

export function decodeHtmlEntities(input: string): string {
  return input
    .replace(/&amp;/g, "&")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&quot;/g, "\"")
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&nbsp;/g, " ")
    .replace(/&#(\d+);/g, (_, dec: string) => {
      const code = Number.parseInt(dec, 10);
      return Number.isFinite(code) ? String.fromCodePoint(code) : "";
    })
    .replace(/&#x([0-9a-fA-F]+);/g, (_, hex: string) => {
      const code = Number.parseInt(hex, 16);
      return Number.isFinite(code) ? String.fromCodePoint(code) : "";
    });
}

function unwrapCdata(raw: string): string {
  const match = raw.match(/^<!\[CDATA\[([\s\S]*?)\]\]>$/);
  return match ? match[1] : raw;
}

function extractTag(block: string, tag: string): string {
  const re = new RegExp(`<${tag}(?:\\s[^>]*)?>([\\s\\S]*?)<\\/${tag}>`, "i");
  const match = block.match(re);
  if (!match) return "";
  return unwrapCdata(match[1].trim()).trim();
}

function extractImageUrl(itemBlock: string, rawDescription: string): string | undefined {
  const enclosure = itemBlock.match(/<enclosure[^>]+url=["']([^"']+)["']/i)?.[1];
  if (enclosure && enclosure.startsWith("https://")) return enclosure;

  const mediaContent = itemBlock.match(/<media:(?:content|thumbnail)[^>]+url=["']([^"']+)["']/i)?.[1];
  if (mediaContent && mediaContent.startsWith("https://")) return mediaContent;

  const imgSrc = rawDescription.match(/<img[^>]+(?:data-original|src)=["']([^"']+)["']/i)?.[1];
  if (imgSrc) {
    const cleaned = decodeHtmlEntities(imgSrc).trim();
    if (cleaned.startsWith("https://")) return cleaned;
    if (cleaned.startsWith("http://")) return `https://${cleaned.slice("http://".length)}`;
  }
  return undefined;
}

function stripHtml(html: string): string {
  return decodeHtmlEntities(
    html
      .replace(/<script[\s\S]*?<\/script>/gi, " ")
      .replace(/<style[\s\S]*?<\/style>/gi, " ")
      .replace(/<br\s*\/?>/gi, " ")
      .replace(/<[^>]+>/g, " "),
  )
    .replace(/\s+/g, " ")
    .trim();
}

function stableId(url: string): string {
  // Deterministic 64-bit FNV-1a hex digest (fast, zero-dependency, collision-resistant for article URLs).
  let h1 = 0x811c9dc5;
  let h2 = 0x01000193;
  for (let i = 0; i < url.length; i++) {
    const c = url.charCodeAt(i);
    h1 = Math.imul(h1 ^ c, 0x01000193) >>> 0;
    h2 = Math.imul(h2 ^ (c + i), 0x85ebca6b) >>> 0;
  }
  return `${h1.toString(16).padStart(8, "0")}${h2.toString(16).padStart(8, "0")}`;
}

export function parseRssItems(xml: string, spec: RssFeedSpec, limit = 15): NewsApiItem[] {
  const items: NewsApiItem[] = [];
  const itemRegex = /<item\b[^>]*>([\s\S]*?)<\/item>/gi;
  let match: RegExpExecArray | null;

  while ((match = itemRegex.exec(xml)) !== null && items.length < limit) {
    const block = match[1];
    const title = stripHtml(extractTag(block, "title"));
    const link = decodeHtmlEntities(extractTag(block, "link")).trim();
    if (!title || !link || !link.startsWith("http")) continue;

    const rawDesc = extractTag(block, "description");
    const description = stripHtml(rawDesc);
    const imageUrl = extractImageUrl(block, rawDesc);
    const pubDateRaw = extractTag(block, "pubDate");
    const parsedTime = pubDateRaw ? Date.parse(pubDateRaw) : Number.NaN;
    const publishedAtMs = Number.isFinite(parsedTime) ? parsedTime : Date.now();
    const canonicalLink = link.split("#")[0];

    items.push({
      id: stableId(canonicalLink),
      title,
      description: description || title,
      link: canonicalLink.startsWith("http://") ? `https://${canonicalLink.slice("http://".length)}` : canonicalLink,
      imageUrl,
      sourceId: spec.sourceId,
      sourceName: spec.sourceName,
      topic: spec.topic,
      publishedAtMs,
    });
  }

  return items;
}

export async function fetchNewsFeed(opts: {
  topic?: string;
  source?: string;
  limit?: number;
  fetcher?: typeof fetch;
}): Promise<NewsResponse> {
  const fetcher = opts.fetcher ?? fetch;
  const topicFilter = opts.topic && opts.topic !== "all" ? opts.topic : undefined;
  const sourceFilter = opts.source && opts.source !== "all" ? opts.source : undefined;
  const limit = Math.min(Math.max(opts.limit ?? 60, 10), 100);

  const selectedFeeds = OFFICIAL_RSS_FEEDS.filter(
    (feed) =>
      (!topicFilter || feed.topic === topicFilter) &&
      (!sourceFilter || feed.sourceId === sourceFilter),
  );

  // When fetching "all" across all outlets, sample the 3 primary topics per outlet so edge worker stays fast.
  const feedsToRead =
    !topicFilter && !sourceFilter
      ? selectedFeeds.filter((f) => f.topic === "thoi-su" || f.topic === "cong-nghe" || f.topic === "giai-tri" || f.topic === "kinh-doanh")
      : selectedFeeds;

  let failedFeeds = 0;
  const results = await Promise.all(
    feedsToRead.map(async (feed) => {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 4500);
      try {
        const res = await fetcher(feed.url, {
          headers: { "User-Agent": "WaveApp/1.1 (+https://github.com/tmk301/wave)", Accept: "application/rss+xml, application/xml, text/xml" },
          signal: controller.signal,
        });
        if (!res.ok) {
          failedFeeds++;
          return [] as NewsApiItem[];
        }
        const xml = await res.text();
        return parseRssItems(xml, feed, topicFilter ? 18 : 8);
      } catch {
        failedFeeds++;
        return [] as NewsApiItem[];
      } finally {
        clearTimeout(timer);
      }
    }),
  );

  const seen = new Set<string>();
  const merged: NewsApiItem[] = [];
  for (const list of results) {
    for (const article of list) {
      if (seen.has(article.id)) continue;
      seen.add(article.id);
      merged.push(article);
    }
  }
  merged.sort((a, b) => b.publishedAtMs - a.publishedAtMs);

  return {
    articles: merged.slice(0, limit),
    updatedAt: new Date().toISOString(),
    failedFeeds,
  };
}
