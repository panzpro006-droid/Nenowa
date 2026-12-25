import {
  collection,
  doc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore';
import { makeSafeId, safeHref } from '../lib/assets';
import { auth, db, handleFirestoreError, OperationType } from '../lib/firebase';
import type {
  MediaCategory,
  MediaFile,
  StorageLimits,
  StorageStatsResponse,
  UserProfile,
} from '../lib/types';
import { writeAuditLog } from './nenowaService';

export interface UploadMediaOptions {
  category: MediaCategory;
  visibility?: 'public' | 'followers' | 'private';
  filename?: string;
  relatedEntityType?: string;
  relatedEntityId?: string;
  allowDuplicate?: boolean;
  onProgress?: (percent: number) => void;
}

export interface UploadMediaResult {
  url: string;
  thumbnailUrl: string;
  originalName: string;
  mime: string;
  size: number;
  mediaFile: MediaFile;
  deduplicated?: boolean;
}

async function getBearerToken(): Promise<string> {
  const user = auth.currentUser;
  if (!user) throw new Error('Please sign in to upload or manage media.');
  return user.getIdToken();
}

async function computeSha256(file: Blob): Promise<string> {
  try {
    if (!globalThis.crypto?.subtle) return '';
    // Avoid hashing huge videos synchronously in browser (> 30 MB)
    if (file.size > 30 * 1024 * 1024) return '';
    const buf = await file.arrayBuffer();
    const digest = await crypto.subtle.digest('SHA-256', buf);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  } catch {
    return '';
  }
}

const EXT_MIME_MAP: Record<string, string> = {
  jpg: 'image/jpeg',
  jpeg: 'image/jpeg',
  png: 'image/png',
  webp: 'image/webp',
  gif: 'image/gif',
  avif: 'image/avif',
  mp4: 'video/mp4',
  m4v: 'video/x-m4v',
  webm: 'video/webm',
  mov: 'video/quicktime',
  mkv: 'video/x-matroska',
  '3gp': 'video/3gpp',
  ogv: 'video/ogg',
  mp3: 'audio/mpeg',
  m4a: 'audio/mp4',
  aac: 'audio/aac',
  wav: 'audio/wav',
  ogg: 'audio/ogg',
  opus: 'audio/opus',
  flac: 'audio/flac',
  pdf: 'application/pdf',
};

function inferMimeType(file: File | Blob, filename: string): string {
  const raw = (file.type || '').split(';')[0].trim().toLowerCase();
  if (raw && raw !== 'application/octet-stream') return raw;
  const ext = filename.includes('.') ? filename.split('.').pop()!.toLowerCase() : '';
  if (ext && EXT_MIME_MAP[ext]) {
    if (ext === 'webm' && /voice|audio|sound|note/i.test(filename)) return 'audio/webm';
    return EXT_MIME_MAP[ext];
  }
  return 'application/octet-stream';
}

function isNetworkFailure(err: unknown): boolean {
  const msg = err instanceof Error ? err.message : String(err);
  return /failed to fetch|network|timeout|aborted|load failed|cors/i.test(msg);
}

function xhrUpload(
  url: string,
  formData: FormData,
  onProgress?: (percent: number) => void,
  headers?: Record<string, string>,
): Promise<{ status: number; json: Record<string, unknown> }> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', url, true);
    xhr.timeout = 5 * 60 * 1000; // 5 minutes for large video/audio uploads
    if (headers) {
      for (const [k, v] of Object.entries(headers)) {
        xhr.setRequestHeader(k, v);
      }
    }
    xhr.upload.onprogress = (ev) => {
      if (ev.lengthComputable && onProgress) {
        onProgress(Math.min(99, Math.round((ev.loaded / ev.total) * 100)));
      }
    };
    xhr.onload = () => {
      try {
        const parsed = JSON.parse(xhr.responseText || '{}') as Record<string, unknown>;
        resolve({ status: xhr.status, json: parsed });
      } catch {
        resolve({
          status: xhr.status,
          json: {
            error:
              xhr.status === 413
                ? 'This file is too large for the upload limit.'
                : `Upload failed with status ${xhr.status}.`,
          },
        });
      }
    };
    xhr.ontimeout = () => reject(new Error('Upload timed out. Check your connection and try a smaller file.'));
    xhr.onerror = () => reject(new Error('Network interruption during upload. Please retry.'));
    xhr.onabort = () => reject(new Error('Upload was cancelled.'));
    xhr.send(formData);
  });
}

