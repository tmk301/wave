export class SsrfGuardError extends Error {
  public readonly status: number;

  constructor(message: string, status = 400) {
    super(message);
    this.status = status;
  }
}

const MAX_REDIRECTS = 3;
const DEFAULT_MAX_BYTES = 1_500_000;
const DEFAULT_TIMEOUT_MS = 5_000;

export function normalizeUserUrl(raw: string): URL | null {
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > 2048) return null;
  const candidate = /^https?:\/\//i.test(trimmed) ? trimmed : `https://${trimmed}`;
  try {
    const parsed = new URL(candidate);
    if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return null;
    return parsed;
  } catch {
    return null;
  }
}

export function isSafePublicUrl(url: URL): boolean {
  if (url.protocol !== "http:" && url.protocol !== "https:") return false;
  if (url.username || url.password) return false;
  if (url.port && url.port !== "80" && url.port !== "443") return false;

  const host = url.hostname.toLowerCase().replace(/\.$/, "");
  if (!host || !host.includes(".")) return false;
  if (host.includes(":") || host.startsWith("[") || host.endsWith("]")) return false;

  // Reject any numeric IPv4 literal (including decimal/hex/octal obfuscations)
  if (/^\d+(\.\d+)*$/.test(host) || /^0x[0-9a-f]+$/i.test(host)) return false;

  const blockedSuffixes = [".local", ".localhost", ".internal", ".lan", ".home.arpa", ".corp", ".intranet"];
  if (host === "localhost" || blockedSuffixes.some((suffix) => host.endsWith(suffix))) {
    return false;
  }

  return true;
}

export function assertSafePublicUrl(raw: string): URL {
  const url = normalizeUserUrl(raw);
  if (!url || !isSafePublicUrl(url)) {
    throw new SsrfGuardError("Invalid or disallowed URL", 400);
  }
  return url;
}

export interface SafeFetchResult {
  url: string;
  contentType: string;
  text: string;
}

export async function safeFetchText(
  rawUrl: string,
  opts?: {
    fetcher?: typeof fetch;
    timeoutMs?: number;
    maxBytes?: number;
    truncateOnOverflow?: boolean;
    accept?: string;
  },
): Promise<SafeFetchResult> {
  const fetcher = opts?.fetcher ?? fetch;
  const timeoutMs = opts?.timeoutMs ?? DEFAULT_TIMEOUT_MS;
  const maxBytes = opts?.maxBytes ?? DEFAULT_MAX_BYTES;
  const truncateOnOverflow = opts?.truncateOnOverflow ?? false;
  const accept = opts?.accept ?? "application/rss+xml, application/atom+xml, application/feed+json, application/xml, text/xml, text/html;q=0.8";

  let currentUrl = assertSafePublicUrl(rawUrl);

  for (let hop = 0; hop <= MAX_REDIRECTS; hop++) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const response = await fetcher(currentUrl.toString(), {
        method: "GET",
        redirect: "manual",
        headers: {
          "User-Agent": "WaveApp/1.2 (+https://github.com/tmk301/wave)",
          Accept: accept,
        },
        signal: controller.signal,
      });

      if (response.status >= 300 && response.status < 400) {
        const location = response.headers.get("Location");
        if (!location || hop === MAX_REDIRECTS) {
          throw new SsrfGuardError("Too many redirects", 502);
        }
        const nextUrl = new URL(location, currentUrl);
        if (!isSafePublicUrl(nextUrl)) {
          throw new SsrfGuardError("Redirect to disallowed URL", 400);
        }
        currentUrl = nextUrl;
        continue;
      }

      if (!response.ok) {
        throw new SsrfGuardError(`Upstream returned HTTP ${response.status}`, 502);
      }

      const contentType = response.headers.get("Content-Type") ?? "";
      const declaredLength = Number.parseInt(response.headers.get("Content-Length") ?? "0", 10);
      if (!truncateOnOverflow && Number.isFinite(declaredLength) && declaredLength > maxBytes) {
        throw new SsrfGuardError("Feed response exceeds size limit", 413);
      }

      let bytes: Uint8Array;
      if (truncateOnOverflow && response.body) {
        const reader = response.body.getReader();
        const chunks: Uint8Array[] = [];
        let total = 0;
        try {
          while (total < maxBytes) {
            const { done, value } = await reader.read();
            if (done || !value) break;
            const remaining = maxBytes - total;
            if (value.byteLength > remaining) {
              chunks.push(value.subarray(0, remaining));
              total += remaining;
              break;
            }
            chunks.push(value);
            total += value.byteLength;
          }
        } finally {
          await reader.cancel().catch(() => {});
        }
        bytes = new Uint8Array(total);
        let offset = 0;
        for (const chunk of chunks) {
          bytes.set(chunk, offset);
          offset += chunk.byteLength;
        }
      } else {
        const buf = await response.arrayBuffer();
        if (buf.byteLength > maxBytes) {
          if (truncateOnOverflow) {
            bytes = new Uint8Array(buf, 0, maxBytes);
          } else {
            throw new SsrfGuardError("Feed response exceeds size limit", 413);
          }
        } else {
          bytes = new Uint8Array(buf);
        }
      }

      const text = new TextDecoder("utf-8", { fatal: false }).decode(bytes);
      return {
        url: currentUrl.toString(),
        contentType,
        text,
      };
    } catch (err) {
      if (err instanceof SsrfGuardError) throw err;
      throw new SsrfGuardError("Failed to reach source URL", 502);
    } finally {
      clearTimeout(timer);
    }
  }

  throw new SsrfGuardError("Too many redirects", 502);
}
