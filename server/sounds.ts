import type { Express, Request, Response } from 'express';

export interface OnlineSoundItem {
  id: string;
  title: string;
  artist: string;
  album: string;
  artworkUrl: string;
  previewUrl: string;
  durationMs: number;
  genre: string;
  source: 'itunes' | 'deezer';
}

interface CacheEntry {
  at: number;
  sounds: OnlineSoundItem[];
  source: 'itunes' | 'deezer' | 'mixed';
}

const CACHE_TTL_MS = 10 * 60 * 1000;
const FETCH_TIMEOUT_MS = 8_000;
const soundCache = new Map<string, CacheEntry>();

function pruneCache() {
  if (soundCache.size <= 120) return;
  const oldestKey = soundCache.keys().next().value;
  if (oldestKey) soundCache.delete(oldestKey);
}

function safeHttpsUrl(raw: unknown): string {
  if (typeof raw !== 'string') return '';
  try {
    const parsed = new URL(raw);
    if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') return '';
    return parsed.toString().replace(/^http:\/\//i, 'https://');
  } catch {
    return '';
  }
}

async function fetchJsonWithTimeout(url: string): Promise<unknown> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
  try {
    const res = await fetch(url, {
      signal: controller.signal,
      headers: {
        Accept: 'application/json',
        'User-Agent': 'NENOWA-MediaEngine/1.0',
      },
    });
    if (!res.ok) {
      throw new Error(`Upstream HTTP ${res.status}`);
    }
    return await res.json();
  } finally {
    clearTimeout(timer);
  }
}

async function searchItunes(query: string, limit: number): Promise<OnlineSoundItem[]> {
  const url = `https://itunes.apple.com/search?term=${encodeURIComponent(query)}&media=music&entity=song&limit=${limit}`;
  const json = (await fetchJsonWithTimeout(url)) as { results?: Array<Record<string, unknown>> };
  const rows = Array.isArray(json?.results) ? json.results : [];
  const items: OnlineSoundItem[] = [];
  for (const row of rows) {
    const previewUrl = safeHttpsUrl(row.previewUrl);
    if (!previewUrl) continue;
    const rawArt = safeHttpsUrl(row.artworkUrl100 || row.artworkUrl60);
    const artworkUrl = rawArt ? rawArt.replace(/100x100bb|60x60bb/i, '300x300bb') : '';
    const title = String(row.trackName || '').trim().slice(0, 100);
    const artist = String(row.artistName || '').trim().slice(0, 80);
    if (!title || !artist) continue;
    items.push({
      id: `itunes_${String(row.trackId || previewUrl).slice(0, 40)}`,
      title,
      artist,
      album: String(row.collectionName || '').trim().slice(0, 100),
      artworkUrl,
      previewUrl,
      durationMs: Math.max(0, Math.min(Number(row.trackTimeMillis) || 30_000, 600_000)),
      genre: String(row.primaryGenreName || 'Music').trim().slice(0, 40),
      source: 'itunes',
    });
  }
  return items;
}

async function searchDeezer(query: string, limit: number): Promise<OnlineSoundItem[]> {
  const url = `https://api.deezer.com/search?q=${encodeURIComponent(query)}&limit=${limit}`;
  const json = (await fetchJsonWithTimeout(url)) as { data?: Array<Record<string, unknown>> };
  const rows = Array.isArray(json?.data) ? json.data : [];
  const items: OnlineSoundItem[] = [];
  for (const row of rows) {
    const previewUrl = safeHttpsUrl(row.preview);
    if (!previewUrl) continue;
    const artistObj = (row.artist || {}) as Record<string, unknown>;
    const albumObj = (row.album || {}) as Record<string, unknown>;
    const title = String(row.title_short || row.title || '').trim().slice(0, 100);
    const artist = String(artistObj.name || '').trim().slice(0, 80);
    if (!title || !artist) continue;
    items.push({
      id: `deezer_${String(row.id || previewUrl).slice(0, 40)}`,
      title,
      artist,
      album: String(albumObj.title || '').trim().slice(0, 100),
      artworkUrl: safeHttpsUrl(albumObj.cover_medium || albumObj.cover_big || albumObj.cover),
      previewUrl,
      durationMs: Math.max(0, Math.min((Number(row.duration) || 30) * 1000, 600_000)),
      genre: 'Music',
      source: 'deezer',
    });
  }
  return items;
}