async function findExistingDuplicate(
  ownerId: string,
  sha256: string,
  category: MediaCategory,
): Promise<MediaFile | null> {
  if (!sha256) return null;
  try {
    const q = query(
      collection(db, 'mediaFiles'),
      where('ownerId', '==', ownerId),
      where('sha256', '==', sha256),
      where('mediaCategory', '==', category),
      where('uploadStatus', '==', 'ready'),
      limit(1),
    );
    const snap = await getDocs(q);
    if (snap.empty) return null;
    return snap.docs[0].data() as MediaFile;
  } catch {
    return null;
  }
}

export async function recordMediaMetadata(media: MediaFile): Promise<void> {
  try {
    await setDoc(doc(db, 'mediaFiles', media.id), {
      ...media,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `mediaFiles/${media.id}`);
  }
}

/**
 * Centralized NENOWA Media Engine upload pipeline:
 * 1. Authenticates with Firebase ID token.
 * 2. Computes SHA-256 hash to prevent duplicate uploads (for files <= 30 MB).
 * 3. Requests signed upload authorization from backend (/api/media/sign-upload).
 * 4. Uploads directly to Cloudinary with live progress, OR falls back to /api/upload
 *    if Cloudinary credentials aren't configured yet.
 * 5. Verifies uploaded asset & ownership on backend (/api/media/verify).
 * 6. Saves canonical MediaFile record in Firestore (`mediaFiles`).
 */
export async function uploadMedia(
  file: File | Blob,
  opts: UploadMediaOptions,
): Promise<UploadMediaResult> {
  const user = auth.currentUser;
  const originalName = (
    opts.filename ||
    (file instanceof File ? file.name : 'upload.bin')
  )
    .replace(/[^\w.\- ()]/g, '_')
    .slice(0, 160);
  const mime = inferMimeType(file, originalName);
  const visibility = opts.visibility || 'public';
  const mediaId = makeSafeId('med');

  opts.onProgress?.(2);

  // Guest fallback for non-authenticated legacy calls (server still validates MIME/size)
  if (!user) {
    const form = new FormData();
    form.append('file', file, originalName);
    const { status, json } = await xhrUpload('/api/upload', form, opts.onProgress);
    if (status < 200 || status >= 300) {
      throw new Error(String(json.error || 'Upload failed'));
    }
    opts.onProgress?.(100);
    const url = String(json.url || '');
    const mediaFile: MediaFile = {
      id: mediaId,
      ownerId: 'anonymous',
      provider: 'local',
      resourceType: mime.startsWith('video/') || mime.startsWith('audio/') ? 'video' : mime.startsWith('image/') ? 'image' : 'raw',
      deliveryType: 'upload',
      mediaCategory: opts.category,
      originalFilename: originalName,
      mimeType: mime,
      fileSize: Number(json.size || file.size),
      secureUrl: url,
      visibility,
      uploadStatus: 'ready',
    };
    return {
      url,
      thumbnailUrl: mime.startsWith('image/') ? url : '',
      originalName,
      mime,
      size: mediaFile.fileSize,
      mediaFile,
    };
  }

  // Step 1: Deduplication check (saves Cloudinary credits & storage)
  const sha256 = await computeSha256(file);
  if (sha256 && !opts.allowDuplicate) {
    const dup = await findExistingDuplicate(user.uid, sha256, opts.category);
    if (dup && dup.secureUrl && dup.visibility === visibility) {
      opts.onProgress?.(100);
      return {
        url: dup.secureUrl,
        thumbnailUrl: dup.thumbnailUrl || '',
        originalName: dup.originalFilename,
        mime: dup.mimeType,
        size: dup.fileSize,
        mediaFile: dup,
        deduplicated: true,
      };
    }
  }

  const uploadViaServerProxy = async (bearerToken: string): Promise<UploadMediaResult> => {
    const proxyForm = new FormData();
    proxyForm.append('file', file, originalName);
    proxyForm.append('category', opts.category);
    proxyForm.append('visibility', visibility);
    proxyForm.append('filename', originalName);
    proxyForm.append('mimeType', mime);

    const up = await xhrUpload(
      '/api/media/upload',
      proxyForm,
      (p) => opts.onProgress?.(Math.min(95, 5 + Math.round(p * 0.9))),
      { Authorization: `Bearer ${bearerToken}` },
    );
    if (up.status < 200 || up.status >= 300) {
      throw new Error(String(up.json.error || 'Server upload failed. Please retry.'));
    }

    const provider = up.json.provider === 'cloudinary' ? 'cloudinary' : 'local';
    const resourceType = (up.json.resourceType as 'image' | 'video' | 'raw') ||
      (mime.startsWith('video/') || mime.startsWith('audio/') ? 'video' : mime.startsWith('image/') ? 'image' : 'raw');

    const mediaFile: MediaFile = {
      id: mediaId,
      ownerId: user.uid,
      provider,
      cloudinaryPublicId: String(up.json.cloudinaryPublicId || ''),
      cloudinaryAssetId: String(up.json.cloudinaryAssetId || ''),
      resourceType,
      deliveryType: (up.json.deliveryType as 'upload' | 'authenticated' | 'private') || 'upload',
      mediaCategory: opts.category,
      originalFilename: originalName,
      mimeType: String(up.json.mimeType || mime),
      fileSize: Number(up.json.fileSize || file.size),
      width: Number(up.json.width || 0),
      height: Number(up.json.height || 0),
      duration: Number(up.json.duration || 0),
      sha256,
      secureUrl: String(up.json.secureUrl || ''),
      thumbnailUrl: String(up.json.thumbnailUrl || ''),
      visibility,
      uploadStatus: 'ready',
      relatedEntityType: opts.relatedEntityType || '',
      relatedEntityId: opts.relatedEntityId || '',
    };

    await recordMediaMetadata(mediaFile);
    opts.onProgress?.(100);

    return {
      url: mediaFile.secureUrl,
      thumbnailUrl: mediaFile.thumbnailUrl || '',
      originalName,
      mime: mediaFile.mimeType,
      size: mediaFile.fileSize,
      mediaFile,
    };
  };

  // Step 2: Request signed upload authorization
  let token = '';
  let authData: Record<string, unknown> = {};
  let signNetworkError: unknown = null;
  try {
    token = await getBearerToken();
    const signRes = await fetch('/api/media/sign-upload', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        category: opts.category,
        mimeType: mime,
        fileSize: file.size,
        originalFilename: originalName,
        visibility,
      }),
    });
    authData = (await signRes.json().catch(() => ({}))) as Record<string, unknown>;
    if (!signRes.ok) {
      // Only abort immediately on explicit client validation/auth errors
      if ([400, 401, 403, 413].includes(signRes.status)) {
        throw new Error(String(authData.error || 'Upload authorization denied'));
      }
      signNetworkError = new Error(String(authData.error || 'Sign-upload unavailable'));
    }
  } catch (err) {
    if (isNetworkFailure(err) && token) {
      signNetworkError = err;
    } else {
      const msg = err instanceof Error ? err.message : 'Upload authorization failed';
      setDoc(doc(db, 'mediaFiles', mediaId), {
        id: mediaId,
        ownerId: user.uid,
        provider: 'cloudinary',
        resourceType: mime.startsWith('video/') || mime.startsWith('audio/') ? 'video' : mime.startsWith('image/') ? 'image' : 'raw',
        deliveryType: visibility === 'private' ? 'authenticated' : 'upload',
        mediaCategory: opts.category,
        originalFilename: originalName,
        mimeType: mime,
        fileSize: file.size,
        sha256,
        secureUrl: '',
        visibility,
        uploadStatus: 'failed',
        errorMessage: msg.slice(0, 380),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      }).catch(() => {});
      throw err;
    }
  }

  // Fallback directly to server-side proxy if sign-upload hit a transient network/server issue
  if (signNetworkError && token) {
    try {
      return await uploadViaServerProxy(token);
    } catch (proxyErr) {
      const msg = proxyErr instanceof Error ? proxyErr.message : 'Upload failed';
      setDoc(doc(db, 'mediaFiles', mediaId), {
        id: mediaId,
        ownerId: user.uid,
        provider: 'local',
        resourceType: mime.startsWith('video/') || mime.startsWith('audio/') ? 'video' : mime.startsWith('image/') ? 'image' : 'raw',
        deliveryType: 'upload',
        mediaCategory: opts.category,
        originalFilename: originalName,
        mimeType: mime,
        fileSize: file.size,
        sha256,
        secureUrl: '',
        visibility,
        uploadStatus: 'failed',
        errorMessage: msg.slice(0, 380),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      }).catch(() => {});
      throw proxyErr;
    }
  }

  // Step 3A: Direct signed upload to Cloudinary (with automatic server-side proxy fallback)
  if (authData.provider === 'cloudinary') {
    const uploadUrl = String(authData.uploadUrl);
    const form = new FormData();
    form.append('file', file, originalName);
    form.append('api_key', String(authData.apiKey));
    form.append('timestamp', String(authData.timestamp));
    form.append('signature', String(authData.signature));
    form.append('folder', String(authData.folder));
    form.append('overwrite', 'false');
    form.append('unique_filename', 'true');
    if (authData.allowedFormats) {
      form.append('allowed_formats', String(authData.allowedFormats));
    }
    if (authData.deliveryType === 'authenticated') {
      form.append('type', 'authenticated');
    }

    try {
      const up = await xhrUpload(uploadUrl, form, (p) => opts.onProgress?.(Math.min(90, 5 + Math.round(p * 0.85))));
      if (up.status < 200 || up.status >= 300) {
        const cldErr = (up.json.error as { message?: string } | undefined)?.message || 'Cloudinary rejected the upload';
        throw new Error(cldErr);
      }

      const publicId = String(up.json.public_id || '');
      const resourceType = String(authData.resourceType || up.json.resource_type || 'image') as 'image' | 'video' | 'raw';
      const deliveryType = String(authData.deliveryType || 'upload') as 'upload' | 'authenticated' | 'private';

      // Step 4: Verify uploaded asset & ownership server-side
      const verifyRes = await fetch('/api/media/verify', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({
          publicId,
          resourceType,
          deliveryType,
          category: opts.category,
          originalFilename: originalName,
          mimeType: mime,
          visibility,
        }),
      });
      const verified = (await verifyRes.json().catch(() => ({}))) as Record<string, unknown>;
      if (!verifyRes.ok) {
        throw new Error(String(verified.error || 'Asset verification failed'));
      }

      const mediaFile: MediaFile = {
        id: mediaId,
        ownerId: user.uid,
        provider: 'cloudinary',
        cloudinaryPublicId: String(verified.cloudinaryPublicId || publicId),
        cloudinaryAssetId: String(verified.cloudinaryAssetId || ''),
        resourceType: (verified.resourceType as 'image' | 'video' | 'raw') || resourceType,
        deliveryType: (verified.deliveryType as 'upload' | 'authenticated' | 'private') || deliveryType,
        mediaCategory: opts.category,
        originalFilename: originalName,
        mimeType: mime,
        fileSize: Number(verified.fileSize || file.size),
        width: Number(verified.width || 0),
        height: Number(verified.height || 0),
        duration: Number(verified.duration || 0),
        sha256,
        secureUrl: String(verified.secureUrl || up.json.secure_url || ''),
        thumbnailUrl: String(verified.thumbnailUrl || ''),
        visibility,
        uploadStatus: 'ready',
        relatedEntityType: opts.relatedEntityType || '',
        relatedEntityId: opts.relatedEntityId || '',
      };

      await recordMediaMetadata(mediaFile);
      opts.onProgress?.(100);

      return {
        url: mediaFile.secureUrl,
        thumbnailUrl: mediaFile.thumbnailUrl || '',
        originalName,
        mime,
        size: mediaFile.fileSize,
        mediaFile,
      };
    } catch (directErr) {
      // Automatically retry through authenticated server-side proxy when direct browser upload
      // fails due to CORS, adblockers, audio codec rejection, or transient network interruption.
      try {
        opts.onProgress?.(8);
        return await uploadViaServerProxy(token);
      } catch (proxyErr) {
        const msg =
          proxyErr instanceof Error
            ? proxyErr.message
            : directErr instanceof Error
              ? directErr.message
              : 'Upload failed';
        setDoc(doc(db, 'mediaFiles', mediaId), {
          id: mediaId,
          ownerId: user.uid,
          provider: 'cloudinary',
          resourceType: (authData.resourceType as 'image' | 'video' | 'raw') || 'image',
          deliveryType: visibility === 'private' ? 'authenticated' : 'upload',
          mediaCategory: opts.category,
          originalFilename: originalName,
          mimeType: mime,
          fileSize: file.size,
          sha256,
          secureUrl: '',
          visibility,
          uploadStatus: 'failed',
          errorMessage: msg.slice(0, 380),
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        }).catch(() => {});
        throw proxyErr;
      }
    }
  }

  // Step 3B: Persistent Express fallback storage (when Cloudinary isn't configured or for PDFs)
  const fallbackForm = new FormData();
  fallbackForm.append('file', file, originalName);
  try {
    const up = await xhrUpload('/api/upload', fallbackForm, (p) => opts.onProgress?.(Math.min(92, 5 + Math.round(p * 0.87))));
    if (up.status < 200 || up.status >= 300) {
      throw new Error(String(up.json.error || 'Upload failed'));
    }

    const url = String(up.json.url || '');
    const resourceType: 'image' | 'video' | 'raw' = mime.startsWith('video/') || mime.startsWith('audio/')
      ? 'video'
      : mime.startsWith('image/')
        ? 'image'
        : 'raw';

    const mediaFile: MediaFile = {
      id: mediaId,
      ownerId: user.uid,
      provider: 'local',
      cloudinaryPublicId: String(up.json.filename || ''),
      cloudinaryAssetId: '',
      resourceType,
      deliveryType: 'upload',
      mediaCategory: opts.category,
      originalFilename: originalName,
      mimeType: mime,
      fileSize: Number(up.json.size || file.size),
      width: 0,
      height: 0,
      duration: 0,
      sha256,
      secureUrl: url,
      thumbnailUrl: resourceType === 'image' ? url : '',
      visibility,
      uploadStatus: 'ready',
      relatedEntityType: opts.relatedEntityType || '',
      relatedEntityId: opts.relatedEntityId || '',
    };

    await recordMediaMetadata(mediaFile);
    opts.onProgress?.(100);

    return {
      url,
      thumbnailUrl: mediaFile.thumbnailUrl || '',
      originalName,
      mime,
      size: mediaFile.fileSize,
      mediaFile,
    };
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'Upload failed';
    setDoc(doc(db, 'mediaFiles', mediaId), {
      id: mediaId,
      ownerId: user.uid,
      provider: 'local',
      resourceType: mime.startsWith('video/') || mime.startsWith('audio/') ? 'video' : mime.startsWith('image/') ? 'image' : 'raw',
      deliveryType: 'upload',
      mediaCategory: opts.category,
      originalFilename: originalName,
      mimeType: mime,
      fileSize: file.size,
      sha256,
      secureUrl: '',
      visibility,
      uploadStatus: 'failed',
      errorMessage: msg.slice(0, 380),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    }).catch(() => {});
    throw err;
  }
}

