import { OFFICIAL_RSS_FEEDS, type RssFeedSpec } from "./rssFeeds.ts";
import { safeFetchText } from "./ssrf.ts";

export type FeedFormat = "rss" | "atom" | "json";

export interface FeedParseSpec {
  sourceId: string;
  sourceName: string;
  topic: string;
  url: string;
}

export interface NewsApiItem {
  id: string;
  title: string;
  description: string;
  link: string;
  imageUrl?: string;
  sourceId: string;
  sourceName: string;
  topic: string;
  publishedAtMs: number;
}

export interface NewsResponse {
  articles: NewsApiItem[];
  updatedAt: string;
  failedFeeds: number;
}

export interface ParsedFeedResult {
  format: FeedFormat | null;
  feedTitle?: string;
  items: NewsApiItem[];
}

// ISO-8859-1 named entities, code points 160..255 in order, plus the typographic ones news sites use.
const LATIN1_ENTITY_NAMES = (
  "nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr " +
  "deg plusmn sup2 sup3 acute micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest " +
  "Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml " +
  "ETH Ntilde Ograve Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig " +
  "agrave aacute acirc atilde auml aring aelig ccedil egrave eacute ecirc euml igrave iacute icirc iuml " +
  "eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml"
).split(" ");

export const NAMED_HTML_ENTITIES: Record<string, string> = {
  amp: "&",
  lt: "<",
  gt: ">",
  quot: "\"",
  apos: "'",
  ndash: "\u2013",
  mdash: "\u2014",
  lsquo: "\u2018",
  rsquo: "\u2019",
  sbquo: "\u201a",
  ldquo: "\u201c",
  rdquo: "\u201d",
  bdquo: "\u201e",
  bull: "\u2022",
  hellip: "\u2026",
  prime: "\u2032",
  euro: "\u20ac",
  trade: "\u2122",
  ...Object.fromEntries(LATIN1_ENTITY_NAMES.map((name, i) => [name, String.fromCodePoint(160 + i)])),
};
NAMED_HTML_ENTITIES.nbsp = " ";

function decodeEntitiesOnce(input: string): string {
  return input.replace(/&(#\d+|#[xX][0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);/g, (whole: string, body: string) => {
    if (body.startsWith("#")) {
      const code = body[1] === "x" || body[1] === "X"
        ? Number.parseInt(body.slice(2), 16)
        : Number.parseInt(body.slice(1), 10);
      return Number.isFinite(code) && code > 0 && code <= 0x10ffff ? String.fromCodePoint(code) : "";
    }
    return NAMED_HTML_ENTITIES[body] ?? whole;
  });
}

/**
 * Decodes HTML entities in one left-to-right pass, so "&amp;lt;" becomes "&lt;", not "<". Text that a feed
 * encoded twice (Thanh Niên's "&amp;aacute;") needs `maxPasses` 2: it decodes again until stable.
 */
export function decodeHtmlEntities(input: string, maxPasses = 1): string {
  let current = input;
  for (let pass = 0; pass < maxPasses && current.includes("&"); pass++) {
    const next = decodeEntitiesOnce(current);
    if (next === current) break;
    current = next;
  }
  return current;
}

const VIETNAM_UTC_OFFSET_MS = 7 * 60 * 60 * 1000;

/**
 * Reads a feed date. Dates with a zone go to Date.parse. Dates without one are Vietnam local time, as the
 * official outlets are Vietnamese: Tuổi Trẻ writes "12/11/2026 6:57:00 PM" (month/day/year), which
 * Date.parse on a Worker (UTC) would read as 18:57 UTC, seven hours late.
 */
export function parseFeedDateMs(raw: string): number | null {
  const text = raw.trim();
  if (!text) return null;
  const us = text.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})\s+(\d{1,2}):(\d{2})(?::(\d{2}))?\s*([AaPp][Mm])?$/);
  if (us) {
    const [, month, day, year, hourRaw, minute, second, meridiem] = us;
    let hour = Number(hourRaw);
    if (meridiem) {
      const pm = meridiem.toUpperCase() === "PM";
      if (hour === 12) hour = pm ? 12 : 0;
      else if (pm) hour += 12;
    }
    const utc = Date.UTC(Number(year), Number(month) - 1, Number(day), hour, Number(minute), Number(second ?? 0));
    return Number.isFinite(utc) ? utc - VIETNAM_UTC_OFFSET_MS : null;
  }
  const isoLocal = text.match(/^\d{4}-\d{2}-\d{2}[T ]\d{2}:\d{2}(?::\d{2}(?:\.\d+)?)?$/);
  if (isoLocal) {
    const parsed = Date.parse(`${text.replace(" ", "T")}+07:00`);
    return Number.isFinite(parsed) ? parsed : null;
  }
  const parsed = Date.parse(text);
  return Number.isFinite(parsed) ? parsed : null;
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

