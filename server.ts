import crypto from 'node:crypto';
import dns from 'node:dns/promises';
import fs from 'node:fs';
import http from 'node:http';
import net from 'node:net';
import path from 'node:path';
import express from 'express';
import multer from 'multer';
import { createServer as createViteServer } from 'vite';
import { WebSocket, WebSocketServer } from 'ws';
import { z } from 'zod';
import {
  isBackblazeConfigured,
  isCloudinaryConfigured,
  isMuxConfigured,
  registerMediaEngineRoutes,
  resolveMimeType,
} from './server/mediaEngine.ts';
import { isLiveKitConfigured, registerLiveKitRoutes } from './server/livekit.ts';
import { registerSoundRoutes } from './server/sounds.ts';

const PORT = Number(process.env.PORT || 3000);
const isProd = process.env.NODE_ENV === 'production';

// Directories for uploaded media and one-time view-once blobs
const UPLOAD_ROOT = path.resolve(process.cwd(), 'uploads');
const PUBLIC_UPLOAD_DIR = path.join(UPLOAD_ROOT, 'media');
const VIEW_ONCE_DIR = path.join(UPLOAD_ROOT, 'view_once');
const CONSUMED_INDEX_PATH = path.join(UPLOAD_ROOT, 'consumed_tokens.json');

fs.mkdirSync(PUBLIC_UPLOAD_DIR, { recursive: true });
fs.mkdirSync(VIEW_ONCE_DIR, { recursive: true });

// Track permanently consumed view-once tokens across restarts
let consumedTokens = new Set<string>();
try {
  if (fs.existsSync(CONSUMED_INDEX_PATH)) {
    const parsed = JSON.parse(fs.readFileSync(CONSUMED_INDEX_PATH, 'utf8'));
    if (Array.isArray(parsed)) {
      consumedTokens = new Set(parsed.filter((x): x is string => typeof x === 'string'));
    }
  }
} catch {
  consumedTokens = new Set();
}

function persistConsumedTokens() {
  try {
    const list = Array.from(consumedTokens).slice(-5000);
    fs.writeFileSync(CONSUMED_INDEX_PATH, JSON.stringify(list), 'utf8');
  } catch (err) {
    console.error('Failed to persist consumed view-once index:', err);
  }
}

const claimingTokens = new Set<string>();

// Allowed MIME types for uploads
const ALLOWED_MIME_EXT: Record<string, string> = {
  'image/jpeg': '.jpg',
  'image/png': '.png',
  'image/webp': '.webp',
  'image/gif': '.gif',
  'image/avif': '.avif',
  'video/mp4': '.mp4',
  'video/x-m4v': '.m4v',
  'video/webm': '.webm',
  'video/quicktime': '.mov',
  'video/x-matroska': '.mkv',
  'video/3gpp': '.3gp',
  'video/3gpp2': '.3gp',
  'video/ogg': '.ogv',
  'video/mpeg': '.mpeg',
  'audio/webm': '.webm',
  'audio/ogg': '.ogg',
  'audio/opus': '.opus',
  'audio/mpeg': '.mp3',
  'audio/mp3': '.mp3',
  'audio/x-mp3': '.mp3',
  'audio/mpeg3': '.mp3',
  'audio/x-mpeg-3': '.mp3',
  'audio/mp4': '.m4a',
  'audio/m4a': '.m4a',
  'audio/x-m4a': '.m4a',
  'audio/mp4a-latm': '.m4a',
  'audio/aac': '.aac',
  'audio/x-aac': '.aac',
  'audio/wav': '.wav',
  'audio/x-wav': '.wav',
  'audio/wave': '.wav',
  'audio/flac': '.flac',
  'audio/x-flac': '.flac',
  'audio/3gpp': '.3gp',
  'application/pdf': '.pdf',
};

const MAX_UPLOAD_BYTES = 100 * 1024 * 1024; // 100 MB