export async function getSignedMediaUrl(media: MediaFile, expiresInSeconds = 300): Promise<string> {
  if (media.provider !== 'cloudinary' || !media.cloudinaryPublicId) {
    return safeHref(media.secureUrl);
  }
  const token = await getBearerToken();
  const res = await fetch('/api/media/signed-url', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({
      publicId: media.cloudinaryPublicId,
      resourceType: media.resourceType,
      deliveryType: media.deliveryType,
      expiresInSeconds,
    }),
  });
  if (!res.ok) {
    const err = (await res.json().catch(() => ({}))) as { error?: string };
    throw new Error(err.error || 'Unable to authorize private media');
  }
  const data = (await res.json()) as { url: string };
  return data.url;
}

export async function deleteMediaAsset(media: MediaFile, actor?: UserProfile): Promise<void> {
  const token = await getBearerToken();
  const shouldCallServerDelete =
    Boolean(media.cloudinaryPublicId) &&
    (media.provider === 'cloudinary' || (media.provider === 'local' && (actor?.role === 'admin' || actor?.role === 'super_admin')));
  if (shouldCallServerDelete) {
    const res = await fetch('/api/media/asset', {
      method: 'DELETE',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({
        provider: media.provider,
        publicId: media.cloudinaryPublicId,
        resourceType: media.resourceType,
        deliveryType: media.deliveryType,
      }),
    });
    if (!res.ok) {
      const err = (await res.json().catch(() => ({}))) as { error?: string };
      throw new Error(err.error || 'Unable to delete asset from storage');
    }
  }

  try {
    await updateDoc(doc(db, 'mediaFiles', media.id), {
      uploadStatus: 'deleted',
      deletedAt: new Date().toISOString(),
      updatedAt: serverTimestamp(),
    });
    if (actor) {
      await writeAuditLog(
        actor,
        'Deleted media asset',
        'mediaFile',
        media.id,
        `${media.provider}:${media.cloudinaryPublicId || media.originalFilename}`,
      );
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `mediaFiles/${media.id}`);
  }
}

