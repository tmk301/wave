import assert from "node:assert/strict";
import { describe, it } from "node:test";
import { handleRequest } from "./index.ts";
import { fetchEnrichedMovies } from "./movies.ts";
import { parseRssItems } from "./news.ts";
import { IpRateLimiter } from "./rateLimit.ts";
import { extractBulletsFromModelText, parseSummarizeBody } from "./summarize.ts";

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
    const body = JSON.parse(text) as { ok: boolean; geminiConfigured: boolean };
    assert.equal(body.ok, true);
    assert.equal(body.geminiConfigured, true);
  });
});