const storage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, PUBLIC_UPLOAD_DIR),
  filename: (_req, file, cb) => {
    const mime = resolveMimeType(file.mimetype, file.originalname);
    const ext = ALLOWED_MIME_EXT[mime] || '.bin';
    cb(null, `${crypto.randomUUID()}${ext}`);
  },
});

const viewOnceStorage = multer.diskStorage({
  destination: (_req, _file, cb) => cb(null, VIEW_ONCE_DIR),
  filename: (_req, file, cb) => {
    const mime = resolveMimeType(file.mimetype, file.originalname);
    const ext = ALLOWED_MIME_EXT[mime] || '.bin';
    cb(null, `vo_${crypto.randomBytes(20).toString('hex')}${ext}`);
  },
});

function fileFilter(_req: express.Request, file: Express.Multer.File, cb: multer.FileFilterCallback) {
  const mime = resolveMimeType(file.mimetype, file.originalname);
  if (ALLOWED_MIME_EXT[mime]) {
    cb(null, true);
  } else {
    cb(new Error('Unsupported file type.'));
  }
}

const uploadMiddleware = multer({
  storage,
  fileFilter,
  limits: { fileSize: MAX_UPLOAD_BYTES },
});

const viewOnceUploadMiddleware = multer({
  storage: viewOnceStorage,
  fileFilter,
  limits: { fileSize: 15 * 1024 * 1024 },
});

// ---- SSRF Protection Helpers ----
function isPrivateIp(ip: string): boolean {
  const normalized = ip.toLowerCase().replace(/^::ffff:/, '');
  const version = net.isIP(normalized);
  if (version === 4) {
    const parts = normalized.split('.').map(Number);
    if (parts.length !== 4) return true;
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
    if (a >= 224) return true;
    return false;
  }
  if (version === 6) {
    if (normalized === '::1' || normalized === '::') return true;
    if (normalized.startsWith('fe80:') || normalized.startsWith('fc') || normalized.startsWith('fd')) return true;
    return false;
  }
  return true;
}

function isBlockedHostname(hostname: string): boolean {
  const lower = hostname.toLowerCase();
  return (
    lower === 'localhost' ||
    lower.endsWith('.localhost') ||
    lower.endsWith('.local') ||
    lower.endsWith('.internal') ||
    lower === 'metadata.google.internal' ||
    lower === '169.254.169.254'
  );
}

async function validateExternalUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error('Invalid URL format');
  }
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Only HTTP and HTTPS URLs are permitted');
  }
  if (parsed.username || parsed.password) {
    throw new Error('URLs with embedded credentials are blocked');
  }
  if (isBlockedHostname(parsed.hostname)) {
    throw new Error('Target host is not permitted');
  }
  if (net.isIP(parsed.hostname) && isPrivateIp(parsed.hostname)) {
    throw new Error('Private IP addresses are not permitted');
  }
  const records = await dns.lookup(parsed.hostname, { all: true, verbatim: true });
  if (!records.length) {
    throw new Error('Host could not be resolved');
  }
  for (const record of records) {
    if (isPrivateIp(record.address)) {
      throw new Error('Private or loopback network destinations are blocked');
    }
  }
  return parsed;
}

function decodeHtmlEntities(input: string): string {
  return input
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&#x27;/g, "'")
    .trim();
}

function extractMeta(html: string, name: string): string {
  const patterns = [
    new RegExp(`<meta[^>]+(?:property|name)=["']${name}["'][^>]+content=["']([^"']{1,600})["']`, 'i'),
    new RegExp(`<meta[^>]+content=["']([^"']{1,600})["'][^>]+(?:property|name)=["']${name}["']`, 'i'),
  ];
  for (const re of patterns) {
    const m = html.match(re);
    if (m?.[1]) return decodeHtmlEntities(m[1]);
  }
  return '';
}

function safeImageUrl(raw: string, base: URL): string {
  if (!raw) return '';
  try {
    const resolved = new URL(raw, base);
    if (resolved.protocol !== 'http:' && resolved.protocol !== 'https:') return '';
    if (isBlockedHostname(resolved.hostname)) return '';
    return resolved.toString().slice(0, 500);
  } catch {
    return '';
  }
}

