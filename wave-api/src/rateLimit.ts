/**
 * Sliding-window in-memory rate limiter per client IP.
 * Bounds map size to prevent unbounded memory usage under bursty traffic.
 */
export class IpRateLimiter {
  private readonly hits = new Map<string, number[]>();
  private readonly windowMs: number;
  private readonly maxRequests: number;
  private readonly maxTrackedIps: number;

  constructor(windowMs: number, maxRequests: number, maxTrackedIps = 5000) {
    this.windowMs = windowMs;
    this.maxRequests = maxRequests;
    this.maxTrackedIps = maxTrackedIps;
  }

  check(ip: string, now = Date.now()): { allowed: boolean; retryAfterSec: number } {
    const key = ip.trim() || "unknown";
    const cutoff = now - this.windowMs;
    const recent = (this.hits.get(key) ?? []).filter((ts) => ts > cutoff);

    if (recent.length >= this.maxRequests) {
      const oldest = recent[0] ?? now;
      const retryAfterSec = Math.max(1, Math.ceil((oldest + this.windowMs - now) / 1000));
      this.hits.set(key, recent);
      return { allowed: false, retryAfterSec };
    }

    recent.push(now);
    this.hits.set(key, recent);

    if (this.hits.size > this.maxTrackedIps) {
      for (const [candidate, timestamps] of this.hits) {
        const active = timestamps.filter((ts) => ts > cutoff);
        if (active.length === 0) this.hits.delete(candidate);
        if (this.hits.size <= this.maxTrackedIps) break;
      }
      if (this.hits.size > this.maxTrackedIps) {
        const firstKey = this.hits.keys().next().value;
        if (firstKey !== undefined) this.hits.delete(firstKey);
      }
    }

    return { allowed: true, retryAfterSec: 0 };
  }
}