export async function listAllMediaFilesAdmin(max = 200): Promise<MediaFile[]> {
  try {
    const snap = await getDocs(query(collection(db, 'mediaFiles'), limit(max)));
    return snap.docs.map((d) => ({ ...(d.data() as MediaFile), id: d.id }));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'mediaFiles');
  }
}

export async function fetchAdminStorageStats(): Promise<StorageStatsResponse> {
  const token = await getBearerToken();
  const attempt = async () => {
    const res = await fetch('/api/admin/storage/stats', {
      headers: { Authorization: `Bearer ${token}` },
      cache: 'no-store',
    });
    const data = (await res.json().catch(() => ({}))) as StorageStatsResponse & { error?: string };
    if (!res.ok && !data.local) {
      throw new Error(data.error || `Storage status request failed (${res.status}).`);
    }
    return data;
  };
  try {
    return await attempt();
  } catch (err) {
    if (isNetworkFailure(err)) {
      await new Promise((r) => setTimeout(r, 600));
      return await attempt();
    }
    throw err;
  }
}

export async function updateAdminUploadLimits(limits: Partial<StorageLimits>): Promise<StorageLimits> {
  const token = await getBearerToken();
  const res = await fetch('/api/admin/storage/limits', {
    method: 'PUT',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify(limits),
  });
  const data = (await res.json().catch(() => ({}))) as { limits?: StorageLimits; error?: string };
  if (!res.ok || !data.limits) {
    throw new Error(data.error || 'Failed to update upload limits');
  }
  return data.limits;
}

