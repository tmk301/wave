import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { discoverFeed, extractAlternateFeedLinks } from "./feedDiscovery.ts";
import { handleRequest } from "./index.ts";
import { validateSharedLrcPayload, validateSharedTrackId, type LyricsSqlStorage } from "./lyricsStore.ts";
import { fetchEnrichedMovies } from "./movies.ts";
import { decodeHtmlEntities, parseFeedDateMs, parseFeedItems, parseRssItems } from "./news.ts";
import { IpRateLimiter } from "./rateLimit.ts";
import { isSafePublicUrl, normalizeUserUrl } from "./ssrf.ts";
import { extractBulletsFromModelText, parseSummarizeBody } from "./summarize.ts";
import { MAX_WHISPER_AUDIO_BYTES, normalizeWhisperSegments, type WhisperAiRunner } from "./whisper.ts";

describe("IpRateLimiter", () => {
  it("allows up to max requests and blocks subsequent ones until window expires", () => {
    const limiter = new IpRateLimiter(60_000, 2);
    assert.equal(limiter.check("1.2.3.4", 1000).allowed, true);
    assert.equal(limiter.check("1.2.3.4", 2000).allowed, true);
    const blocked = limiter.check("1.2.3.4", 3000);
    assert.equal(blocked.allowed, false);
    assert.ok(blocked.retryAfterSec >= 58);
    assert.equal(limiter.check("1.2.3.4", 62_000).allowed, true);
  });
});

describe("parseRssItems", () => {
  it("extracts Vietnamese RSS title, CDATA description, and embedded thumbnail image", () => {
    const sampleXml = `<?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0"><channel>
        <item>
          <title><![CDATA[AI mới hỗ trợ đọc báo nhanh hơn]]></title>
          <description><![CDATA[<a href="https://vnexpress.net/ai-1.html"><img src="https://i1-sohoa.vnecdn.net/2026/12/ai.jpg" /></a>Công nghệ AI giúp tóm tắt tin tức chỉ trong vài giây &amp; tiết kiệm thời gian.]]></description>
          <pubDate>Thu, 10 Dec 2026 09:00:00 +0700</pubDate>
          <link>https://vnexpress.net/ai-1.html</link>
        </item>
      </channel></rss>`;

    const items = parseRssItems(sampleXml, {
      sourceId: "vnexpress",
      sourceName: "VnExpress",
      topic: "cong-nghe",
      url: "https://vnexpress.net/rss/so-hoa.rss",
    });

    assert.equal(items.length, 1);
    assert.equal(items[0].title, "AI mới hỗ trợ đọc báo nhanh hơn");
    assert.equal(items[0].imageUrl, "https://i1-sohoa.vnecdn.net/2026/12/ai.jpg");
    assert.match(items[0].description, /tiết kiệm thời gian/);
    assert.ok(!items[0].description.includes("<img"));
    assert.equal(items[0].sourceName, "VnExpress");
    assert.equal(items[0].topic, "cong-nghe");
  });
});

