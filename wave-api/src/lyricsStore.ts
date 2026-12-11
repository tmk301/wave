export const MAX_SHARED_LRC_BYTES = 32_768;
export const SHARED_TRACK_ID_RE = /^(ytm:track:[A-Za-z0-9_-]{6,24}|spotify:track:[A-Za-z0-9]{15,32})$/;
const LRC_TIMESTAMP_RE = /\[\d{2}:\d{2}\.\d{2,3}\]\s*\S+/;
const CONTROL_CHARS_RE = /[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/g;

export interface LyricsSqlCursor {
  next(): { done?: boolean; value?: Record<string, unknown> };
}

export interface LyricsSqlStorage {
  exec(query: string, ...bindings: unknown[]): LyricsSqlCursor;
}

export interface SharedLyricsEntry {
  trackId: string;
  lrc: string;
  language: string;
  createdAt: string;
}

export function validateSharedTrackId(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const trimmed = raw.trim();
  return SHARED_TRACK_ID_RE.test(trimmed) ? trimmed : null;
}

export function validateSharedLrcPayload(
  raw: unknown,
): { trackId: string; lrc: string; language: string } | null {
  if (!raw || typeof raw !== "object") return null;
  const obj = raw as Record<string, unknown>;
  const trackId = validateSharedTrackId(obj.trackId);
  if (!trackId) return null;
  if (typeof obj.lrc !== "string") return null;
  const lrc = obj.lrc.replace(CONTROL_CHARS_RE, "").trim();
  if (lrc.length < 16 || lrc.length > MAX_SHARED_LRC_BYTES) return null;
  if (!lrc.toLowerCase().includes("[by:wave whisper ai]")) return null;
  if (!LRC_TIMESTAMP_RE.test(lrc)) return null;
  const language =
    typeof obj.language === "string"
      ? obj.language.trim().toLowerCase().replace(/[^a-z-]/g, "").slice(0, 12)
      : "";
  return { trackId, lrc, language };
}

export function ensureLyricsSchema(sql: LyricsSqlStorage): void {
  sql.exec(
    "CREATE TABLE IF NOT EXISTS whisper_lyrics (track_id TEXT PRIMARY KEY, lrc TEXT NOT NULL, language TEXT NOT NULL DEFAULT '', created_at TEXT NOT NULL)",
  );
}

export function getStoredLyrics(sql: LyricsSqlStorage, trackId: string): SharedLyricsEntry | null {
  ensureLyricsSchema(sql);
  const cursor = sql.exec(
    "SELECT track_id, lrc, language, created_at FROM whisper_lyrics WHERE track_id = ? LIMIT 1",
    trackId,
  );
  const step = cursor.next();
  if (step.done || !step.value) return null;
  const row = step.value;
  if (typeof row.track_id !== "string" || typeof row.lrc !== "string") return null;
  return {
    trackId: row.track_id,
    lrc: row.lrc,
    language: typeof row.language === "string" ? row.language : "",
    createdAt: typeof row.created_at === "string" ? row.created_at : "",
  };
}

export function saveStoredLyrics(
  sql: LyricsSqlStorage,
  entry: { trackId: string; lrc: string; language: string },
): boolean {
  ensureLyricsSchema(sql);
  const existing = getStoredLyrics(sql, entry.trackId);
  if (existing) return false;
  sql.exec(
    "INSERT OR IGNORE INTO whisper_lyrics (track_id, lrc, language, created_at) VALUES (?, ?, ?, ?)",
    entry.trackId,
    entry.lrc,
    entry.language,
    new Date().toISOString(),
  );
  return true;
}
