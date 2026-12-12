import { GeminiProxyError } from "./summarize.ts";

export const MAX_WHISPER_AUDIO_BYTES = 3_500_000;
export const WHISPER_MODEL = "@cf/openai/whisper-large-v3-turbo";

export type WhisperMode = "subtitle" | "lyrics";

export interface WhisperSegment {
  startMs: number;
  endMs: number;
  text: string;
  translatedText?: string;
}

export interface WhisperResponse {
  mediaId: string;
  chunkIndex: number;
  language: string;
  mode: WhisperMode;
  segments: WhisperSegment[];
  aiGenerated: true;
  model: string;
  cached: boolean;
  updatedAt: string;
}

export interface ParsedWhisperRequest {
  mediaId: string;
  chunkIndex: number;
  chunkOffsetSec: number;
  mode: WhisperMode;
  language?: string;
  translateTo?: string;
  audioBase64: string;
  audioBytes: number;
}

export interface WhisperAiRunner {
  run(model: string, input: Record<string, unknown>): Promise<unknown>;
}

interface RawWhisperOutput {
  text?: string;
  transcription_info?: {
    language?: string;
    duration?: number;
  };
  segments?: Array<{
    start?: number;
    end?: number;
    text?: string;
    no_speech_prob?: number;
  }>;
}

export class WhisperProxyError extends Error {
  public readonly status: number;

  constructor(message: string, status = 502) {
    super(message);
    this.status = status;
  }
}

const HALLUCINATION_PATTERNS = [
  /^thank you for watching\.?!*$/i,
  /^thanks for watching\.?!*$/i,
  /^please subscribe\.?!*$/i,
  /^subtitles by\b/i,
  /^amara\.org\b/i,
  /^cảm ơn (các bạn )?đã (xem|theo dõi|lắng nghe)/i,
  /^hãy đăng ký kênh/i,
  /^hẹn gặp lại các bạn trong (những|các) video/i,
];

export function bytesToBase64(bytes: Uint8Array): string {
  const chunkSize = 0x8000;
  let binary = "";
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const slice = bytes.subarray(i, Math.min(i + chunkSize, bytes.length));
    binary += String.fromCharCode(...slice);
  }
  return btoa(binary);
}

function sanitizeId(raw: string | null | undefined): string {
  const cleaned = (raw ?? "").trim().replace(/[^a-zA-Z0-9._:-]/g, "_").slice(0, 128);
  return cleaned;
}

function sanitizeLang(raw: string | null | undefined): string | undefined {
  const cleaned = (raw ?? "").trim().toLowerCase().replace(/[^a-z-]/g, "").slice(0, 12);
  return cleaned || undefined;
}

