import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { v2 as cloudinary } from 'cloudinary';
import type { Request, Response } from 'express';
import multer from 'multer';
import { z } from 'zod';

const FIREBASE_PROJECT_ID = 'gen-lang-client-0141057803';
const BOOTSTRAPPED_ADMIN_EMAIL = 'panzpro006@gmail.com';
const GOOGLE_CERTS_URL =
  'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com';

export const MEDIA_CATEGORIES = [
  'avatar',
  'cover',
  'post',
  'story',
  'video',
  'music',
  'community',
  'event',
  'marketplace',
  'chat',
  'creator',
  'group_icon',
  'sticker',
] as const;

export type MediaCategory = (typeof MEDIA_CATEGORIES)[number];

export interface VerifiedAuthUser {
  uid: string;
  email: string;
  emailVerified: boolean;
  isAdmin: boolean;
}

export interface UploadLimitsConfig {
  maxImageMB: number;
  maxVideoMB: number;
  maxAudioMB: number;
  maxDocMB: number;
  warningThresholdPct: number;
  allowCloudinaryVideo: boolean;
}

const DEFAULT_UPLOAD_LIMITS: UploadLimitsConfig = {
  maxImageMB: 10,
  maxVideoMB: 100,
  maxAudioMB: 40,
  maxDocMB: 25,
  warningThresholdPct: 80,
  allowCloudinaryVideo: true,
};

let currentLimits: UploadLimitsConfig = { ...DEFAULT_UPLOAD_LIMITS };

const ALLOWED_IMAGE_MIMES = new Set([
  'image/jpeg',
  'image/png',
  'image/webp',
  'image/gif',
  'image/avif',
]);
const ALLOWED_VIDEO_MIMES = new Set([
  'video/mp4',
  'video/webm',
  'video/quicktime',
  'video/x-m4v',
  'video/3gpp',
  'video/3gpp2',
  'video/x-matroska',
  'video/ogg',
  'video/mpeg',
]);
const ALLOWED_AUDIO_MIMES = new Set([
  'audio/mpeg',
  'audio/mp3',
  'audio/x-mp3',
  'audio/mpeg3',
  'audio/x-mpeg-3',
  'audio/mp4',
  'audio/m4a',
  'audio/x-m4a',
  'audio/mp4a-latm',
  'audio/ogg',
  'audio/opus',
  'audio/wav',
  'audio/x-wav',
  'audio/wave',
  'audio/webm',
  'audio/aac',
  'audio/x-aac',
  'audio/flac',
  'audio/x-flac',
  'audio/3gpp',
]);
const ALLOWED_DOC_MIMES = new Set(['application/pdf']);

const ALLOWED_IMAGE_FORMATS = ['jpg', 'jpeg', 'png', 'webp', 'gif', 'avif'];
const ALLOWED_VIDEO_FORMATS = ['mp4', 'webm', 'mov', 'm4v', '3gp', 'mkv', 'ogv', 'mpeg'];
const ALLOWED_AUDIO_FORMATS = ['mp3', 'm4a', 'ogg', 'opus', 'wav', 'webm', 'aac', 'flac', 'mp4', '3gp'];

const EXT_TO_MIME: Record<string, string> = {
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.png': 'image/png',
  '.webp': 'image/webp',
  '.gif': 'image/gif',
  '.avif': 'image/avif',
  '.mp4': 'video/mp4',
  '.m4v': 'video/x-m4v',
  '.webm': 'video/webm',
  '.mov': 'video/quicktime',
  '.mkv': 'video/x-matroska',
  '.3gp': 'video/3gpp',
  '.ogv': 'video/ogg',
  '.mp3': 'audio/mpeg',
  '.m4a': 'audio/mp4',
  '.aac': 'audio/aac',
  '.wav': 'audio/wav',
  '.ogg': 'audio/ogg',
  '.opus': 'audio/opus',
  '.flac': 'audio/flac',
  '.pdf': 'application/pdf',
};

const MIME_TO_EXT: Record<string, string> = {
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
  'audio/ogg': '.ogg',
  'audio/opus': '.opus',
  'audio/flac': '.flac',
  'audio/x-flac': '.flac',
  'audio/webm': '.webm',
  'audio/3gpp': '.3gp',
  'application/pdf': '.pdf',
};

export function resolveMimeType(rawMime: string | undefined, filename: string | undefined): string {
  const clean = (rawMime || '').split(';')[0].trim().toLowerCase();
  if (clean && clean !== 'application/octet-stream' && (ALLOWED_IMAGE_MIMES.has(clean) || ALLOWED_VIDEO_MIMES.has(clean) || ALLOWED_AUDIO_MIMES.has(clean) || ALLOWED_DOC_MIMES.has(clean))) {
    return clean;
  }
  const ext = path.extname(filename || '').toLowerCase();
  if (ext && EXT_TO_MIME[ext]) {
    // Prefer audio/webm when filename hints audio/voice
    if (ext === '.webm' && (clean.startsWith('audio/') || /voice|audio|sound|note/i.test(filename || ''))) {
      return 'audio/webm';
    }
    return EXT_TO_MIME[ext];
  }
  return clean || 'application/octet-stream';
}