describe("feed dates and HTML entities", () => {
  it("reads Tuổi Trẻ dates without a zone as Vietnam time and keeps zoned dates", () => {
    const vn1857 = Date.UTC(2026, 11, 11, 11, 57, 0);
    assert.equal(parseFeedDateMs("12/11/2026 6:57:00 PM"), vn1857);
    assert.equal(parseFeedDateMs("12/11/2026 12:05:00 AM"), Date.UTC(2026, 11, 10, 17, 5, 0));
    assert.equal(parseFeedDateMs("12/11/2026 12:05:00 PM"), Date.UTC(2026, 11, 11, 5, 5, 0));
    assert.equal(parseFeedDateMs("2026-12-11T18:57:00"), vn1857);
    assert.equal(parseFeedDateMs("Fri, 11 Dec 2026 18:57:00 +0700"), vn1857);
    assert.equal(parseFeedDateMs("Fri, 11 Dec 26 18:57:00 +0700"), vn1857);
    assert.equal(parseFeedDateMs("2026-12-11T11:57:00Z"), vn1857);
    assert.equal(parseFeedDateMs(""), null);
    assert.equal(parseFeedDateMs("not a date"), null);

    const items = parseRssItems(
      `<rss><channel><item><title><![CDATA[Tin Tuổi Trẻ]]></title>
        <link><![CDATA[https://tuoitre.vn/tin-1.htm]]></link>
        <pubDate>12/11/2026 6:57:00 PM</pubDate></item></channel></rss>`,
      { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "thoi-su", url: "https://tuoitre.vn/rss/thoi-su.rss" },
    );
    assert.equal(items[0].publishedAtMs, vn1857);
  });

  it("decodes named, numeric and double-encoded entities in Thanh Niên titles and descriptions", () => {
    assert.equal(decodeHtmlEntities("Kh&aacute;t vọng &#039;h&ugrave;ng cường&#039;"), "Khát vọng 'hùng cường'");
    assert.equal(decodeHtmlEntities("&amp;lt;b&amp;gt;"), "&lt;b&gt;");
    assert.equal(decodeHtmlEntities("&amp;aacute;", 2), "á");
    assert.equal(decodeHtmlEntities("&amp;amp;amp;", 2), "&amp;");
    assert.equal(decodeHtmlEntities("AT&T &unknown; &#x1F600;"), "AT&T &unknown; \u{1F600}");

    const items = parseRssItems(
      `<rss><channel><item>
        <title><![CDATA[C&ocirc;ng an Quảng Ng&atilde;i &amp;aacute;]]></title>
        <description><![CDATA[<a href="https://thanhnien.vn/a.htm"><img src="https://images2.thanhnien.vn/a.jpg"></a> C&ocirc;ng an tỉnh ph&aacute;t th&ocirc;ng b&aacute;o &ndash; xong.]]></description>
        <link>https://thanhnien.vn/a.htm</link>
        <pubDate>Fri, 11 Dec 26 21:21:00 +0700</pubDate></item></channel></rss>`,
      { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "thoi-su", url: "https://thanhnien.vn/rss/thoi-su.rss" },
    );
    assert.equal(items[0].title, "Công an Quảng Ngãi á");
    assert.equal(items[0].description, "Công an tỉnh phát thông báo \u2013 xong.");
    assert.equal(items[0].imageUrl, "https://images2.thanhnien.vn/a.jpg");
    assert.equal(items[0].publishedAtMs, Date.UTC(2026, 11, 11, 14, 21, 0));

    // Non-CDATA entity-escaped HTML in standard RSS/Atom feeds must extract images and strip tags cleanly.
    const nonCdata = parseRssItems(
      `<rss><channel><item>
        <title>Tin &amp;aacute; mới</title>
        <description>&lt;p&gt;&lt;img src=&quot;https://images2.thanhnien.vn/b.jpg&quot;&gt; Tin mới &amp;aacute;&lt;/p&gt;</description>
        <link>https://thanhnien.vn/b.htm</link>
        <pubDate>Fri, 11 Dec 26 21:21:00 +0700</pubDate></item></channel></rss>`,
      { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "thoi-su", url: "https://thanhnien.vn/rss/thoi-su.rss" },
    );
    assert.equal(nonCdata[0].imageUrl, "https://images2.thanhnien.vn/b.jpg");
    assert.equal(nonCdata[0].description, "Tin mới á");
    assert.ok(!nonCdata[0].description.includes("<p>"));
  });
});