function normalizeImageUrl(raw: string | undefined): string | undefined {
  if (!raw) return undefined;
  const cleaned = decodeHtmlEntities(raw).trim();
  if (cleaned.startsWith("https://")) return cleaned;
  if (cleaned.startsWith("http://")) return `https://${cleaned.slice("http://".length)}`;
  return undefined;
}

function extractImageUrl(itemBlock: string, rawDescription: string): string | undefined {
  const enclosure = itemBlock.match(/<enclosure[^>]+url=["']([^"']+)["']/i)?.[1];
  const normEnc = normalizeImageUrl(enclosure);
  if (normEnc) return normEnc;

  const mediaContent = itemBlock.match(/<media:(?:content|thumbnail)[^>]+url=["']([^"']+)["']/i)?.[1];
  const normMedia = normalizeImageUrl(mediaContent);
  if (normMedia) return normMedia;

  const imgSrc = rawDescription.match(/<img[^>]+(?:data-original|src)=["']([^"']+)["']/i)?.[1];
  return normalizeImageUrl(imgSrc);
}

function stripHtml(html: string): string {
  return decodeHtmlEntities(
    html
      .replace(/<script[\s\S]*?<\/script>/gi, " ")
      .replace(/<style[\s\S]*?<\/style>/gi, " ")
      .replace(/<br\s*\/?>/gi, " ")
      .replace(/<[^>]+>/g, " "),
    2,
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

function canonicalArticleLink(rawLink: string): string | null {
  const cleaned = decodeHtmlEntities(rawLink).trim().split("#")[0];
  if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) return null;
  return cleaned.startsWith("http://") ? `https://${cleaned.slice("http://".length)}` : cleaned;
}

function parseJsonFeedItems(raw: string, spec: FeedParseSpec, limit: number): ParsedFeedResult {
  try {
    const obj = JSON.parse(raw) as {
      title?: unknown;
      items?: Array<{
        title?: unknown;
        url?: unknown;
        external_url?: unknown;
        summary?: unknown;
        content_text?: unknown;
        content_html?: unknown;
        image?: unknown;
        banner_image?: unknown;
        date_published?: unknown;
        date_modified?: unknown;
      }>;
    };
    if (!obj || typeof obj !== "object" || !Array.isArray(obj.items)) {
      return { format: null, items: [] };
    }
    const feedTitle = typeof obj.title === "string" ? stripHtml(obj.title).slice(0, 120) : undefined;
    const items: NewsApiItem[] = [];
    for (const row of obj.items) {
      if (items.length >= limit) break;
      const title = typeof row.title === "string" ? stripHtml(row.title) : "";
      const linkRaw =
        typeof row.url === "string" ? row.url : typeof row.external_url === "string" ? row.external_url : "";
      const link = canonicalArticleLink(linkRaw);
      if (!title || !link) continue;

      const rawDesc =
        (typeof row.summary === "string" && row.summary) ||
        (typeof row.content_text === "string" && row.content_text) ||
        (typeof row.content_html === "string" && row.content_html) ||
        "";
      const description = stripHtml(rawDesc) || title;
      const imageUrl =
        normalizeImageUrl(typeof row.image === "string" ? row.image : undefined) ??
        normalizeImageUrl(typeof row.banner_image === "string" ? row.banner_image : undefined) ??
        extractImageUrl("", typeof row.content_html === "string" ? row.content_html : "");
      const dateRaw =
        (typeof row.date_published === "string" && row.date_published) ||
        (typeof row.date_modified === "string" && row.date_modified) ||
        "";
      const parsedTime = parseFeedDateMs(dateRaw) ?? Number.NaN;
      items.push({
        id: stableId(link),
        title,
        description,
        link,
        imageUrl,
        sourceId: spec.sourceId,
        sourceName: spec.sourceName,
        topic: spec.topic,
        publishedAtMs: Number.isFinite(parsedTime) ? parsedTime : Date.now(),
      });
    }
    return { format: "json", feedTitle, items };
  } catch {
    return { format: null, items: [] };
  }
}

function extractAtomLink(entryBlock: string): string {
  const linkTags = entryBlock.match(/<link\b[^>]*>/gi) ?? [];
  for (const tag of linkTags) {
    const rel = tag.match(/\brel=["']([^"']+)["']/i)?.[1]?.toLowerCase() ?? "alternate";
    const href = tag.match(/\bhref=["']([^"']+)["']/i)?.[1];
    if (rel === "alternate" && href) return href;
  }
  for (const tag of linkTags) {
    const href = tag.match(/\bhref=["']([^"']+)["']/i)?.[1];
    if (href) return href;
  }
  return extractTag(entryBlock, "link");
}

function parseAtomItems(xml: string, spec: FeedParseSpec, limit: number): ParsedFeedResult {
  const header = xml.split(/<entry\b/i)[0] ?? xml;
  const feedTitle = stripHtml(extractTag(header, "title")).slice(0, 120) || undefined;
  const items: NewsApiItem[] = [];
  const entryRegex = /<entry\b[^>]*>([\s\S]*?)<\/entry>/gi;
  let match: RegExpExecArray | null;

  while ((match = entryRegex.exec(xml)) !== null && items.length < limit) {
    const block = match[1];
    const title = stripHtml(extractTag(block, "title"));
    const link = canonicalArticleLink(extractAtomLink(block));
    if (!title || !link) continue;

    const rawDesc = extractTag(block, "summary") || extractTag(block, "content");
    const description = stripHtml(rawDesc) || title;
    const imageUrl = extractImageUrl(block, rawDesc);
    const dateRaw = extractTag(block, "published") || extractTag(block, "updated");
    const parsedTime = parseFeedDateMs(dateRaw) ?? Number.NaN;

    items.push({
      id: stableId(link),
      title,
      description,
      link,
      imageUrl,
      sourceId: spec.sourceId,
      sourceName: spec.sourceName,
      topic: spec.topic,
      publishedAtMs: Number.isFinite(parsedTime) ? parsedTime : Date.now(),
    });
  }

  return { format: items.length > 0 ? "atom" : null, feedTitle, items };
}

export function parseFeedItems(raw: string, spec: FeedParseSpec, limit = 15): ParsedFeedResult {
  const trimmed = raw.trimStart();
  if (trimmed.startsWith("{")) {
    return parseJsonFeedItems(trimmed, spec, limit);
  }

  if (/<entry\b/i.test(raw) && !/<item\b/i.test(raw)) {
    return parseAtomItems(raw, spec, limit);
  }

  const header = raw.split(/<item\b/i)[0] ?? raw;
  const feedTitle = stripHtml(extractTag(header, "title")).slice(0, 120) || undefined;
  const items: NewsApiItem[] = [];
  const itemRegex = /<item\b[^>]*>([\s\S]*?)<\/item>/gi;
  let match: RegExpExecArray | null;

  while ((match = itemRegex.exec(raw)) !== null && items.length < limit) {
    const block = match[1];
    const title = stripHtml(extractTag(block, "title"));
    const link = canonicalArticleLink(extractTag(block, "link"));
    if (!title || !link) continue;

    const rawDesc = extractTag(block, "description") || extractTag(block, "content:encoded");
    const description = stripHtml(rawDesc);
    const imageUrl = extractImageUrl(block, rawDesc);
    const pubDateRaw = extractTag(block, "pubDate") || extractTag(block, "dc:date");
    const parsedTime = parseFeedDateMs(pubDateRaw) ?? Number.NaN;
    const publishedAtMs = Number.isFinite(parsedTime) ? parsedTime : Date.now();

    items.push({
      id: stableId(link),
      title,
      description: description || title,
      link,
      imageUrl,
      sourceId: spec.sourceId,
      sourceName: spec.sourceName,
      topic: spec.topic,
      publishedAtMs,
    });
  }

  return { format: items.length > 0 ? "rss" : null, feedTitle, items };
}

export function parseRssItems(xml: string, spec: RssFeedSpec | FeedParseSpec, limit = 15): NewsApiItem[] {
  return parseFeedItems(xml, spec, limit).items;
}

export async function fetchCustomFeed(opts: {
  url: string;
  sourceId: string;
  sourceName: string;
  topic: string;
  limit?: number;
  fetcher?: typeof fetch;
}): Promise<NewsResponse> {
  const limit = Math.min(Math.max(opts.limit ?? 20, 5), 50);
  const fetched = await safeFetchText(opts.url, { fetcher: opts.fetcher, timeoutMs: 5_000 });
  const parsed = parseFeedItems(
    fetched.text,
    {
      sourceId: opts.sourceId,
      sourceName: opts.sourceName,
      topic: opts.topic,
      url: fetched.url,
    },
    limit,
  );
  parsed.items.sort((a, b) => b.publishedAtMs - a.publishedAtMs);
  return {
    articles: parsed.items,
    updatedAt: new Date().toISOString(),
    failedFeeds: parsed.items.length > 0 ? 0 : 1,
  };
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

  // When fetching "all" across all outlets, sample the primary topics per outlet so edge worker stays fast.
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
          headers: {
            "User-Agent": "WaveApp/1.2 (+https://github.com/tmk301/wave)",
            Accept: "application/rss+xml, application/atom+xml, application/xml, text/xml",
          },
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
