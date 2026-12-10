export type NewsTopicId = "thoi-su" | "cong-nghe" | "giai-tri" | "the-thao" | "kinh-doanh" | "khoa-hoc";
export type NewsSourceId = "vnexpress" | "tuoitre" | "thanhnien" | "dantri";

export interface RssFeedSpec {
  sourceId: NewsSourceId;
  sourceName: string;
  topic: NewsTopicId;
  url: string;
}

/**
 * Official public RSS endpoints from major Vietnamese newsrooms (no scraping).
 */
export const OFFICIAL_RSS_FEEDS: readonly RssFeedSpec[] = [
  // VnExpress
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "thoi-su", url: "https://vnexpress.net/rss/thoi-su.rss" },
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "cong-nghe", url: "https://vnexpress.net/rss/so-hoa.rss" },
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "giai-tri", url: "https://vnexpress.net/rss/giai-tri.rss" },
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "the-thao", url: "https://vnexpress.net/rss/the-thao.rss" },
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "kinh-doanh", url: "https://vnexpress.net/rss/kinh-doanh.rss" },
  { sourceId: "vnexpress", sourceName: "VnExpress", topic: "khoa-hoc", url: "https://vnexpress.net/rss/khoa-hoc.rss" },
  // Tuoi Tre
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "thoi-su", url: "https://tuoitre.vn/rss/thoi-su.rss" },
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "cong-nghe", url: "https://tuoitre.vn/rss/nhip-song-so.rss" },
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "giai-tri", url: "https://tuoitre.vn/rss/giai-tri.rss" },
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "the-thao", url: "https://tuoitre.vn/rss/the-thao.rss" },
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "kinh-doanh", url: "https://tuoitre.vn/rss/kinh-doanh.rss" },
  { sourceId: "tuoitre", sourceName: "Tuổi Trẻ", topic: "khoa-hoc", url: "https://tuoitre.vn/rss/khoa-hoc.rss" },
  // Thanh Nien
  { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "thoi-su", url: "https://thanhnien.vn/rss/thoi-su.rss" },
  { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "cong-nghe", url: "https://thanhnien.vn/rss/cong-nghe.rss" },
  { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "giai-tri", url: "https://thanhnien.vn/rss/giai-tri.rss" },
  { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "the-thao", url: "https://thanhnien.vn/rss/the-thao.rss" },
  { sourceId: "thanhnien", sourceName: "Thanh Niên", topic: "kinh-doanh", url: "https://thanhnien.vn/rss/kinh-te.rss" },
  // Dan Tri
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "thoi-su", url: "https://dantri.com.vn/rss/su-kien.rss" },
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "cong-nghe", url: "https://dantri.com.vn/rss/cong-nghe.rss" },
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "giai-tri", url: "https://dantri.com.vn/rss/giai-tri.rss" },
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "the-thao", url: "https://dantri.com.vn/rss/the-thao.rss" },
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "kinh-doanh", url: "https://dantri.com.vn/rss/kinh-doanh.rss" },
  { sourceId: "dantri", sourceName: "Dân Trí", topic: "khoa-hoc", url: "https://dantri.com.vn/rss/khoa-hoc.rss" },
];