export async function parseWhisperRequest(request: Request): Promise<ParsedWhisperRequest> {
  const contentType = (request.headers.get("Content-Type") ?? "").toLowerCase();

  if (contentType.includes("multipart/form-data")) {
    let form: FormData;
    try {
      form = await request.formData();
    } catch {
      throw new WhisperProxyError("Invalid multipart form payload", 400);
    }

    const mediaId = sanitizeId(typeof form.get("mediaId") === "string" ? (form.get("mediaId") as string) : "");
    const chunkIndex = Math.max(0, Number.parseInt(String(form.get("chunkIndex") ?? "0"), 10) || 0);
    const chunkOffsetSec = Math.max(0, Number.parseFloat(String(form.get("chunkOffsetSec") ?? "0")) || 0);
    const rawMode = String(form.get("mode") ?? "subtitle").toLowerCase();
    const mode: WhisperMode = rawMode === "lyrics" ? "lyrics" : "subtitle";
    const language = sanitizeLang(typeof form.get("language") === "string" ? (form.get("language") as string) : undefined);
    const translateTo = sanitizeLang(
      typeof form.get("translateTo") === "string" ? (form.get("translateTo") as string) : undefined,
    );

    const audioEntry = form.get("audio");
    if (!mediaId || !audioEntry || typeof audioEntry === "string") {
      throw new WhisperProxyError("Missing required fields: mediaId and audio file", 400);
    }

    const bytes = new Uint8Array(await audioEntry.arrayBuffer());
    if (bytes.byteLength === 0) {
      throw new WhisperProxyError("Audio payload is empty", 400);
    }
    if (bytes.byteLength > MAX_WHISPER_AUDIO_BYTES) {
      throw new WhisperProxyError("Audio chunk exceeds 3.5 MB limit", 413);
    }

    return {
      mediaId,
      chunkIndex,
      chunkOffsetSec,
      mode,
      language,
      translateTo,
      audioBase64: bytesToBase64(bytes),
      audioBytes: bytes.byteLength,
    };
  }

  // Fallback JSON body ({ mediaId, chunkIndex, chunkOffsetSec, mode, language, translateTo, audioBase64 })
  const maxJsonBytes = Math.ceil(MAX_WHISPER_AUDIO_BYTES * 1.45) + 4096;
  const contentLength = Number.parseInt(request.headers.get("Content-Length") ?? "0", 10);
  if (Number.isFinite(contentLength) && contentLength > maxJsonBytes) {
    throw new WhisperProxyError("Audio chunk exceeds 3.5 MB limit", 413);
  }

  let parsed: Record<string, unknown>;
  try {
    const rawText = await request.text();
    if (rawText.length > maxJsonBytes) {
      throw new WhisperProxyError("Audio chunk exceeds 3.5 MB limit", 413);
    }
    parsed = JSON.parse(rawText) as Record<string, unknown>;
  } catch (err) {
    if (err instanceof WhisperProxyError) throw err;
    throw new WhisperProxyError("Invalid JSON body", 400);
  }

  const mediaId = sanitizeId(typeof parsed.mediaId === "string" ? parsed.mediaId : "");
  const audioBase64 = typeof parsed.audioBase64 === "string" ? parsed.audioBase64.trim() : "";
  if (!mediaId || !audioBase64) {
    throw new WhisperProxyError("Missing required fields: mediaId and audioBase64", 400);
  }

  const estimatedBytes = Math.floor((audioBase64.length * 3) / 4);
  if (estimatedBytes > MAX_WHISPER_AUDIO_BYTES) {
    throw new WhisperProxyError("Audio chunk exceeds 3.5 MB limit", 413);
  }

  const chunkIndex = Math.max(0, Number.parseInt(String(parsed.chunkIndex ?? "0"), 10) || 0);
  const chunkOffsetSec = Math.max(0, Number.parseFloat(String(parsed.chunkOffsetSec ?? "0")) || 0);
  const mode: WhisperMode = String(parsed.mode ?? "subtitle").toLowerCase() === "lyrics" ? "lyrics" : "subtitle";
  const language = sanitizeLang(typeof parsed.language === "string" ? parsed.language : undefined);
  const translateTo = sanitizeLang(typeof parsed.translateTo === "string" ? parsed.translateTo : undefined);

  return {
    mediaId,
    chunkIndex,
    chunkOffsetSec,
    mode,
    language,
    translateTo,
    audioBase64,
    audioBytes: estimatedBytes,
  };
}

export function normalizeWhisperSegments(
  rawOutput: RawWhisperOutput,
  chunkOffsetSec: number,
  mode: WhisperMode,
): WhisperSegment[] {
  const offsetMs = Math.round(chunkOffsetSec * 1000);
  const noSpeechThreshold = mode === "lyrics" ? 0.85 : 0.72;
  const rawSegments = Array.isArray(rawOutput.segments) ? rawOutput.segments : [];
  const results: WhisperSegment[] = [];

  for (const seg of rawSegments) {
    if (typeof seg.no_speech_prob === "number" && seg.no_speech_prob > noSpeechThreshold) continue;
    const text = (seg.text ?? "").replace(/\s+/g, " ").trim();
    if (!text) continue;
    if (HALLUCINATION_PATTERNS.some((re) => re.test(text))) continue;

    // Avoid consecutive exact duplicates from Whisper decoding loops
    const prev = results[results.length - 1];
    if (prev && prev.text.toLowerCase() === text.toLowerCase() && mode === "subtitle") {
      continue;
    }

    const startMs = Math.max(0, offsetMs + Math.round((seg.start ?? 0) * 1000));
    const rawEndMs = offsetMs + Math.round((seg.end ?? (seg.start ?? 0) + 2) * 1000);
    const endMs = Math.max(startMs + 400, rawEndMs);
    results.push({ startMs, endMs, text });
  }

  // Fallback if model returned only top-level `text` without `segments`
  if (rawSegments.length === 0 && typeof rawOutput.text === "string" && rawOutput.text.trim().length > 0) {
    const cleaned = rawOutput.text.replace(/\s+/g, " ").trim();
    if (!HALLUCINATION_PATTERNS.some((re) => re.test(cleaned))) {
      results.push({
        startMs: offsetMs,
        endMs: offsetMs + 4000,
        text: cleaned,
      });
    }
  }

  return results;
}