// Simple rate limiter & preview cache
const previewCache = new Map<string, { at: number; data: Record<string, string> }>();
const rateHits = new Map<string, number[]>();

function allowPreviewRate(ip: string): boolean {
  const now = Date.now();
  const windowMs = 60_000;
  const arr = (rateHits.get(ip) || []).filter((t) => now - t < windowMs);
  if (arr.length >= 25) return false;
  arr.push(now);
  rateHits.set(ip, arr);
  return true;
}

const linkPreviewSchema = z.object({
  url: z.string().min(1).max(600),
});

async function startServer() {
  const app = express();
  app.disable('x-powered-by');
  app.set('trust proxy', 1);
  app.use(express.json({ limit: '1mb' }));

  // Basic security headers (no X-Frame-Options so AI Studio iframe works cleanly)
  app.use((_req, res, next) => {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    next();
  });

  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, service: 'nenowa-core', timestamp: new Date().toISOString() });
  });

  // Safe external integration status check (never exposes secret values)
  app.get('/api/integrations/status', (_req, res) => {
    res.json({
      integrations: [
        {
          id: 'cloudinary',
          name: 'Cloudinary Media Cloud',
          category: 'Storage & CDN',
          configured: isCloudinaryConfigured(),
          url: 'https://console.cloudinary.com/pm',
          docsUrl: 'https://cloudinary.com/documentation',
          envVars: ['CLOUDINARY_CLOUD_NAME', 'CLOUDINARY_API_KEY', 'CLOUDINARY_API_SECRET'],
          purpose: 'Primary image storage, automatic f_auto/q_auto optimization, thumbnails, and video delivery',
        },
        {
          id: 'backblaze_b2',
          name: 'Backblaze B2 Storage',
          category: 'Storage & CDN',
          configured: isBackblazeConfigured(),
          url: 'https://secure.backblaze.com/b2_buckets.htm',
          docsUrl: 'https://www.backblaze.com/docs/cloud-storage-s3-compatible-api',
          envVars: ['BACKBLAZE_B2_KEY_ID', 'BACKBLAZE_B2_APPLICATION_KEY', 'BACKBLAZE_B2_BUCKET', 'BACKBLAZE_B2_ENDPOINT'],
          purpose: 'Private storage slot for large original videos, music libraries, voice notes, and documents',
        },
        {
          id: 'mux',
          name: 'Mux Video',
          category: 'Live Stream & Video',
          configured: isMuxConfigured(),
          url: 'https://dashboard.mux.com',
          docsUrl: 'https://docs.mux.com',
          envVars: ['MUX_TOKEN_ID', 'MUX_TOKEN_SECRET'],
          purpose: 'Optional dedicated adaptive bitrate video streaming provider',
        },
        {
          id: 'livekit',
          name: 'LiveKit',
          category: 'Live Stream & Calling',
          configured: isLiveKitConfigured(),
          url: 'https://cloud.livekit.io',
          docsUrl: 'https://docs.livekit.io',
          envVars: ['LIVEKIT_URL', 'LIVEKIT_API_KEY', 'LIVEKIT_API_SECRET'],
          purpose: 'Real-time voice calls, video calls, and interactive stage rooms',
        },
        {
          id: 'cloudflare_stream',
          name: 'Cloudflare Stream',
          category: 'Live Stream & Video',
          configured: Boolean(
            process.env.CLOUDFLARE_STREAM_ACCOUNT_ID && process.env.CLOUDFLARE_STREAM_API_TOKEN,
          ),
          url: 'https://dash.cloudflare.com/?to=/:account/stream',
          docsUrl: 'https://developers.cloudflare.com/stream/',
          envVars: ['CLOUDFLARE_STREAM_ACCOUNT_ID', 'CLOUDFLARE_STREAM_API_TOKEN'],
          purpose: 'Low-latency live broadcasting, adaptive HLS playback, and VOD transcoding',
        },
        {
          id: 'cloudflare_r2',
          name: 'Cloudflare R2 Storage',
          category: 'Storage & CDN',
          configured: Boolean(
            process.env.CLOUDFLARE_R2_ACCOUNT_ID &&
              process.env.CLOUDFLARE_R2_BUCKET &&
              process.env.CLOUDFLARE_R2_ACCESS_KEY_ID &&
              process.env.CLOUDFLARE_R2_SECRET_ACCESS_KEY,
          ),
          url: 'https://dash.cloudflare.com/?to=/:account/r2',
          docsUrl: 'https://developers.cloudflare.com/r2/',
          envVars: [
            'CLOUDFLARE_R2_ACCOUNT_ID',
            'CLOUDFLARE_R2_BUCKET',
            'CLOUDFLARE_R2_PUBLIC_URL',
            'CLOUDFLARE_R2_ACCESS_KEY_ID',
            'CLOUDFLARE_R2_SECRET_ACCESS_KEY',
          ],
          purpose: 'Zero-egress object storage for videos, music tracks, images, and chat attachments',
        },
        {
          id: 'firebase_console',
          name: 'Firebase Firestore & Auth',
          category: 'Database & Auth',
          configured: true,
          url: 'https://console.firebase.google.com/project/gen-lang-client-0141057803/overview',
          docsUrl: 'https://firebase.google.com/docs/firestore',
          envVars: [],
          purpose: 'Unified accounts, social feeds, messaging records, notifications, and audit logs',
        },
        {
          id: 'stripe',
          name: 'Stripe',
          category: 'Payments',
          configured: Boolean(process.env.STRIPE_SECRET_KEY),
          url: 'https://dashboard.stripe.com',
          docsUrl: 'https://docs.stripe.com',
          envVars: ['STRIPE_SECRET_KEY'],
          purpose: 'Card payments, creator subscriptions, and international marketplace checkout',
        },
        {
          id: 'mobile_money',
          name: 'Mobile Money / Flutterwave',
          category: 'Payments',
          configured: Boolean(process.env.MOBILE_MONEY_API_KEY),
          url: 'https://dashboard.flutterwave.com',
          docsUrl: 'https://developer.flutterwave.com/docs',
          envVars: ['MOBILE_MONEY_API_KEY'],
          purpose: 'UGX Mobile Money collections, creator tips, and verified payouts',
        },
      ],
    });
  });

  // Mount centralized Cloudinary / Media Engine routes
  registerMediaEngineRoutes(app, PUBLIC_UPLOAD_DIR);

  // Mount LiveKit voice & video calling token routes
  registerLiveKitRoutes(app);
  registerSoundRoutes(app);

  // Persistent media upload (images, videos, voice notes, documents)
  app.post('/api/upload', (req, res) => {
    uploadMiddleware.single('file')(req, res, (err) => {
      if (err) {
        const code = (err as { code?: string }).code;
        if (code === 'LIMIT_FILE_SIZE') {
          return res.status(413).json({ error: 'File exceeds the 100 MB server upload limit.' });
        }
        return res.status(400).json({ error: err.message || 'Upload rejected' });
      }
      const file = req.file;
      if (!file) {
        return res.status(400).json({ error: 'No file provided' });
      }
      const mime = resolveMimeType(file.mimetype, file.originalname);
      return res.json({
        url: `/api/media/${encodeURIComponent(file.filename)}`,
        filename: file.filename,
        originalName: path.basename(file.originalname || file.filename).slice(0, 140),
        mime,
        size: file.size,
      });
    });
  });

  // Serve persistent uploaded media safely
  app.get('/api/media/:filename', (req, res) => {
    const filename = req.params.filename;
    if (!/^[a-zA-Z0-9._-]+$/.test(filename)) {
      return res.status(400).json({ error: 'Invalid filename' });
    }
    const resolved = path.resolve(PUBLIC_UPLOAD_DIR, filename);
    if (!resolved.startsWith(PUBLIC_UPLOAD_DIR + path.sep)) {
      return res.status(403).json({ error: 'Forbidden' });
    }
    if (!fs.existsSync(resolved)) {
      return res.status(404).json({ error: 'Media not found' });
    }
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Cache-Control', 'public, max-age=86400');
    return res.sendFile(resolved);
  });

  // Upload protected view-once voice/media blob
  app.post('/api/upload-view-once', (req, res) => {
    viewOnceUploadMiddleware.single('file')(req, res, (err) => {
      if (err) {
        return res.status(400).json({ error: err.message || 'Upload rejected' });
      }
      const file = req.file;
      if (!file) {
        return res.status(400).json({ error: 'No file provided' });
      }
      const mime = resolveMimeType(file.mimetype, file.originalname);
      return res.json({
        token: file.filename,
        mime,
        size: file.size,
      });
    });
  });

  // Atomic single-open consumption of view-once media (deletes file on first open)
  app.post('/api/view-once/claim/:token', (req, res) => {
    const token = req.params.token;
    if (!/^vo_[a-f0-9]{40}\.[a-z0-9]+$/.test(token)) {
      return res.status(400).json({ error: 'Invalid view-once token' });
    }
    if (consumedTokens.has(token) || claimingTokens.has(token)) {
      return res.status(410).json({ error: 'This view-once message has already been opened and expired.' });
    }
    const resolved = path.resolve(VIEW_ONCE_DIR, token);
    if (!resolved.startsWith(VIEW_ONCE_DIR + path.sep)) {
      return res.status(403).json({ error: 'Forbidden' });
    }
    if (!fs.existsSync(resolved)) {
      consumedTokens.add(token);
      persistConsumedTokens();
      return res.status(410).json({ error: 'This view-once message is no longer available.' });
    }

    claimingTokens.add(token);
    try {
      const buffer = fs.readFileSync(resolved);
      // Remove the protected object immediately so it cannot be re-fetched
      fs.unlinkSync(resolved);
      consumedTokens.add(token);
      persistConsumedTokens();

      const ext = path.extname(token).toLowerCase();
      const mimeByExt = Object.entries(ALLOWED_MIME_EXT).find(([, e]) => e === ext)?.[0] || 'application/octet-stream';
      res.setHeader('Content-Type', mimeByExt);
      res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate, private');
      res.setHeader('Pragma', 'no-cache');
      return res.send(buffer);
    } catch (err) {
      console.error('View-once claim error:', err);
      return res.status(500).json({ error: 'Unable to open protected media' });
    } finally {
      claimingTokens.delete(token);
    }
  });

  // SSRF-safe server-side link preview fetcher
  app.post('/api/link-preview', async (req, res) => {
    const clientIp = req.ip || 'unknown';
    if (!allowPreviewRate(clientIp)) {
      return res.status(429).json({ error: 'Too many preview requests' });
    }
    const parsedBody = linkPreviewSchema.safeParse(req.body);
    if (!parsedBody.success) {
      return res.status(400).json({ error: 'Invalid URL payload' });
    }
    const rawUrl = parsedBody.data.url.trim();

    // Handle internal NENOWA hash/path references without external HTTP calls
    if (rawUrl.startsWith('#/') || rawUrl.startsWith('#')) {
      return res.json({
        url: rawUrl,
        domain: 'NENOWA',
        title: 'NENOWA Internal Link',
        description: 'Open this referenced item directly inside NENOWA.',
        image: '',
      });
    }

    const cached = previewCache.get(rawUrl);
    if (cached && Date.now() - cached.at < 10 * 60_000) {
      return res.json(cached.data);
    }

    try {
      const targetUrl = await validateExternalUrl(rawUrl);
      const response = await fetch(targetUrl.toString(), {
        method: 'GET',
        redirect: 'manual',
        signal: AbortSignal.timeout(4500),
        headers: {
          'User-Agent': 'NENOWAPreviewBot/1.0 (+https://nenowa.app)',
          Accept: 'text/html,application/xhtml+xml;q=0.9',
        },
      });

      const contentType = (response.headers.get('content-type') || '').toLowerCase();
      if (!contentType.includes('text/html') && !contentType.includes('application/xhtml')) {
        const fallback = {
          url: targetUrl.toString(),
          domain: targetUrl.hostname.replace(/^www\./, ''),
          title: targetUrl.hostname.replace(/^www\./, ''),
          description: targetUrl.pathname !== '/' ? targetUrl.pathname.slice(0, 140) : 'External link',
          image: '',
        };
        previewCache.set(rawUrl, { at: Date.now(), data: fallback });
        return res.json(fallback);
      }

      // Read capped chunk (<= 256KB)
      const reader = response.body?.getReader();
      let html = '';
      if (reader) {
        const decoder = new TextDecoder('utf-8');
        let bytes = 0;
        while (bytes < 256 * 1024) {
          const { done, value } = await reader.read();
          if (done || !value) break;
          bytes += value.byteLength;
          html += decoder.decode(value, { stream: true });
          if (html.toLowerCase().includes('</head>')) break;
        }
        await reader.cancel().catch(() => {});
      }

      const titleMatch = html.match(/<title[^>]*>([^<]{1,200})<\/title>/i);
      const title =
        extractMeta(html, 'og:title') ||
        extractMeta(html, 'twitter:title') ||
        (titleMatch?.[1] ? decodeHtmlEntities(titleMatch[1]) : '') ||
        targetUrl.hostname.replace(/^www\./, '');
      const description =
        extractMeta(html, 'og:description') ||
        extractMeta(html, 'twitter:description') ||
        extractMeta(html, 'description') ||
        '';
      const image = safeImageUrl(
        extractMeta(html, 'og:image') || extractMeta(html, 'twitter:image'),
        targetUrl,
      );

      const preview = {
        url: targetUrl.toString(),
        domain: targetUrl.hostname.replace(/^www\./, ''),
        title: title.slice(0, 160),
        description: description.slice(0, 260),
        image,
      };
      if (previewCache.size > 200) {
        const firstKey = previewCache.keys().next().value;
        if (firstKey) previewCache.delete(firstKey);
      }
      previewCache.set(rawUrl, { at: Date.now(), data: preview });
      return res.json(preview);
    } catch (err) {
      return res.status(422).json({
        error: err instanceof Error ? err.message : 'Preview unavailable',
      });
    }
  });

  // Create HTTP server & attach WebSocket realtime presence/typing hub
  const httpServer = http.createServer(app);
  const wss = new WebSocketServer({ server: httpServer, path: '/ws' });

  interface ClientMeta {
    userId: string;
    displayName: string;
    conversationId: string | null;
    isAlive: boolean;
  }

  const clients = new Map<WebSocket, ClientMeta>();
  const onlineUsers = new Map<string, number>(); // userId -> active socket count

  function broadcastJson(payload: unknown, filter?: (meta: ClientMeta) => boolean) {
    const serialized = JSON.stringify(payload);
    for (const [sock, meta] of clients.entries()) {
      if (sock.readyState === WebSocket.OPEN && (!filter || filter(meta))) {
        sock.send(serialized);
      }
    }
  }

  function broadcastPresence() {
    broadcastJson({
      type: 'presence:sync',
      onlineUserIds: Array.from(onlineUsers.keys()),
    });
  }

  wss.on('connection', (ws) => {
    const meta: ClientMeta = {
      userId: '',
      displayName: '',
      conversationId: null,
      isAlive: true,
    };
    clients.set(ws, meta);

    ws.on('pong', () => {
      meta.isAlive = true;
    });

    ws.on('message', (raw) => {
      try {
        const data = JSON.parse(String(raw));
        if (!data || typeof data.type !== 'string') return;

        if (data.type === 'auth:hello' && typeof data.userId === 'string' && data.userId.length <= 128) {
          if (meta.userId && meta.userId !== data.userId) {
            const prev = (onlineUsers.get(meta.userId) || 1) - 1;
            if (prev <= 0) onlineUsers.delete(meta.userId);
            else onlineUsers.set(meta.userId, prev);
          }
          if (!meta.userId || meta.userId !== data.userId) {
            onlineUsers.set(data.userId, (onlineUsers.get(data.userId) || 0) + 1);
          }
          meta.userId = data.userId;
          meta.displayName = typeof data.displayName === 'string' ? data.displayName.slice(0, 60) : 'User';
          broadcastPresence();
          return;
        }

        if (data.type === 'room:join') {
          meta.conversationId =
            typeof data.conversationId === 'string' && data.conversationId.length <= 128
              ? data.conversationId
              : null;
          return;
        }

        if (
          (data.type === 'typing:start' || data.type === 'typing:stop') &&
          meta.userId &&
          typeof data.conversationId === 'string'
        ) {
          broadcastJson(
            {
              type: data.type,
              conversationId: data.conversationId,
              userId: meta.userId,
              displayName: meta.displayName,
            },
            (other) => other.conversationId === data.conversationId && other.userId !== meta.userId,
          );
          return;
        }

        if (
          (data.type === 'call:invite' ||
            data.type === 'call:accept' ||
            data.type === 'call:decline' ||
            data.type === 'call:end') &&
          meta.userId &&
          typeof data.roomName === 'string' &&
          /^[a-zA-Z0-9_-]{2,120}$/.test(data.roomName)
        ) {
          const targetIds = Array.isArray(data.targetUserIds)
            ? new Set(data.targetUserIds.filter((x: unknown): x is string => typeof x === 'string' && x.length <= 128).slice(0, 100))
            : null;
          const payload = {
            type: data.type,
            roomName: data.roomName,
            conversationId: typeof data.conversationId === 'string' ? data.conversationId.slice(0, 128) : '',
            mode: data.mode === 'video' ? 'video' : 'audio',
            title: typeof data.title === 'string' ? data.title.slice(0, 80) : 'NENOWA Call',
            fromUserId: meta.userId,
            fromName: meta.displayName || 'Member',
            fromPhoto: typeof data.fromPhoto === 'string' ? data.fromPhoto.slice(0, 400) : '',
          };
          broadcastJson(payload, (other) => {
            if (!other.userId || other.userId === meta.userId) return false;
            if (targetIds && targetIds.size > 0) {
              return targetIds.has(other.userId);
            }
            return Boolean(payload.conversationId && other.conversationId === payload.conversationId);
          });
          return;
        }

        if (data.type === 'ping') {
          ws.send(JSON.stringify({ type: 'pong', time: Date.now() }));
        }
      } catch {
        // Ignore malformed packets
      }
    });

    ws.on('close', () => {
      clients.delete(ws);
      if (meta.userId) {
        const nextCount = (onlineUsers.get(meta.userId) || 1) - 1;
        if (nextCount <= 0) onlineUsers.delete(meta.userId);
        else onlineUsers.set(meta.userId, nextCount);
        broadcastPresence();
      }
    });

    ws.send(JSON.stringify({ type: 'presence:sync', onlineUserIds: Array.from(onlineUsers.keys()) }));
  });

  // Heartbeat keep-alive
  const heartbeat = setInterval(() => {
    for (const [sock, meta] of clients.entries()) {
      if (!meta.isAlive) {
        sock.terminate();
        continue;
      }
      meta.isAlive = false;
      sock.ping();
    }
  }, 30_000);

  wss.on('close', () => clearInterval(heartbeat));

  // Vite dev middleware or production static serving
  if (!isProd) {
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: process.env.DISABLE_HMR !== 'true',
      },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  httpServer.listen(PORT, '0.0.0.0', () => {
    console.log(`NENOWA server listening on http://localhost:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start NENOWA server:', err);
  process.exit(1);
});