describe("fetchEnrichedMovies", () => {
  it("returns curated open catalog without TMDB credentials", async () => {
    const result = await fetchEnrichedMovies({ lang: "vi" });
    assert.ok(result.movies.length >= 10);
    assert.equal(result.tmdbEnriched, false);
    assert.ok(result.movies.every((m) => m.streamUrl.startsWith("https://")));
  });

  it("enriches movies with TMDB metadata and appends attribution", async () => {
    const mockFetch: typeof fetch = async () =>
      new Response(
        JSON.stringify({
          title: "Big Buck Bunny (TMDB)",
          overview: "Mô tả từ TMDB.",
          poster_path: "/poster.jpg",
          backdrop_path: "/backdrop.jpg",
          vote_average: 7.24,
          runtime: 10,
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );

    const result = await fetchEnrichedMovies({ lang: "vi", tmdbReadToken: "fake-token", fetcher: mockFetch });
    assert.equal(result.tmdbEnriched, true);
    const bunny = result.movies.find((m) => m.id === "blender-big-buck-bunny");
    assert.ok(bunny);
    assert.equal(bunny.posterUrl, "https://image.tmdb.org/t/p/w500/poster.jpg");
    assert.equal(bunny.rating, 7.2);
    assert.match(bunny.attribution, /TMDB/);
     // The streamed file's own length wins over TMDB's rounded runtime (10 min here).
    assert.equal(bunny.durationSec, 596);
  });
});

describe("summarize helpers & router", () => {
  it("extracts 2-3 bullets from JSON or bullet text", () => {
    assert.deepEqual(
      extractBulletsFromModelText('{"bullets": ["Ý chính thứ nhất rõ ràng.", "Ý chính thứ hai ngắn gọn.", "Ý chính thứ ba."]}'),
      ["Ý chính thứ nhất rõ ràng.", "Ý chính thứ hai ngắn gọn.", "Ý chính thứ ba."],
    );
    assert.deepEqual(
      extractBulletsFromModelText("- Điểm một rất quan trọng\n- Điểm hai cần lưu ý"),
      ["Điểm một rất quan trọng", "Điểm hai cần lưu ý"],
    );
  });

  it("validates summarize request payloads", () => {
    assert.equal(parseSummarizeBody({}), null);
    const valid = parseSummarizeBody({ articleId: "abc", title: "Tiêu đề", description: "Nội dung" });
    assert.ok(valid);
    assert.equal(valid.lang, "vi");
  });

  it("handles POST /api/ai/summarize with mocked Gemini response and enforces rate limits", async () => {
    const limiter = new IpRateLimiter(60_000, 1);
    const mockFetch: typeof fetch = async () =>
      new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [{ text: '{"bullets": ["Ý một về công nghệ mới.", "Ý hai về tác động người dùng."]}' }],
              },
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );

    const req1 = new Request("https://wave-api.example/api/ai/summarize", {
      method: "POST",
      headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.1" },
      body: JSON.stringify({ articleId: "art-1", title: "Tin công nghệ", description: "Mô tả bài báo." }),
    });
    const res1 = await handleRequest(req1, { GEMINI_API_KEY: "test-key" }, undefined, mockFetch, limiter);
    assert.equal(res1.status, 200);
    const body1 = (await res1.json()) as { bullets: string[]; aiGenerated: boolean };
    assert.equal(body1.aiGenerated, true);
    assert.equal(body1.bullets.length, 2);

    const req2 = new Request("https://wave-api.example/api/ai/summarize", {
      method: "POST",
      headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.1" },
      body: JSON.stringify({ articleId: "art-2", title: "Tin khác", description: "Mô tả khác." }),
    });
    const res2 = await handleRequest(req2, { GEMINI_API_KEY: "test-key" }, undefined, mockFetch, limiter);
    assert.equal(res2.status, 429);
  });

  it("serves /healthz without leaking secret values", async () => {
    const res = await handleRequest(new Request("https://wave-api.example/healthz"), { GEMINI_API_KEY: "secret-123" });
    assert.equal(res.status, 200);
    const text = await res.text();
    assert.ok(!text.includes("secret-123"));
    const body = JSON.parse(text) as { ok: boolean; geminiConfigured: boolean; whisperConfigured: boolean };
    assert.equal(body.ok, true);
    assert.equal(body.geminiConfigured, true);
    assert.equal(body.whisperConfigured, false);
  });
});