function getTrimmedEnv(name: string): string {
  return (process.env[name] || '').trim().replace(/^["']|["']$/g, '');
}

// ---- Cloudinary Configuration (server-side only) ----
export function isCloudinaryConfigured(): boolean {
  return Boolean(
    getTrimmedEnv('CLOUDINARY_CLOUD_NAME') &&
      getTrimmedEnv('CLOUDINARY_API_KEY') &&
      getTrimmedEnv('CLOUDINARY_API_SECRET'),
  );
}

export function isBackblazeConfigured(): boolean {
  return Boolean(
    getTrimmedEnv('BACKBLAZE_B2_KEY_ID') &&
      getTrimmedEnv('BACKBLAZE_B2_APPLICATION_KEY') &&
      getTrimmedEnv('BACKBLAZE_B2_BUCKET') &&
      getTrimmedEnv('BACKBLAZE_B2_ENDPOINT'),
  );
}

export function isMuxConfigured(): boolean {
  return Boolean(getTrimmedEnv('MUX_TOKEN_ID') && getTrimmedEnv('MUX_TOKEN_SECRET'));
}

function configureCloudinary(): boolean {
  if (!isCloudinaryConfigured()) return false;
  cloudinary.config({
    cloud_name: getTrimmedEnv('CLOUDINARY_CLOUD_NAME'),
    api_key: getTrimmedEnv('CLOUDINARY_API_KEY'),
    api_secret: getTrimmedEnv('CLOUDINARY_API_SECRET'),
    secure: true,
  });
  return true;
}

// ---- Firebase ID Token Verification (RS256 via Google Public X.509 Certs) ----
let cachedCerts: { certs: Record<string, string>; expiresAt: number } | null = null;

async function getGoogleCerts(): Promise<Record<string, string>> {
  if (cachedCerts && Date.now() < cachedCerts.expiresAt) {
    return cachedCerts.certs;
  }
  const resp = await fetch(GOOGLE_CERTS_URL, { signal: AbortSignal.timeout(5000) });
  if (!resp.ok) {
    throw new Error('Unable to fetch authentication certificates');
  }
  const cacheControl = resp.headers.get('cache-control') || '';
  const maxAgeMatch = cacheControl.match(/max-age=(\d+)/);
  const maxAgeSec = maxAgeMatch ? Math.min(Number(maxAgeMatch[1]), 3600) : 300;
  const certs = (await resp.json()) as Record<string, string>;
  cachedCerts = { certs, expiresAt: Date.now() + maxAgeSec * 1000 };
  return certs;
}

function base64UrlToBuffer(input: string): Buffer {
  const padded = input.replace(/-/g, '+').replace(/_/g, '/');
  const padLen = (4 - (padded.length % 4)) % 4;
  return Buffer.from(padded + '='.repeat(padLen), 'base64');
}

export async function verifyFirebaseBearerToken(req: Request): Promise<VerifiedAuthUser> {
  const authHeader = req.headers.authorization || '';
  if (!authHeader.startsWith('Bearer ')) {
    throw new Error('Authentication required');
  }
  const token = authHeader.slice(7).trim();
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new Error('Invalid authentication token');
  }

  const headerJson = JSON.parse(base64UrlToBuffer(parts[0]).toString('utf8')) as {
    alg?: string;
    kid?: string;
  };
  if (headerJson.alg !== 'RS256' || !headerJson.kid) {
    throw new Error('Unsupported token signature algorithm');
  }

  const certs = await getGoogleCerts();
  const pem = certs[headerJson.kid];
  if (!pem) {
    throw new Error('Unknown signing key');
  }

  const verifier = crypto.createVerify('RSA-SHA256');
  verifier.update(`${parts[0]}.${parts[1]}`);
  verifier.end();
  const signatureOk = verifier.verify(pem, base64UrlToBuffer(parts[2]));
  if (!signatureOk) {
    throw new Error('Token signature verification failed');
  }

  const payload = JSON.parse(base64UrlToBuffer(parts[1]).toString('utf8')) as {
    iss?: string;
    aud?: string;
    sub?: string;
    user_id?: string;
    exp?: number;
    iat?: number;
    email?: string;
    email_verified?: boolean;
  };

  const nowSec = Math.floor(Date.now() / 1000);
  if (payload.aud !== FIREBASE_PROJECT_ID) {
    throw new Error('Invalid token audience');
  }
  if (payload.iss !== `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`) {
    throw new Error('Invalid token issuer');
  }
  if (!payload.exp || payload.exp <= nowSec) {
    throw new Error('Authentication token expired');
  }
  if (!payload.iat || payload.iat > nowSec + 300) {
    throw new Error('Invalid token issued-at claim');
  }
  const uid = payload.sub || payload.user_id || '';
  if (!uid || !/^[a-zA-Z0-9_-]{1,128}$/.test(uid)) {
    throw new Error('Invalid user identifier in token');
  }

  const email = (payload.email || '').toLowerCase();
  const emailVerified = Boolean(payload.email_verified);
  const isAdmin = emailVerified && email === BOOTSTRAPPED_ADMIN_EMAIL.toLowerCase();

  return { uid, email, emailVerified, isAdmin };
}

// ---- Rate Limiter ----
const mediaRateMap = new Map<string, number[]>();

export function allowMediaRate(key: string, maxPerMin = 40): boolean {
  const now = Date.now();
  const windowMs = 60_000;
  const arr = (mediaRateMap.get(key) || []).filter((t) => now - t < windowMs);
  if (arr.length >= maxPerMin) return false;
  arr.push(now);
  mediaRateMap.set(key, arr);
  if (mediaRateMap.size > 5000) {
    const firstKey = mediaRateMap.keys().next().value;
    if (firstKey) mediaRateMap.delete(firstKey);
  }
  return true;
}

// ---- Schemas ----
const signUploadSchema = z.object({
  category: z.enum(MEDIA_CATEGORIES),
  mimeType: z.string().min(3).max(120),
  fileSize: z.number().int().positive().max(250 * 1024 * 1024),
  originalFilename: z.string().min(1).max(160),
  visibility: z.enum(['public', 'followers', 'private']).default('public'),
});

const verifyAssetSchema = z.object({
  publicId: z.string().min(3).max(260),
  resourceType: z.enum(['image', 'video', 'raw']),
  deliveryType: z.enum(['upload', 'authenticated', 'private']).default('upload'),
  category: z.enum(MEDIA_CATEGORIES),
  originalFilename: z.string().min(1).max(160),
  mimeType: z.string().min(3).max(120),
  visibility: z.enum(['public', 'followers', 'private']).default('public'),
});

const signedUrlSchema = z.object({
  publicId: z.string().min(3).max(260),
  resourceType: z.enum(['image', 'video', 'raw']).default('image'),
  deliveryType: z.enum(['authenticated', 'private', 'upload']).default('authenticated'),
  expiresInSeconds: z.number().int().min(30).max(3600).default(300),
});

const adminDeleteSchema = z.object({
  provider: z.enum(['cloudinary', 'local']),
  publicId: z.string().min(1).max(260),
  resourceType: z.enum(['image', 'video', 'raw']).default('image'),
  deliveryType: z.enum(['upload', 'authenticated', 'private']).default('upload'),
});

const limitsSchema = z.object({
  maxImageMB: z.number().int().min(1).max(50).optional(),
  maxVideoMB: z.number().int().min(5).max(500).optional(),
  maxAudioMB: z.number().int().min(1).max(100).optional(),
  maxDocMB: z.number().int().min(1).max(50).optional(),
  warningThresholdPct: z.number().int().min(50).max(99).optional(),
  allowCloudinaryVideo: z.boolean().optional(),
});

function classifyMime(mimeRaw: string): {
  resourceType: 'image' | 'video' | 'raw';
  kind: 'image' | 'video' | 'audio' | 'doc';
  maxBytes: number;
  allowedFormats?: string[];
} {
  const mime = mimeRaw.split(';')[0].trim().toLowerCase();
  if (ALLOWED_IMAGE_MIMES.has(mime)) {
    return {
      resourceType: 'image',
      kind: 'image',
      maxBytes: currentLimits.maxImageMB * 1024 * 1024,
      allowedFormats: ALLOWED_IMAGE_FORMATS,
    };
  }
  if (ALLOWED_VIDEO_MIMES.has(mime)) {
    return {
      resourceType: 'video',
      kind: 'video',
      maxBytes: currentLimits.maxVideoMB * 1024 * 1024,
      allowedFormats: ALLOWED_VIDEO_FORMATS,
    };
  }
  if (ALLOWED_AUDIO_MIMES.has(mime)) {
    return {
      resourceType: 'video', // Cloudinary handles audio under video resource_type
      kind: 'audio',
      maxBytes: currentLimits.maxAudioMB * 1024 * 1024,
      allowedFormats: ALLOWED_AUDIO_FORMATS,
    };
  }
  if (ALLOWED_DOC_MIMES.has(mime)) {
    return {
      resourceType: 'raw',
      kind: 'doc',
      maxBytes: currentLimits.maxDocMB * 1024 * 1024,
    };
  }
  throw new Error('Unsupported file MIME type');
}

function assertFolderOwnership(publicId: string, uid: string, isAdmin: boolean) {
  if (publicId.includes('..') || publicId.includes('\\') || publicId.startsWith('/')) {
    throw new Error('Invalid asset identifier');
  }
  if (isAdmin) return;
  const parts = publicId.split('/');
  // Expected: nenowa/<category>/<uid>/<assetId>
  if (parts.length < 4 || parts[0] !== 'nenowa' || parts[2] !== uid) {
    throw new Error('You do not have permission to access or modify this asset');
  }
}

function extractCloudinaryErrorMessage(err: unknown): string {
  if (!err) return 'Unknown Cloudinary error';
  if (err instanceof Error) return err.message;
  if (typeof err === 'object') {
    const rec = err as { message?: unknown; error?: { message?: unknown }; http_code?: unknown };
    if (typeof rec.error?.message === 'string' && rec.error.message.trim()) {
      return rec.error.message.trim();
    }
    if (typeof rec.message === 'string' && rec.message.trim()) {
      return rec.message.trim();
    }
    if (rec.http_code) {
      return `Cloudinary API returned status ${String(rec.http_code)}`;
    }
  }
  return String(err);
}

function safeFormatExt(raw: string | undefined, resourceType: 'image' | 'video' | 'raw', kind?: string): string | undefined {
  if (resourceType !== 'video') return undefined;
  const cleaned = (raw || '').toLowerCase().replace(/[^a-z0-9]/g, '');
  if (cleaned && ['mp4', 'webm', 'mov', 'm4v', 'ogv', '3gp', 'mkv', 'mp3', 'm4a', 'wav', 'ogg', 'opus', 'aac', 'flac'].includes(cleaned)) {
    return cleaned;
  }
  return kind === 'audio' ? 'mp3' : 'mp4';
}

function buildOptimizedUrl(
  publicId: string,
  resourceType: 'image' | 'video' | 'raw',
  deliveryType: 'upload' | 'authenticated' | 'private',
  opts: { format?: string; kind?: string } = {},
): string {
  if (!configureCloudinary()) return '';
  if (resourceType === 'image') {
    return cloudinary.url(publicId, {
      resource_type: 'image',
      type: deliveryType,
      secure: true,
      fetch_format: 'auto',
      quality: 'auto',
    });
  }
  if (resourceType === 'video') {
    const format = safeFormatExt(opts.format, 'video', opts.kind);
    return cloudinary.url(publicId, {
      resource_type: 'video',
      type: deliveryType,
      secure: true,
      quality: 'auto',
      ...(format ? { format } : {}),
    });
  }
  return cloudinary.url(publicId, {
    resource_type: 'raw',
    type: deliveryType,
    secure: true,
  });
}

function buildThumbnailUrl(publicId: string, resourceType: 'image' | 'video' | 'raw', kind: string, deliveryType: 'upload' | 'authenticated' | 'private'): string {
  if (!configureCloudinary() || deliveryType !== 'upload') return '';
  if (resourceType === 'image') {
    return cloudinary.url(publicId, {
      resource_type: 'image',
      type: deliveryType,
      secure: true,
      width: 480,
      height: 480,
      crop: 'limit',
      fetch_format: 'auto',
      quality: 'auto',
    });
  }
  if (resourceType === 'video' && kind !== 'audio') {
    return cloudinary.url(publicId, {
      resource_type: 'video',
      type: deliveryType,
      secure: true,
      format: 'jpg',
      width: 640,
      height: 360,
      crop: 'fill',
      start_offset: '1',
      quality: 'auto',
    });
  }
  return '';
}

function getLocalStorageStats(uploadDir: string) {
  let fileCount = 0;
  let totalBytes = 0;
  let images = 0;
  let videos = 0;
  let audio = 0;
  let docs = 0;
  try {
    const entries = fs.readdirSync(uploadDir);
    for (const entry of entries) {
      const full = path.join(uploadDir, entry);
      if (!full.startsWith(uploadDir + path.sep)) continue;
      const st = fs.statSync(full);
      if (!st.isFile()) continue;
      fileCount += 1;
      totalBytes += st.size;
      const ext = path.extname(entry).toLowerCase();
      if (['.jpg', '.jpeg', '.png', '.webp', '.gif', '.avif'].includes(ext)) images += 1;
      else if (['.mp4', '.webm', '.mov'].includes(ext)) videos += 1;
      else if (['.mp3', '.m4a', '.ogg', '.wav', '.aac'].includes(ext)) audio += 1;
      else if (ext === '.pdf') docs += 1;
    }
  } catch {
    // Directory may be empty
  }
  return { fileCount, totalBytes, images, videos, audio, docs };
}

export function registerMediaEngineRoutes(app: import('express').Express, publicUploadDir: string) {
  const tempUploadDir = path.join(path.dirname(publicUploadDir), 'tmp');
  fs.mkdirSync(tempUploadDir, { recursive: true });
  const proxyUpload = multer({
    storage: multer.diskStorage({
      destination: (_req, _file, cb) => cb(null, tempUploadDir),
      filename: (_req, file, cb) => {
        const resolvedMime = resolveMimeType(file.mimetype, file.originalname);
        const ext = MIME_TO_EXT[resolvedMime] || path.extname(file.originalname || '').toLowerCase().replace(/[^a-z0-9.]/g, '') || '.bin';
        cb(null, `tmp_${crypto.randomUUID()}${ext.slice(0, 10)}`);
      },
    }),
    limits: { fileSize: 120 * 1024 * 1024 },
  });

  // Public provider capability summary (never exposes secret values)
  app.get('/api/media/config', (_req, res) => {
    res.json({
      activeProvider: isCloudinaryConfigured() ? 'cloudinary' : 'local',
      providers: {
        cloudinary: isCloudinaryConfigured(),
        backblazeB2: isBackblazeConfigured(),
        mux: isMuxConfigured(),
        localFallback: true,
      },
      limits: currentLimits,
    });
  });

  // 0. Authenticated server-side media upload proxy (handles large video/audio without browser CORS issues,
  //    uploads to Cloudinary server-to-server, and falls back gracefully to persistent local disk if needed)
  app.post('/api/media/upload', async (req: Request, res: Response) => {
    const ip = req.ip || 'unknown';
    if (!allowMediaRate(`proxy:${ip}`, 40)) {
      return res.status(429).json({ error: 'Too many upload requests. Please slow down.' });
    }

    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }

    if (!user.emailVerified) {
      return res.status(403).json({ error: 'Please verify your email address before uploading media.' });
    }

    proxyUpload.single('file')(req, res, async (multerErr) => {
      if (multerErr) {
        const code = (multerErr as { code?: string }).code;
        if (code === 'LIMIT_FILE_SIZE') {
          return res.status(413).json({ error: 'File exceeds the 120 MB maximum upload size.' });
        }
        return res.status(400).json({ error: multerErr.message || 'Upload rejected' });
      }

      const file = req.file;
      if (!file) {
        return res.status(400).json({ error: 'No file provided' });
      }

      const cleanupTemp = () => {
        try {
          if (fs.existsSync(file.path)) fs.unlinkSync(file.path);
        } catch {
          // ignore temp cleanup errors
        }
      };

      const rawCategory = String(req.body?.category || 'post');
      const category = (MEDIA_CATEGORIES as readonly string[]).includes(rawCategory)
        ? (rawCategory as MediaCategory)
        : 'post';
      const rawVisibility = String(req.body?.visibility || 'public');
      const visibility: 'public' | 'followers' | 'private' =
        rawVisibility === 'followers' || rawVisibility === 'private' ? rawVisibility : 'public';
      const originalFilename = path.basename(String(req.body?.filename || file.originalname || 'upload.bin')).slice(0, 160);
      const mimeType = resolveMimeType(file.mimetype || String(req.body?.mimeType || ''), originalFilename);

      if (category === 'sticker' && !user.isAdmin) {
        cleanupTemp();
        return res.status(403).json({ error: 'Only administrators can upload official sticker packs.' });
      }

      let meta;
      try {
        meta = classifyMime(mimeType);
      } catch (err) {
        cleanupTemp();
        return res.status(400).json({ error: err instanceof Error ? err.message : 'Unsupported file type' });
      }

      if (file.size > meta.maxBytes) {
        cleanupTemp();
        const mb = Math.round(meta.maxBytes / (1024 * 1024));
        return res.status(413).json({ error: `File exceeds the ${mb} MB limit for ${meta.kind} uploads.` });
      }

      const shouldTryCloudinary =
        configureCloudinary() &&
        meta.kind !== 'doc' &&
        (meta.kind !== 'video' || currentLimits.allowCloudinaryVideo);

      if (shouldTryCloudinary) {
        const folder = `nenowa/${category}/${user.uid}`;
        const deliveryType: 'upload' | 'authenticated' = visibility === 'private' ? 'authenticated' : 'upload';
        try {
          const uploadOpts = {
            resource_type: meta.resourceType,
            folder,
            type: deliveryType,
            overwrite: false,
            unique_filename: true,
          };

          const result = (
            file.size > 20 * 1024 * 1024 && meta.resourceType === 'video'
              ? await cloudinary.uploader.upload_large(file.path, {
                  ...uploadOpts,
                  chunk_size: 6 * 1024 * 1024,
                })
              : await cloudinary.uploader.upload(file.path, uploadOpts)
          ) as {
            public_id: string;
            asset_id?: string;
            resource_type: 'image' | 'video' | 'raw';
            type?: 'upload' | 'authenticated' | 'private';
            format?: string;
            bytes?: number;
            width?: number;
            height?: number;
            duration?: number;
            secure_url: string;
          };

          cleanupTemp();

          const resType = result.resource_type || meta.resourceType;
          const delType = result.type || deliveryType;
          const optimizedUrl =
            delType === 'authenticated' || visibility === 'private'
              ? cloudinary.url(result.public_id, {
                  resource_type: resType,
                  type: delType,
                  secure: true,
                  sign_url: true,
                  expires_at: Math.floor(Date.now() / 1000) + 600,
                })
              : buildOptimizedUrl(result.public_id, resType, delType, {
                  format: result.format,
                  kind: meta.kind,
                }) || result.secure_url;
          const thumbnailUrl = buildThumbnailUrl(result.public_id, resType, meta.kind, delType);

          return res.json({
            verified: true,
            provider: 'cloudinary',
            cloudinaryPublicId: result.public_id,
            cloudinaryAssetId: result.asset_id || '',
            resourceType: resType,
            deliveryType: delType,
            mediaCategory: category,
            originalFilename,
            mimeType,
            fileSize: result.bytes || file.size,
            width: result.width || 0,
            height: result.height || 0,
            duration: typeof result.duration === 'number' ? Math.round(result.duration * 10) / 10 : 0,
            secureUrl: optimizedUrl,
            thumbnailUrl,
            visibility,
          });
        } catch (cldErr) {
          console.error('Cloudinary proxy upload failed, falling back to local storage:', cldErr);
        }
      }

      // Graceful persistent local disk fallback
      const ext = MIME_TO_EXT[mimeType] || '.bin';
      const localName = `${crypto.randomUUID()}${ext}`;
      const targetPath = path.resolve(publicUploadDir, localName);
      if (!targetPath.startsWith(publicUploadDir + path.sep)) {
        cleanupTemp();
        return res.status(500).json({ error: 'Invalid upload destination path' });
      }
      try {
        fs.copyFileSync(file.path, targetPath);
        cleanupTemp();
        const url = `/api/media/${encodeURIComponent(localName)}`;
        return res.json({
          verified: true,
          provider: 'local',
          cloudinaryPublicId: localName,
          cloudinaryAssetId: '',
          resourceType: meta.resourceType,
          deliveryType: 'upload',
          mediaCategory: category,
          originalFilename,
          mimeType,
          fileSize: file.size,
          width: 0,
          height: 0,
          duration: 0,
          secureUrl: url,
          thumbnailUrl: meta.kind === 'image' ? url : '',
          visibility,
        });
      } catch (saveErr) {
        cleanupTemp();
        console.error('Local fallback save error:', saveErr);
        return res.status(500).json({ error: 'Unable to persist uploaded media file.' });
      }
    });
  });

  // 1. Server-side signed upload authorization
  app.post('/api/media/sign-upload', async (req: Request, res: Response) => {
    const ip = req.ip || 'unknown';
    if (!allowMediaRate(`sign:${ip}`, 40)) {
      return res.status(429).json({ error: 'Too many upload requests. Please slow down.' });
    }

    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }

    if (!user.emailVerified) {
      return res.status(403).json({ error: 'Please verify your email address before uploading media.' });
    }

    const parsed = signUploadSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid upload request parameters' });
    }

    const { category, mimeType: rawMime, originalFilename, fileSize, visibility } = parsed.data;
    const mimeType = resolveMimeType(rawMime, originalFilename);

    // Restrict sticker uploads to verified admins
    if (category === 'sticker' && !user.isAdmin) {
      return res.status(403).json({ error: 'Only administrators can upload official sticker packs.' });
    }

    let meta;
    try {
      meta = classifyMime(mimeType);
    } catch (err) {
      return res.status(400).json({ error: err instanceof Error ? err.message : 'Unsupported file type' });
    }

    if (fileSize > meta.maxBytes) {
      const mb = Math.round(meta.maxBytes / (1024 * 1024));
      return res.status(413).json({ error: `File exceeds the ${mb} MB limit for ${meta.kind} uploads.` });
    }

    // If Cloudinary isn't configured or video routed to local/B2 fallback
    const useCloudinary =
      isCloudinaryConfigured() &&
      meta.kind !== 'doc' &&
      (meta.kind !== 'video' || currentLimits.allowCloudinaryVideo);

    if (!useCloudinary) {
      return res.json({
        provider: 'local',
        configured: isCloudinaryConfigured(),
        uploadUrl: '/api/upload',
        resourceType: meta.resourceType,
        kind: meta.kind,
        deliveryType: 'upload',
        limits: currentLimits,
        notice: isCloudinaryConfigured()
          ? 'Document/large file routed to persistent fallback storage.'
          : 'Cloudinary credentials are not configured yet; using persistent server storage.',
      });
    }

    configureCloudinary();
    const timestamp = Math.round(Date.now() / 1000);
    // Restricted user-scoped folder (never administrator-controlled folders)
    const folder = `nenowa/${category}/${user.uid}`;
    const deliveryType = visibility === 'private' ? 'authenticated' : 'upload';

    const paramsToSign: Record<string, string | number | boolean> = {
      timestamp,
      folder,
      overwrite: false,
      unique_filename: true,
    };

    if (meta.allowedFormats?.length) {
      paramsToSign.allowed_formats = meta.allowedFormats.join(',');
    }
    if (deliveryType === 'authenticated') {
      paramsToSign.type = 'authenticated';
    }

    const cloudName = getTrimmedEnv('CLOUDINARY_CLOUD_NAME');
    const apiKey = getTrimmedEnv('CLOUDINARY_API_KEY');
    const apiSecret = getTrimmedEnv('CLOUDINARY_API_SECRET');

    const signature = cloudinary.utils.api_sign_request(paramsToSign, apiSecret);
    const uploadUrl = `https://api.cloudinary.com/v1_1/${encodeURIComponent(cloudName)}/${meta.resourceType}/upload`;

    return res.json({
      provider: 'cloudinary',
      configured: true,
      uploadUrl,
      cloudName,
      apiKey,
      signature,
      timestamp,
      folder,
      resourceType: meta.resourceType,
      kind: meta.kind,
      deliveryType,
      overwrite: false,
      uniqueFilename: true,
      allowedFormats: meta.allowedFormats?.join(',') || '',
    });
  });

  // 2. Verify direct-to-Cloudinary upload & ownership before metadata persistence
  app.post('/api/media/verify', async (req: Request, res: Response) => {
    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }

    if (!configureCloudinary()) {
      return res.status(503).json({ error: 'Cloudinary is not configured on this server.' });
    }

    const parsed = verifyAssetSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid verification payload' });
    }

    const { publicId, resourceType, deliveryType, category, originalFilename, mimeType, visibility } =
      parsed.data;

    try {
      assertFolderOwnership(publicId, user.uid, user.isAdmin);
    } catch (err) {
      return res.status(403).json({ error: err instanceof Error ? err.message : 'Forbidden' });
    }

    try {
      const resource = (await cloudinary.api.resource(publicId, {
        resource_type: resourceType,
        type: deliveryType,
      })) as {
        public_id: string;
        asset_id?: string;
        resource_type: 'image' | 'video' | 'raw';
        type: 'upload' | 'authenticated' | 'private';
        format?: string;
        bytes?: number;
        width?: number;
        height?: number;
        duration?: number;
        secure_url: string;
      };

      const kind = mimeType.toLowerCase().startsWith('audio/')
        ? 'audio'
        : resource.resource_type === 'video'
          ? 'video'
          : resource.resource_type === 'image'
            ? 'image'
            : 'doc';

      const optimizedUrl =
        deliveryType === 'authenticated' || visibility === 'private'
          ? cloudinary.url(resource.public_id, {
              resource_type: resource.resource_type,
              type: resource.type,
              secure: true,
              sign_url: true,
              expires_at: Math.floor(Date.now() / 1000) + 600,
            })
          : buildOptimizedUrl(resource.public_id, resource.resource_type, resource.type, {
              format: resource.format,
              kind,
            }) || resource.secure_url;

      const thumbnailUrl = buildThumbnailUrl(resource.public_id, resource.resource_type, kind, resource.type);

      return res.json({
        verified: true,
        provider: 'cloudinary',
        cloudinaryPublicId: resource.public_id,
        cloudinaryAssetId: resource.asset_id || '',
        resourceType: resource.resource_type,
        deliveryType: resource.type,
        mediaCategory: category,
        originalFilename: originalFilename.slice(0, 160),
        mimeType: mimeType.slice(0, 120),
        fileSize: resource.bytes || 0,
        width: resource.width || 0,
        height: resource.height || 0,
        duration: typeof resource.duration === 'number' ? Math.round(resource.duration * 10) / 10 : 0,
        secureUrl: optimizedUrl,
        thumbnailUrl,
        visibility,
      });
    } catch (err) {
      console.error('Cloudinary verify error:', err);
      return res.status(404).json({ error: 'Uploaded asset could not be verified on Cloudinary.' });
    }
  });

  // 3. Short-lived signed URL for private/authenticated assets
  app.post('/api/media/signed-url', async (req: Request, res: Response) => {
    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }

    if (!configureCloudinary()) {
      return res.status(503).json({ error: 'Cloudinary is not configured.' });
    }

    const parsed = signedUrlSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid signed URL request' });
    }

    const { publicId, resourceType, deliveryType, expiresInSeconds } = parsed.data;
    try {
      assertFolderOwnership(publicId, user.uid, user.isAdmin);
    } catch (err) {
      return res.status(403).json({ error: err instanceof Error ? err.message : 'Forbidden' });
    }

    const expiresAt = Math.floor(Date.now() / 1000) + expiresInSeconds;
    const url = cloudinary.url(publicId, {
      resource_type: resourceType,
      type: deliveryType,
      secure: true,
      sign_url: true,
      expires_at: expiresAt,
    });
    return res.json({ url, expiresAt });
  });

  // 4. Verified user/owner deletion of media asset
  app.delete('/api/media/asset', async (req: Request, res: Response) => {
    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }

    const parsed = adminDeleteSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid deletion request' });
    }

    const { provider, publicId, resourceType, deliveryType } = parsed.data;

    if (provider === 'cloudinary') {
      if (!configureCloudinary()) {
        return res.status(503).json({ error: 'Cloudinary is not configured.' });
      }
      try {
        assertFolderOwnership(publicId, user.uid, user.isAdmin);
      } catch (err) {
        return res.status(403).json({ error: err instanceof Error ? err.message : 'Forbidden' });
      }
      try {
        const result = (await cloudinary.uploader.destroy(publicId, {
          resource_type: resourceType,
          type: deliveryType,
          invalidate: true,
        })) as { result?: string };
        return res.json({ deleted: result.result === 'ok' || result.result === 'not found', result: result.result });
      } catch (err) {
        console.error('Cloudinary destroy error:', err);
        return res.status(500).json({ error: 'Failed to delete asset from Cloudinary.' });
      }
    }

    // Local persistent storage deletion requires admin privileges since UUID filenames carry no UID path segment
    if (!user.isAdmin) {
      return res.status(403).json({ error: 'Only administrators can permanently unlink local fallback files.' });
    }
    if (!/^[a-zA-Z0-9._-]+$/.test(publicId)) {
      return res.status(400).json({ error: 'Invalid local filename' });
    }
    const resolved = path.resolve(publicUploadDir, publicId);
    if (!resolved.startsWith(publicUploadDir + path.sep)) {
      return res.status(403).json({ error: 'Forbidden' });
    }
    try {
      if (fs.existsSync(resolved)) fs.unlinkSync(resolved);
      return res.json({ deleted: true });
    } catch {
      return res.status(500).json({ error: 'Failed to remove local media file' });
    }
  });

  // 5. Verified Cloudinary Webhook endpoint
  app.post('/api/webhooks/cloudinary', (req: Request, res: Response) => {
    if (!configureCloudinary()) {
      return res.status(503).json({ error: 'Cloudinary not configured' });
    }
    const signature = req.header('X-Cld-Signature') || '';
    const timestamp = Number(req.header('X-Cld-Timestamp') || 0);
    if (!signature || !timestamp) {
      return res.status(400).json({ error: 'Missing webhook signature headers' });
    }
    try {
      const valid = cloudinary.utils.verifyNotificationSignature(
        JSON.stringify(req.body || {}),
        timestamp,
        signature,
      );
      if (!valid) {
        return res.status(401).json({ error: 'Invalid Cloudinary webhook signature' });
      }
      return res.json({ ok: true });
    } catch {
      return res.status(401).json({ error: 'Webhook verification failed' });
    }
  });

  // 6. Admin Storage Stats (REAL Cloudinary Usage API + real local disk usage)
  app.get('/api/admin/storage/stats', async (req: Request, res: Response) => {
    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }
    if (!user.isAdmin) {
      return res.status(403).json({ error: 'Administrator access required' });
    }

    const localStats = getLocalStorageStats(publicUploadDir);
    const providers = {
      cloudinary: isCloudinaryConfigured(),
      backblazeB2: isBackblazeConfigured(),
      mux: isMuxConfigured(),
    };

    if (!configureCloudinary()) {
      return res.json({
        configured: false,
        provider: 'local',
        providers,
        limits: currentLimits,
        local: localStats,
        cloudinary: null,
        warnings: [
          'Cloudinary credentials (CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET) are not configured yet. Showing real local fallback storage metrics.',
        ],
      });
    }

    try {
      const usage = (await Promise.race([
        cloudinary.api.usage(),
        new Promise<never>((_, reject) =>
          setTimeout(() => reject(new Error('Cloudinary Usage API timed out after 10s.')), 10_000),
        ),
      ])) as {
        plan?: string;
        last_updated?: string;
        objects?: { usage?: number };
        storage?: { usage?: number; limit?: number; credits_usage?: number; used_percent?: number };
        bandwidth?: { usage?: number; limit?: number; credits_usage?: number; used_percent?: number };
        transformations?: { usage?: number; limit?: number; credits_usage?: number; used_percent?: number };
        credits?: { usage?: number; limit?: number; used_percent?: number };
      };

      const warnings: string[] = [];
      const creditPct = Number(usage.credits?.used_percent ?? 0);
      if (creditPct >= 90) {
        warnings.push(`Critical: Cloudinary monthly credit usage is at ${creditPct.toFixed(1)}%.`);
      } else if (creditPct >= currentLimits.warningThresholdPct) {
        warnings.push(`Warning: Cloudinary monthly credit usage (${creditPct.toFixed(1)}%) reached your ${currentLimits.warningThresholdPct}% threshold.`);
      }

      return res.json({
        configured: true,
        provider: 'cloudinary',
        providers,
        limits: currentLimits,
        local: localStats,
        cloudinary: {
          plan: usage.plan || 'Unknown',
          lastUpdated: usage.last_updated || '',
          totalObjects: Number(usage.objects?.usage ?? 0),
          storageBytes: Number(usage.storage?.usage ?? 0),
          storageLimitBytes: Number(usage.storage?.limit ?? 0),
          storageCredits: Number(usage.storage?.credits_usage ?? 0),
          bandwidthBytes: Number(usage.bandwidth?.usage ?? 0),
          bandwidthLimitBytes: Number(usage.bandwidth?.limit ?? 0),
          bandwidthCredits: Number(usage.bandwidth?.credits_usage ?? 0),
          transformations: Number(usage.transformations?.usage ?? 0),
          transformationsLimit: Number(usage.transformations?.limit ?? 0),
          transformationsCredits: Number(usage.transformations?.credits_usage ?? 0),
          creditsUsed: Number(usage.credits?.usage ?? 0),
          creditsLimit: Number(usage.credits?.limit ?? 0),
          creditsUsedPct: creditPct,
        },
        warnings,
      });
    } catch (err) {
      const detail = extractCloudinaryErrorMessage(err);
      console.error('Cloudinary usage API error:', detail);
      return res.json({
        configured: true,
        provider: 'cloudinary',
        providers,
        limits: currentLimits,
        local: localStats,
        cloudinary: null,
        error: `Cloudinary Usage API unavailable: ${detail}`,
        warnings: [
          'Live Cloudinary account metrics could not be loaded right now. Check that your CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET match your Cloudinary dashboard.',
        ],
      });
    }
  });

  // 7. Admin Upload Limits Update
  app.put('/api/admin/storage/limits', async (req: Request, res: Response) => {
    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Unauthorized' });
    }
    if (!user.isAdmin) {
      return res.status(403).json({ error: 'Administrator access required' });
    }
    const parsed = limitsSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid limit values' });
    }
    currentLimits = { ...currentLimits, ...parsed.data };
    return res.json({ limits: currentLimits });
  });
}