// ---- Optimization & Responsive Delivery Helpers ----
export function getOptimizedImageUrl(
  rawUrl?: string,
  opts: { width?: number; height?: number; crop?: 'fill' | 'limit' | 'thumb' } = {},
): string {
  if (!rawUrl) return '';
  const url = safeHref(rawUrl);
  if (!url.includes('res.cloudinary.com') || !url.includes('/image/upload/')) {
    return url;
  }
  const parts = ['f_auto', 'q_auto'];
  if (opts.width) parts.push(`w_${opts.width}`);
  if (opts.height) parts.push(`h_${opts.height}`);
  if (opts.crop) parts.push(`c_${opts.crop}`);
  const transform = parts.join(',');
  return url.replace('/image/upload/', `/image/upload/${transform}/`);
}

export function normalizeVideoPlaybackUrl(rawUrl?: string): string {
  if (!rawUrl) return '';
  const url = safeHref(rawUrl);
  if (!url) return '';
  if (!url.includes('res.cloudinary.com') || !url.includes('/video/upload/')) {
    return url;
  }
  // Never mutate signed delivery URLs
  if (/\/s--[^/]+--\//.test(url) || url.includes('signature=')) {
    return url;
  }
  const [base, query = ''] = url.split('?');
  const hasMediaExt = /\.(mp4|webm|mov|m4v|mkv|3gp|ogv|mpeg|mp3|m4a|wav|ogg|opus|aac|flac)$/i.test(base);
  if (hasMediaExt) return url;
  return `${base}.mp4${query ? `?${query}` : ''}`;
}

export function getVideoThumbnailUrl(rawUrl?: string, width = 640, height = 360): string {
  if (!rawUrl) return '';
  const url = safeHref(rawUrl);
  if (!url.includes('res.cloudinary.com') || !url.includes('/video/upload/')) {
    return '';
  }
  if (/\/s--[^/]+--\//.test(url) || url.includes('signature=')) {
    return '';
  }
  const [base, query = ''] = url.split('?');
  const transformed = base.replace(
    /\/video\/upload\/(?:q_auto\/)?/,
    `/video/upload/so_1,w_${width},h_${height},c_fill,q_auto/`,
  );
  const withExt = /\.(mp4|webm|mov|m4v|mkv|3gp|ogv|mpeg)$/i.test(transformed)
    ? transformed.replace(/\.(mp4|webm|mov|m4v|mkv|3gp|ogv|mpeg)$/i, '.jpg')
    : `${transformed}.jpg`;
  return `${withExt}${query ? `?${query}` : ''}`;
}

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const i = Math.min(units.length - 1, Math.floor(Math.log(bytes) / Math.log(1024)));
  const val = bytes / Math.pow(1024, i);
  return `${val >= 100 || i === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[i]}`;
}
