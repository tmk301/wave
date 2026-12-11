import { OPEN_MOVIES_CATALOG, type OpenMovieSeed } from "./moviesCatalog.ts";

export interface MovieApiItem extends OpenMovieSeed {
  rating?: number;
  tmdbAttributed: boolean;
}

export interface MoviesResponse {
  movies: MovieApiItem[];
  updatedAt: string;
  tmdbEnriched: boolean;
}

interface TmdbMovieDetail {
  title?: string;
  original_title?: string;
  overview?: string;
  poster_path?: string | null;
  backdrop_path?: string | null;
  vote_average?: number;
  runtime?: number;
}

const TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p";

export async function fetchEnrichedMovies(
  opts: {
    lang: string;
    tmdbApiKey?: string;
    tmdbReadToken?: string;
    fetcher?: typeof fetch;
  },
): Promise<MoviesResponse> {
  const fetcher = opts.fetcher ?? fetch;
  const hasTmdb = Boolean(opts.tmdbReadToken?.trim() || opts.tmdbApiKey?.trim());
  const tmdbLang = opts.lang.toLowerCase().startsWith("en") ? "en-US" : "vi-VN";

  if (!hasTmdb) {
    return {
      movies: OPEN_MOVIES_CATALOG.map((item) => ({ ...item, tmdbAttributed: false })),
      updatedAt: new Date().toISOString(),
      tmdbEnriched: false,
    };
  }

  let anyEnriched = false;
  const movies = await Promise.all(
    OPEN_MOVIES_CATALOG.map(async (seed): Promise<MovieApiItem> => {
      if (!seed.tmdbId) return { ...seed, tmdbAttributed: false };
      try {
        const detail = await fetchTmdbDetail(seed.tmdbId, tmdbLang, opts.tmdbApiKey, opts.tmdbReadToken, fetcher);
        if (!detail) return { ...seed, tmdbAttributed: false };
        if (detail.original_title?.trim()) {
          const norm = (s: string) => s.toLowerCase().replace(/[^a-z0-9]+/g, "");
          const got = norm(detail.original_title);
          const expected = norm(seed.originalTitle);
          if (got && expected && !got.includes(expected) && !expected.includes(got)) {
            return { ...seed, tmdbAttributed: false };
          }
        }
        anyEnriched = true;
        const posterUrl = detail.poster_path ? `${TMDB_IMAGE_BASE}/w500${detail.poster_path}` : seed.posterUrl;
        const backdropUrl = detail.backdrop_path ? `${TMDB_IMAGE_BASE}/w780${detail.backdrop_path}` : seed.backdropUrl;
        const synopsis = detail.overview?.trim() ? detail.overview.trim() : seed.synopsis;
        const title = detail.title?.trim() ? detail.title.trim() : seed.title;
        // The seed duration is measured from the file we stream; TMDB rounds to whole minutes and can
        // describe another cut (Big Buck Bunny: TMDB 8 min, our file 9:56).
        const durationSec = seed.durationSec > 0
          ? seed.durationSec
          : detail.runtime && detail.runtime > 0 ? detail.runtime * 60 : seed.durationSec;
        return {
          ...seed,
          title,
          synopsis,
          posterUrl,
          backdropUrl,
          durationSec,
          rating: typeof detail.vote_average === "number" && detail.vote_average > 0
            ? Math.round(detail.vote_average * 10) / 10
            : undefined,
          attribution: `${seed.attribution} · Metadata by TMDB`,
          tmdbAttributed: true,
        };
      } catch {
        return { ...seed, tmdbAttributed: false };
      }
    }),
  );

  return {
    movies,
    updatedAt: new Date().toISOString(),
    tmdbEnriched: anyEnriched,
  };
}

async function fetchTmdbDetail(
  tmdbId: number,
  language: string,
  apiKey: string | undefined,
  readToken: string | undefined,
  fetcher: typeof fetch,
): Promise<TmdbMovieDetail | null> {
  const url = new URL(`https://api.themoviedb.org/3/movie/${tmdbId}`);
  url.searchParams.set("language", language);
  const headers: Record<string, string> = { Accept: "application/json" };
  if (readToken?.trim()) {
    headers.Authorization = `Bearer ${readToken.trim()}`;
  } else if (apiKey?.trim()) {
    url.searchParams.set("api_key", apiKey.trim());
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 4000);
  try {
    const res = await fetcher(url.toString(), { headers, signal: controller.signal });
    if (!res.ok) return null;
    return (await res.json()) as TmdbMovieDetail;
  } finally {
    clearTimeout(timer);
  }
}
