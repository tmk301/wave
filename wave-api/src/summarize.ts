export interface SummarizeRequest {
  articleId: string;
  title: string;
  description: string;
  lang?: string;
}

export interface SummarizeResponse {
  articleId: string;
  bullets: string[];
  aiGenerated: true;
  model: string;
  cached: boolean;
  updatedAt: string;
}

const MAX_TITLE_LEN = 300;
const MAX_DESC_LEN = 2500;

export function parseSummarizeBody(raw: unknown): SummarizeRequest | null {
  if (!raw || typeof raw !== "object") return null;
  const obj = raw as Record<string, unknown>;
  const articleId = typeof obj.articleId === "string" ? obj.articleId.trim().slice(0, 128) : "";
  const title = typeof obj.title === "string" ? obj.title.trim().slice(0, MAX_TITLE_LEN) : "";
  const description = typeof obj.description === "string" ? obj.description.trim().slice(0, MAX_DESC_LEN) : "";
  const lang = typeof obj.lang === "string" ? obj.lang.trim().slice(0, 16) : "vi";
  if (!articleId || (!title && !description)) return null;
  return { articleId, title, description, lang: lang || "vi" };
}

export function extractBulletsFromModelText(text: string): string[] {
  const cleaned = text.trim();
  if (!cleaned) return [];

  // Try structured JSON first if the model returned {"bullets":[...]} or [...]
  const jsonMatch = cleaned.match(/\{[\s\S]*\}|\[[\s\S]*\]/);
  if (jsonMatch) {
    try {
      const parsed = JSON.parse(jsonMatch[0]) as unknown;
      const arr = Array.isArray(parsed)
        ? parsed
        : parsed && typeof parsed === "object" && Array.isArray((parsed as { bullets?: unknown }).bullets)
          ? (parsed as { bullets: unknown[] }).bullets
          : null;
      if (arr) {
        const normalized = arr
          .filter((item): item is string => typeof item === "string")
          .map((s) => s.replace(/^[-•*0-9.)\s]+/, "").trim())
          .filter((s) => s.length >= 6)
          .slice(0, 3);
        if (normalized.length >= 2) return normalized;
      }
    } catch {
      // Fall through to plain line parsing.
    }
  }

  return cleaned
    .split(/\r?\n/)
    .map((line) => line.replace(/^[-•*0-9.)\s]+/, "").trim())
    .filter((line) => line.length >= 6)
    .slice(0, 3);
}

interface GeminiCandidateResponse {
  candidates?: Array<{
    content?: {
      parts?: Array<{ text?: string }>;
    };
  }>;
}

export async function summarizeWithGemini(opts: {
  request: SummarizeRequest;
  apiKey: string;
  model?: string;
  fetcher?: typeof fetch;
}): Promise<SummarizeResponse> {
  const fetcher = opts.fetcher ?? fetch;
  const models = [
    opts.model?.trim() || "gemini-flash-lite-latest",
    "gemini-3.1-flash-lite",
    "gemini-2.5-flash-lite",
  ].filter(
    (m, i, arr) => m.length > 0 && arr.indexOf(m) === i,
  );
  const langLabel = opts.request.lang?.toLowerCase().startsWith("en") ? "English" : "Vietnamese";

  const prompt = [
    `Summarize the following news headline and intro into 2 to 3 concise, neutral bullet points in ${langLabel}.`,
    "Rules:",
    "- Use ONLY facts stated in the input; never invent details.",
    "- Keep each bullet under 28 words.",
    '- Return strictly JSON: {"bullets": ["...", "..."]}.',
    "",
    `Title: ${opts.request.title}`,
    `Intro: ${opts.request.description}`,
  ].join("\n");

  let lastStatus = 502;
  for (const model of models) {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(opts.apiKey)}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 18_000);
    const generationConfig: Record<string, unknown> = {
      temperature: 0.2,
      maxOutputTokens: 512,
      responseMimeType: "application/json",
    };
    if (!model.startsWith("gemini-2.")) {
      generationConfig.thinkingConfig = { thinkingLevel: "MINIMAL" };
    }
    try {
      const res = await fetcher(endpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: prompt }] }],
          generationConfig,
        }),
        signal: controller.signal,
      });
      lastStatus = res.status;
      if (!res.ok) continue;

      const data = (await res.json()) as GeminiCandidateResponse;
      const text = data.candidates?.[0]?.content?.parts?.map((p) => p.text ?? "").join("\n") ?? "";
      const bullets = extractBulletsFromModelText(text);
      if (bullets.length > 0) {
        return {
          articleId: opts.request.articleId,
          bullets,
          aiGenerated: true,
          model,
          cached: false,
          updatedAt: new Date().toISOString(),
        };
      }
    } catch {
      lastStatus = 504;
    } finally {
      clearTimeout(timer);
    }
  }

  throw new GeminiProxyError(`Upstream Gemini request failed (${lastStatus})`, lastStatus);
}

export class GeminiProxyError extends Error {
  public readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}