describe("SSRF guard & custom feed discovery", () => {
  it("blocks localhost, IP literals, private suffixes, and non-standard ports", () => {
    const blocked = [
      "http://localhost/rss",
      "http://127.0.0.1/feed",
      "http://169.254.169.254/latest/meta-data",
      "http://192.168.1.1/rss",
      "http://[::1]/feed",
      "https://intranet.local/rss",
      "https://tinhte.vn:8080/rss",
      "ftp://tinhte.vn/rss",
    ];
    for (const raw of blocked) {
      const parsed = normalizeUserUrl(raw);
      assert.equal(parsed ? isSafePublicUrl(parsed) : false, false, `Expected blocked: ${raw}`);
    }
    const ok = normalizeUserUrl("tinhte.vn");
    assert.ok(ok);
    assert.equal(isSafePublicUrl(ok), true);
    assert.equal(ok.toString(), "https://tinhte.vn/");
  });

  it("parses Atom 1.0 and JSON Feed 1.1 feeds cleanly", () => {
    const atom = `<?xml version="1.0" encoding="utf-8"?>
      <feed xmlns="http://www.w3.org/2005/Atom">
        <title>The Verge</title>
        <entry>
          <title>New mobile chip arrives</title>
          <link rel="alternate" href="https://theverge.com/2026/12/chip" />
          <updated>2026-12-10T10:00:00Z</updated>
          <summary>Faster efficiency and cooler thermals.</summary>
        </entry>
      </feed>`;
    const parsedAtom = parseFeedItems(atom, { sourceId: "verge", sourceName: "The Verge", topic: "cong-nghe", url: "https://theverge.com/rss" });
    assert.equal(parsedAtom.format, "atom");
    assert.equal(parsedAtom.feedTitle, "The Verge");
    assert.equal(parsedAtom.items.length, 1);
    assert.equal(parsedAtom.items[0].link, "https://theverge.com/2026/12/chip");

    const jsonFeed = JSON.stringify({
      version: "https://jsonfeed.org/version/1.1",
      title: "JSON Blog",
      items: [
        {
          id: "1",
          url: "https://jsonblog.example/post-1",
          title: "Hello JSON Feed",
          summary: "Clean JSON summary",
          image: "https://jsonblog.example/cover.jpg",
          date_published: "2026-12-10T09:00:00Z",
        },
      ],
    });
    const parsedJson = parseFeedItems(jsonFeed, { sourceId: "jb", sourceName: "JSON Blog", topic: "cong-nghe", url: "https://jsonblog.example/feed.json" });
    assert.equal(parsedJson.format, "json");
    assert.equal(parsedJson.items.length, 1);
    assert.equal(parsedJson.items[0].imageUrl, "https://jsonblog.example/cover.jpg");
  });

  it("discovers RSS feed via HTML <link rel='alternate'> and serves /api/news/discover", async () => {
    const html = `<html><head><title>Tinh Tế</title><link rel="alternate" type="application/rss+xml" href="/rss" /></head><body></body></html>`;
    const rss = `<rss version="2.0"><channel><title>Tinh Tế RSS</title><item><title>Bài công nghệ mới</title><link>https://tinhte.vn/thread/1</link><description>Mô tả</description></item></channel></rss>`;

    assert.deepEqual(extractAlternateFeedLinks(html, "https://tinhte.vn/"), ["https://tinhte.vn/rss"]);

    const mockFetch: typeof fetch = async (input) => {
      const url = String(input);
      if (url === "https://tinhte.vn/") return new Response(html, { status: 200, headers: { "Content-Type": "text/html" } });
      if (url === "https://tinhte.vn/rss") return new Response(rss, { status: 200, headers: { "Content-Type": "application/rss+xml" } });
      return new Response("Not Found", { status: 404 });
    };

    const found = await discoverFeed("tinhte.vn", mockFetch);
    assert.equal(found.feedUrl, "https://tinhte.vn/rss");
    assert.equal(found.title, "Tinh Tế RSS");
    assert.equal(found.format, "rss");

    const res = await handleRequest(
      new Request("https://wave-api.example/api/news/discover?url=tinhte.vn"),
      {},
      undefined,
      mockFetch,
    );
    assert.equal(res.status, 200);
    const body = (await res.json()) as { feedUrl: string; sampleCount: number };
    assert.equal(body.feedUrl, "https://tinhte.vn/rss");
    assert.equal(body.sampleCount, 1);

    const blockedRes = await handleRequest(
      new Request("https://wave-api.example/api/news/discover?url=http://127.0.0.1/rss"),
      {},
      undefined,
      mockFetch,
    );
    assert.equal(blockedRes.status, 400);
  });
});