export async function runWhisperTranscription(opts: {
  ai: WhisperAiRunner;
  request: ParsedWhisperRequest;
}): Promise<{ language: string; segments: WhisperSegment[] }> {
  const input: Record<string, unknown> = {
    audio: opts.request.audioBase64,
    task: "transcribe",
    vad_filter: opts.request.mode === "subtitle",
    condition_on_previous_text: false,
    no_speech_threshold: opts.request.mode === "lyrics" ? 0.75 : 0.6,
  };
  if (opts.request.language) {
    input.language = opts.request.language;
  }

  try {
    const raw = (await opts.ai.run(WHISPER_MODEL, input)) as RawWhisperOutput;
    const detectedLang = (raw.transcription_info?.language ?? opts.request.language ?? "unknown").toLowerCase();
    const segments = normalizeWhisperSegments(raw, opts.request.chunkOffsetSec, opts.request.mode);
    return { language: detectedLang, segments };
  } catch (err) {
    const detail = err instanceof Error ? err.message : "unknown error";
    throw new WhisperProxyError(`Whisper transcription failed: ${detail}`, 502);
  }
}

export interface TranslateSegmentsRequest {
  segments: Array<{ i: number; text: string }>;
  sourceLang?: string;
  targetLang: string;
}

export function parseTranslateSegmentsBody(raw: unknown): TranslateSegmentsRequest | null {
  if (!raw || typeof raw !== "object") return null;
  const obj = raw as Record<string, unknown>;
  const targetLang = typeof obj.targetLang === "string" ? obj.targetLang.trim().slice(0, 16) : "";
  if (!targetLang || !Array.isArray(obj.segments)) return null;
  const segments = obj.segments
    .map((item) => {
      if (!item || typeof item !== "object") return null;
      const rec = item as Record<string, unknown>;
      const i = typeof rec.i === "number" ? rec.i : -1;
      const text = typeof rec.text === "string" ? rec.text.trim().slice(0, 400) : "";
      return i >= 0 && text ? { i, text } : null;
    })
    .filter((x): x is { i: number; text: string } => x !== null)
    .slice(0, 80);
  if (segments.length === 0) return null;
  const sourceLang = typeof obj.sourceLang === "string" ? obj.sourceLang.trim().slice(0, 16) : undefined;
  return { segments, sourceLang, targetLang };
}

interface GeminiCandidateResponse {
  candidates?: Array<{
    content?: {
      parts?: Array<{ text?: string }>;
    };
  }>;
}

export async function translateSegmentsWithGemini(opts: {
  request: TranslateSegmentsRequest;
  apiKey: string;
  model?: string;
  fetcher?: typeof fetch;
}): Promise<Record<number, string>> {
  const fetcher = opts.fetcher ?? fetch;
  const models = [opts.model?.trim() || "gemini-flash-lite-latest", "gemini-2.5-flash-lite"].filter(
    (m, i, arr) => m.length > 0 && arr.indexOf(m) === i,
  );
  const targetName = opts.request.targetLang.toLowerCase().startsWith("vi") ? "natural Vietnamese" : opts.request.targetLang;

  const prompt = [
    `Translate each subtitle line below into ${targetName}.`,
    "Rules:",
    "- Keep each translation concise and natural for on-screen subtitles.",
    "- Preserve the exact index `i` for every item.",
    '- Return strictly JSON: {"translations": [{"i": 0, "t": "..."}]}.',
    "",
    JSON.stringify(opts.request.segments),
  ].join("\n");

  let lastStatus = 502;
  for (const model of models) {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(opts.apiKey)}`;
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 16_000);
    const generationConfig: Record<string, unknown> = {
      temperature: 0.15,
      maxOutputTokens: 2048,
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
      const jsonMatch = text.match(/\{[\s\S]*\}/);
      if (!jsonMatch) continue;

      const parsed = JSON.parse(jsonMatch[0]) as { translations?: Array<{ i?: unknown; t?: unknown }> };
      const map: Record<number, string> = {};
      if (Array.isArray(parsed.translations)) {
        for (const row of parsed.translations) {
          if (typeof row.i === "number" && typeof row.t === "string" && row.t.trim()) {
            map[row.i] = row.t.trim();
          }
        }
      }
      if (Object.keys(map).length > 0) return map;
    } catch {
      lastStatus = 504;
    } finally {
      clearTimeout(timer);
    }
  }

  throw new GeminiProxyError(`Subtitle translation failed (${lastStatus})`, lastStatus);
}