function dedupeSounds(list: OnlineSoundItem[], limit: number): OnlineSoundItem[] {
  const seen = new Set<string>();
  const out: OnlineSoundItem[] = [];
  for (const item of list) {
    const key = `${item.title.toLowerCase()}::${item.artist.toLowerCase()}`;
    if (seen.has(key)) continue;
    seen.add(key);
    out.push(item);
    if (out.length >= limit) break;
  }
  return out;
}

async function queryOnlineSounds(query: string, limit: number): Promise<CacheEntry> {
  const cacheKey = `q:${query.toLowerCase()}:${limit}`;
  const cached = soundCache.get(cacheKey);
  if (cached && Date.now() - cached.at < CACHE_TTL_MS) {
    return cached;
  }

  let sounds: OnlineSoundItem[] = [];
  let source: 'itunes' | 'deezer' | 'mixed' = 'itunes';

  try {
    sounds = await searchItunes(query, limit);
  } catch (err) {
    console.warn('iTunes sound search failed, falling back to Deezer:', err instanceof Error ? err.message : err);
  }

  if (sounds.length === 0) {
    try {
      sounds = await searchDeezer(query, limit);
      source = 'deezer';
    } catch (err) {
      console.warn('Deezer sound search failed:', err instanceof Error ? err.message : err);
    }
  }

  const entry: CacheEntry = {
    at: Date.now(),
    sounds: dedupeSounds(sounds, limit),
    source,
  };
  if (entry.sounds.length > 0) {
    soundCache.set(cacheKey, entry);
    pruneCache();
  }
  return entry;
}

export function registerSoundRoutes(app: Express) {
  app.get('/api/sounds/search', async (req: Request, res: Response) => {
    const rawQ = typeof req.query.q === 'string' ? req.query.q.trim() : '';
    const q = rawQ.slice(0, 80);
    const limit = Math.max(1, Math.min(Number(req.query.limit) || 20, 30));

    if (!q) {
      return res.json({ source: 'itunes', sounds: [] });
    }

    try {
      const result = await queryOnlineSounds(q, limit);
      return res.json({ source: result.source, sounds: result.sounds });
    } catch (err) {
      return res.status(502).json({
        error: err instanceof Error ? err.message : 'Unable to fetch online sounds right now.',
        sounds: [],
      });
    }
  });

  app.get('/api/sounds/trending', async (req: Request, res: Response) => {
    const limit = Math.max(1, Math.min(Number(req.query.limit) || 24, 30));
    const cacheKey = `trending:${limit}`;
    const cached = soundCache.get(cacheKey);
    if (cached && Date.now() - cached.at < CACHE_TTL_MS) {
      return res.json({ source: cached.source, sounds: cached.sounds });
    }

    try {
      const perBucket = Math.max(8, Math.ceil(limit / 2) + 2);
      const [afroRes, globalRes] = await Promise.allSettled([
        queryOnlineSounds('afrobeats hits', perBucket),
        queryOnlineSounds('viral pop hits', perBucket),
      ]);

      const merged: OnlineSoundItem[] = [];
      const afro = afroRes.status === 'fulfilled' ? afroRes.value.sounds : [];
      const glob = globalRes.status === 'fulfilled' ? globalRes.value.sounds : [];

      // Interleave regional Afrobeats & global trending sounds for lively variety
      const maxLen = Math.max(afro.length, glob.length);
      for (let i = 0; i < maxLen; i++) {
        if (afro[i]) merged.push(afro[i]);
        if (glob[i]) merged.push(glob[i]);
      }

      const sounds = dedupeSounds(merged, limit);
      const entry: CacheEntry = { at: Date.now(), sounds, source: 'mixed' };
      if (sounds.length > 0) {
        soundCache.set(cacheKey, entry);
        pruneCache();
      }
      return res.json({ source: 'mixed', sounds });
    } catch (err) {
      return res.status(502).json({
        error: err instanceof Error ? err.message : 'Unable to load trending sounds.',
        sounds: [],
      });
    }
  });
}