describe("Whisper AI endpoint & segment normalization", () => {
  it("filters high no_speech_prob and hallucination phrases and applies chunk offset", () => {
    const segments = normalizeWhisperSegments(
      {
        segments: [
          { start: 1.0, end: 3.5, text: "Hello everyone", no_speech_prob: 0.05 },
          { start: 4.0, end: 5.0, text: "Thank you for watching!", no_speech_prob: 0.1 },
          { start: 8.0, end: 9.0, text: "Hẹn gặp lại các bạn trong những video tiếp theo.", no_speech_prob: 0.1 },
          { start: 5.5, end: 7.0, text: "silence noise", no_speech_prob: 0.9 },
        ],
      },
      45,
      "subtitle",
    );
    assert.equal(segments.length, 1);
    assert.equal(segments[0].startMs, 46_000);
    assert.equal(segments[0].endMs, 48_500);
    assert.equal(segments[0].text, "Hello everyone");

    // Do not resurrect top-level `text` when all returned `segments` were filtered out.
    const allFiltered = normalizeWhisperSegments(
      {
        text: "silence noise Thank you for watching!",
        segments: [
          { start: 0.0, end: 2.0, text: "silence noise", no_speech_prob: 0.95 },
          { start: 2.0, end: 4.0, text: "Thank you for watching!", no_speech_prob: 0.1 },
        ],
      },
      0,
      "lyrics",
    );
    assert.deepEqual(allFiltered, []);

    // Top-level `text` fallback still works when model omits `segments`.
    const textOnly = normalizeWhisperSegments(
      { text: "Real fallback speech", segments: [] },
      10,
      "subtitle",
    );
    assert.equal(textOnly.length, 1);
    assert.equal(textOnly[0].startMs, 10_000);
    assert.equal(textOnly[0].text, "Real fallback speech");
  });

  it("handles POST /api/ai/whisper with mocked Workers AI + Gemini translation and enforces rate/size limits", async () => {
    const whisperLimiter = new IpRateLimiter(60_000, 1);
    const mockAi: WhisperAiRunner = {
      async run(_model, _input) {
        return {
          transcription_info: { language: "en" },
          segments: [{ start: 0.5, end: 2.5, text: "Good morning", no_speech_prob: 0.02 }],
        };
      },
    };
    const mockFetch: typeof fetch = async () =>
      new Response(
        JSON.stringify({
          candidates: [
            {
              content: {
                parts: [{ text: '{"translations": [{"i": 0, "t": "Chào buổi sáng"}]}' }],
              },
            },
          ],
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );

    const form = new FormData();
    form.append("mediaId", "movie-charade");
    form.append("chunkIndex", "2");
    form.append("chunkOffsetSec", "90");
    form.append("mode", "subtitle");
    form.append("translateTo", "vi");
    form.append("audio", new Blob([new Uint8Array([1, 2, 3, 4, 5])], { type: "audio/mp4" }), "chunk.m4a");

    const res1 = await handleRequest(
      new Request("https://wave-api.example/api/ai/whisper", {
        method: "POST",
        headers: { "CF-Connecting-IP": "10.0.0.9" },
        body: form,
      }),
      { AI: mockAi, GEMINI_API_KEY: "test-key" },
      undefined,
      mockFetch,
      undefined,
      whisperLimiter,
    );
    assert.equal(res1.status, 200);
    const body1 = (await res1.json()) as {
      language: string;
      segments: Array<{ startMs: number; text: string; translatedText?: string }>;
    };
    assert.equal(body1.language, "en");
    assert.equal(body1.segments.length, 1);
    assert.equal(body1.segments[0].startMs, 90_500);
    assert.equal(body1.segments[0].translatedText, "Chào buổi sáng");

    // Second request hits per-IP rate limit
    const res2 = await handleRequest(
      new Request("https://wave-api.example/api/ai/whisper", {
        method: "POST",
        headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.9" },
        body: JSON.stringify({ mediaId: "movie-charade", chunkIndex: 3, audioBase64: "AQIDBA==" }),
      }),
      { AI: mockAi },
      undefined,
      mockFetch,
      undefined,
      whisperLimiter,
    );
    assert.equal(res2.status, 429);

    // Oversized audio rejected with 413
    const oversized = "A".repeat(Math.ceil((MAX_WHISPER_AUDIO_BYTES + 10_000) * 1.4));
    const resOversized = await handleRequest(
      new Request("https://wave-api.example/api/ai/whisper", {
        method: "POST",
        headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.10" },
        body: JSON.stringify({ mediaId: "movie-big", chunkIndex: 0, audioBase64: oversized }),
      }),
      { AI: mockAi },
      undefined,
      mockFetch,
      undefined,
      whisperLimiter,
    );
    assert.equal(resOversized.status, 413);
  });
});

describe("Shared SQLite Whisper lyrics store (/api/ai/lyrics)", () => {
  function createMockSql(): LyricsSqlStorage {
    const rows = new Map<string, Record<string, unknown>>();
    return {
      exec(query: string, ...bindings: unknown[]) {
        const q = query.trim().toUpperCase();
        if (q.startsWith("SELECT")) {
          const trackId = String(bindings[0] ?? "");
          const found = rows.get(trackId);
          let yielded = false;
          return {
            next() {
              if (!yielded && found) {
                yielded = true;
                return { done: false, value: found };
              }
              return { done: true };
            },
          };
        }
        if (q.startsWith("INSERT")) {
          const [trackId, lrc, language, createdAt] = bindings;
          const key = String(trackId);
          if (!rows.has(key)) {
            rows.set(key, { track_id: key, lrc, language, created_at: createdAt });
          }
        }
        return { next: () => ({ done: true }) };
      },
    };
  }

  it("validates canonical online track IDs and rejects local or non-Whisper payloads", () => {
    assert.equal(validateSharedTrackId("ytm:track:dQw4w9WgXcQ"), "ytm:track:dQw4w9WgXcQ");
    assert.equal(validateSharedTrackId("spotify:track:4cOdK2wGLETKBW3PvgPWqT"), "spotify:track:4cOdK2wGLETKBW3PvgPWqT");
    assert.equal(validateSharedTrackId("local:12345"), null);
    assert.equal(validateSharedTrackId("../etc/passwd"), null);
    assert.equal(validateSharedLrcPayload({ trackId: "ytm:track:dQw4w9WgXcQ", lrc: "[00:01.00] No marker" }), null);
    assert.ok(validateSharedLrcPayload({ trackId: "ytm:track:dQw4w9WgXcQ", lrc: "[by:Wave Whisper AI]\n[00:01.00] Hello" }));
  });

  it("stores, serves, and protects shared Whisper lyrics from overwrites", async () => {
    const sql = createMockSql();
    const limiter = new IpRateLimiter(60_000, 10);

    const miss = await handleRequest(
      new Request("https://wave-api.example/api/ai/lyrics?trackId=ytm:track:dQw4w9WgXcQ"),
      {},
      undefined,
      fetch,
      limiter,
      undefined,
      sql,
    );
    assert.equal(miss.status, 404);

    const post1 = await handleRequest(
      new Request("https://wave-api.example/api/ai/lyrics", {
        method: "POST",
        headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.2" },
        body: JSON.stringify({
          trackId: "ytm:track:dQw4w9WgXcQ",
          lrc: "[by:Wave Whisper AI]\n[00:01.00] First version",
          language: "en",
        }),
      }),
      {},
      undefined,
      fetch,
      limiter,
      undefined,
      sql,
    );
    assert.equal(post1.status, 200);
    assert.equal(((await post1.json()) as { stored: boolean }).stored, true);

    // Second POST must not overwrite existing cached lyrics
    const post2 = await handleRequest(
      new Request("https://wave-api.example/api/ai/lyrics", {
        method: "POST",
        headers: { "Content-Type": "application/json", "CF-Connecting-IP": "10.0.0.2" },
        body: JSON.stringify({
          trackId: "ytm:track:dQw4w9WgXcQ",
          lrc: "[by:Wave Whisper AI]\n[00:01.00] Vandalized overwrite",
          language: "en",
        }),
      }),
      {},
      undefined,
      fetch,
      limiter,
      undefined,
      sql,
    );
    assert.equal(post2.status, 200);
    assert.equal(((await post2.json()) as { stored: boolean }).stored, false);

    const hit = await handleRequest(
      new Request("https://wave-api.example/api/ai/lyrics?trackId=ytm:track:dQw4w9WgXcQ"),
      {},
      undefined,
      fetch,
      limiter,
      undefined,
      sql,
    );
    assert.equal(hit.status, 200);
    const body = (await hit.json()) as { found: boolean; lrc: string; language: string };
    assert.equal(body.found, true);
    assert.match(body.lrc, /First version/);
    assert.equal(body.language, "en");

    const bad = await handleRequest(
      new Request("https://wave-api.example/api/ai/lyrics?trackId=local:track1"),
      {},
      undefined,
      fetch,
      limiter,
      undefined,
      sql,
    );
    assert.equal(bad.status, 400);
  });
});
