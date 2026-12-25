import { useEffect, useRef, useState } from 'react';
import { Eye, EyeOff, Film, Image as ImageIcon, RotateCcw, Save, Upload } from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  CONTROLLABLE_PAGES,
  DEFAULT_HERO_BANNER,
  getHeroOverlayGradient,
  isVideoMediaUrl,
  safeHref,
} from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { HeroBannerOverlay } from '../lib/types';
import {
  getOptimizedImageUrl,
  getVideoThumbnailUrl,
  normalizeVideoPlaybackUrl,
  uploadMedia,
} from '../services/mediaService';
import { savePlatformSettingsBatch } from '../services/nenowaService';
import { MediaUploadProgress } from './MediaUploadProgress';

const CTA_PRESETS = [
  { label: 'Custom URL', value: '' },
  ...CONTROLLABLE_PAGES.map((p) => ({ label: p.label, value: `#${p.id}` })),
];

export function AdminHeroBannerView() {
  const { profile, heroBanner, showToast } = useApp();
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [enabled, setEnabled] = useState(heroBanner.enabled);
  const [imageUrl, setImageUrl] = useState(heroBanner.imageUrl);
  const [mediaType, setMediaType] = useState<'image' | 'video'>(heroBanner.mediaType);
  const [title, setTitle] = useState(heroBanner.title);
  const [subtitle, setSubtitle] = useState(heroBanner.subtitle);
  const [primaryLabel, setPrimaryLabel] = useState(heroBanner.primaryLabel);
  const [primaryHref, setPrimaryHref] = useState(heroBanner.primaryHref);
  const [secondaryLabel, setSecondaryLabel] = useState(heroBanner.secondaryLabel);
  const [secondaryHref, setSecondaryHref] = useState(heroBanner.secondaryHref);
  const [overlayStyle, setOverlayStyle] = useState<HeroBannerOverlay>(heroBanner.overlayStyle);

  const [dragActive, setDragActive] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [uploadError, setUploadError] = useState('');
  const [lastFile, setLastFile] = useState<File | null>(null);
  const [saving, setSaving] = useState(false);
  const [dirty, setDirty] = useState(false);

  // Sync from live Firestore heroBanner when admin hasn't made unsaved local edits
  useEffect(() => {
    if (dirty) return;
    setEnabled(heroBanner.enabled);
    setImageUrl(heroBanner.imageUrl);
    setMediaType(heroBanner.mediaType);
    setTitle(heroBanner.title);
    setSubtitle(heroBanner.subtitle);
    setPrimaryLabel(heroBanner.primaryLabel);
    setPrimaryHref(heroBanner.primaryHref);
    setSecondaryLabel(heroBanner.secondaryLabel);
    setSecondaryHref(heroBanner.secondaryHref);
    setOverlayStyle(heroBanner.overlayStyle);
  }, [heroBanner, dirty]);

  const markDirty = () => {
    if (!dirty) setDirty(true);
  };

  const handleUploadFile = async (file: File) => {
    const isVideo = file.type.startsWith('video/');
    const isImage = file.type.startsWith('image/');
    if (!isImage && !isVideo) {
      setUploadError('Please select an image (JPG, PNG, WebP, GIF, AVIF) or video (MP4, WebM, MOV).');
      return;
    }

    setLastFile(file);
    setUploading(true);
    setUploadError('');
    setUploadProgress(5);
    try {
      const result = await uploadMedia(file, {
        category: 'cover',
        visibility: 'public',
        relatedEntityType: 'hero_banner',
        relatedEntityId: 'main',
        allowDuplicate: true,
        onProgress: (p) => setUploadProgress(p),
      });
      setImageUrl(result.url);
      setMediaType(isVideo || isVideoMediaUrl(result.url) ? 'video' : 'image');
      setDirty(true);
      setUploadProgress(100);
      showToast('Banner media uploaded — click Save Hero Banner to publish');
    } catch (err) {
      const msg = getFriendlyError(err);
      setUploadError(msg);
      showToast(msg);
    } finally {
      setUploading(false);
    }
  };

  const handleSave = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    if (!profile) return;
    if (!title.trim()) {
      showToast('Enter a hero headline before saving.');
      return;
    }
    setSaving(true);
    try {
      const cleanUrl = imageUrl.trim() || DEFAULT_HERO_BANNER.imageUrl;
      const detectedType: 'image' | 'video' =
        mediaType === 'video' || isVideoMediaUrl(cleanUrl) ? 'video' : 'image';
      await savePlatformSettingsBatch(
        {
          hero_banner_enabled: enabled ? 'on' : 'off',
          hero_banner_url: cleanUrl,
          hero_banner_media_type: detectedType,
          hero_banner_title: title.trim(),
          hero_banner_subtitle: subtitle.trim(),
          hero_banner_cta_label: primaryLabel.trim(),
          hero_banner_cta_href: primaryHref.trim() || '#explore',
          hero_banner_secondary_label: secondaryLabel.trim(),
          hero_banner_secondary_href: secondaryHref.trim() || '#messages',
          hero_banner_overlay: overlayStyle,
        },
        profile,
        'Updated hero banner',
        'hero_banner',
      );
      setDirty(false);
      showToast('Hero banner published live');
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSaving(false);
    }
  };

  const handleReset = () => {
    setEnabled(DEFAULT_HERO_BANNER.enabled);
    setImageUrl(DEFAULT_HERO_BANNER.imageUrl);
    setMediaType(DEFAULT_HERO_BANNER.mediaType);
    setTitle(DEFAULT_HERO_BANNER.title);
    setSubtitle(DEFAULT_HERO_BANNER.subtitle);
    setPrimaryLabel(DEFAULT_HERO_BANNER.primaryLabel);
    setPrimaryHref(DEFAULT_HERO_BANNER.primaryHref);
    setSecondaryLabel(DEFAULT_HERO_BANNER.secondaryLabel);
    setSecondaryHref(DEFAULT_HERO_BANNER.secondaryHref);
    setOverlayStyle(DEFAULT_HERO_BANNER.overlayStyle);
    setUploadError('');
    setUploadProgress(0);
    setDirty(true);
    showToast('Default hero values loaded — click Save Hero Banner to apply');
  };

  const previewUrl = safeHref(imageUrl || DEFAULT_HERO_BANNER.imageUrl);
  const effectiveMediaType =
    mediaType === 'video' || isVideoMediaUrl(previewUrl) ? 'video' : 'image';
  const optimizedPreview =
    effectiveMediaType === 'image'
      ? getOptimizedImageUrl(previewUrl, { width: 1400, crop: 'fill' })
      : previewUrl;
  const overlayBg = getHeroOverlayGradient(overlayStyle);

  return (
    <form onSubmit={handleSave} className="space-y-6">
      {/* Live Preview */}
      <section className="space-y-2.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-[#95a7c8]">
            <span>Live Home Banner Preview</span>
            {dirty && (
              <span className="text-amber-300 normal-case font-medium">
                (Unsaved changes)
              </span>
            )}
          </div>
          <button
            type="button"
            onClick={() => {
              setEnabled((v) => !v);
              markDirty();
            }}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-semibold border transition-colors ${
              enabled
                ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300'
                : 'bg-amber-500/15 border-amber-500/40 text-amber-300'
            }`}
          >
            {enabled ? (
              <>
                <Eye className="w-3.5 h-3.5" /> Banner visible on Home
              </>
            ) : (
              <>
                <EyeOff className="w-3.5 h-3.5" /> Banner hidden from Home
              </>
            )}
          </button>
        </div>

        <div
          className={`relative rounded-3xl overflow-hidden border border-[var(--nenowa-line)] min-h-[260px] flex items-end transition-opacity ${
            enabled ? 'opacity-100' : 'opacity-45'
          }`}
        >
          {effectiveMediaType === 'video' ? (
            <video
              key={previewUrl}
              src={normalizeVideoPlaybackUrl(previewUrl)}
              poster={getVideoThumbnailUrl(previewUrl) || undefined}
              autoPlay
              loop
              muted
              playsInline
              className="absolute inset-0 w-full h-full object-cover"
            />
          ) : (
            <img
              src={optimizedPreview}
              alt="Hero banner preview"
              className="absolute inset-0 w-full h-full object-cover"
            />
          )}
          {overlayStyle !== 'none' && (
            <div className="absolute inset-0" style={{ background: overlayBg }} />
          )}
          <div className="relative z-10 p-7 md:p-11 max-w-2xl space-y-4">
            <h2 className="text-3xl md:text-5xl font-extrabold leading-[1.06] tracking-tight whitespace-pre-line [text-wrap:balance]">
              {title || DEFAULT_HERO_BANNER.title}
            </h2>
            {subtitle.trim() && (
              <p className="text-sm md:text-base text-white/80 max-w-lg">
                {subtitle}
              </p>
            )}
            {(primaryLabel.trim() || secondaryLabel.trim()) && (
              <div className="flex flex-wrap items-center gap-3 pt-1">
                {primaryLabel.trim() && (
                  <span className="nenowa-btn px-6 py-2.5 rounded-full text-sm whitespace-nowrap">
                    {primaryLabel}
                  </span>
                )}
                {secondaryLabel.trim() && (
                  <span className="px-6 py-2.5 rounded-full text-sm font-medium bg-white/10 border border-white/15 whitespace-nowrap">
                    {secondaryLabel}
                  </span>
                )}
              </div>
            )}
          </div>
        </div>
      </section>

      {/* Media Upload Panel */}
      <section className="nenowa-surface rounded-2xl p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="font-semibold text-base">Hero Background Media</h3>
            <p className="text-xs text-[var(--nenowa-dim)] mt-0.5">
              Upload a widescreen image (recommended 1920×720) or short looping video via the Media Engine.
            </p>
          </div>
          <span className="inline-flex items-center gap-1.5 text-[11px] font-medium text-[#95a7c8] bg-white/5 border border-white/10 px-2.5 py-1 rounded-full">
            {effectiveMediaType === 'video' ? (
              <>
                <Film className="w-3.5 h-3.5" /> Video background
              </>
            ) : (
              <>
                <ImageIcon className="w-3.5 h-3.5" /> Image background
              </>
            )}
          </span>
        </div>

        <input
          ref={fileInputRef}
          type="file"
          accept="image/jpeg,image/png,image/webp,image/gif,image/avif,video/mp4,video/webm,video/quicktime"
          className="hidden"
          onChange={(e) => {
            const f = e.target.files?.[0];
            e.target.value = '';
            if (f) handleUploadFile(f);
          }}
        />

        <div
          onDragOver={(e) => {
            e.preventDefault();
            setDragActive(true);
          }}
          onDragLeave={() => setDragActive(false)}
          onDrop={(e) => {
            e.preventDefault();
            setDragActive(false);
            const f = e.dataTransfer.files?.[0];
            if (f) handleUploadFile(f);
          }}
          onClick={() => fileInputRef.current?.click()}
          role="button"
          tabIndex={0}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              fileInputRef.current?.click();
            }
          }}
          className={`cursor-pointer rounded-2xl border-2 border-dashed p-7 text-center transition-colors ${
            dragActive
              ? 'border-[#528bff] bg-[#2f5fe0]/15'
              : 'border-[var(--nenowa-line)] bg-black/20 hover:bg-white/5'
          }`}
        >
          <Upload className="w-7 h-7 mx-auto text-[#528bff] mb-2" />
          <div className="text-sm font-semibold">
            {uploading ? 'Uploading banner media...' : 'Drop image or video here, or click to upload'}
          </div>
          <div className="text-xs text-[var(--nenowa-dim)] mt-1">
            Supports JPG, PNG, WebP, GIF, AVIF, MP4, WebM, MOV
          </div>
        </div>

        <MediaUploadProgress
          active={uploading}
          progress={uploadProgress}
          label="Uploading hero banner"
          error={uploadError}
          onRetry={lastFile ? () => handleUploadFile(lastFile) : undefined}
        />

        <div className="grid grid-cols-1 md:grid-cols-[1fr_auto] gap-3 items-end">
          <label className="block space-y-1.5 text-xs">
            <span className="text-[var(--nenowa-dim)]">Or paste direct media URL</span>
            <input
              value={imageUrl}
              onChange={(e) => {
                const next = e.target.value;
                setImageUrl(next);
                setMediaType(isVideoMediaUrl(next) ? 'video' : 'image');
                markDirty();
              }}
              placeholder="https://..."
              className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm font-mono"
            />
          </label>
          <button
            type="button"
            onClick={() => {
              setImageUrl(DEFAULT_HERO_BANNER.imageUrl);
              setMediaType('image');
              markDirty();
            }}
            className="px-4 py-2.5 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/15 border border-white/10 whitespace-nowrap"
          >
            Use default backdrop
          </button>
        </div>
      </section>

      {/* Copy & Buttons */}
      <section className="nenowa-surface rounded-2xl p-6 space-y-4">
        <h3 className="font-semibold text-base">Headline, Description &amp; Buttons</h3>

        <label className="block space-y-1.5 text-sm">
          <span>Headline (supports line breaks)</span>
          <textarea
            rows={2}
            value={title}
            maxLength={140}
            onChange={(e) => {
              setTitle(e.target.value);
              markDirty();
            }}
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
          />
        </label>

        <label className="block space-y-1.5 text-sm">
          <span>Subtitle</span>
          <textarea
            rows={2}
            value={subtitle}
            maxLength={320}
            onChange={(e) => {
              setSubtitle(e.target.value);
              markDirty();
            }}
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
          />
        </label>

        <label className="block space-y-1.5 text-sm max-w-xs">
          <span>Overlay gradient style</span>
          <select
            value={overlayStyle}
            onChange={(e) => {
              setOverlayStyle(e.target.value as HeroBannerOverlay);
              markDirty();
            }}
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
          >
            <option value="brand">Brand gradient (magenta / obsidian)</option>
            <option value="dark">Deep dark scrim</option>
            <option value="subtle">Subtle bottom vignette</option>
            <option value="none">No overlay</option>
          </select>
        </label>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 pt-2 border-t border-[var(--nenowa-line)]/60">
          <div className="space-y-2.5">
            <div className="text-xs font-semibold uppercase tracking-wider text-[#95a7c8]">
              Primary Button
            </div>
            <input
              value={primaryLabel}
              maxLength={40}
              onChange={(e) => {
                setPrimaryLabel(e.target.value);
                markDirty();
              }}
              placeholder="Button label (leave blank to hide)"
              className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
            />
            <div className="flex gap-2">
              <select
                value={CTA_PRESETS.some((p) => p.value === primaryHref) ? primaryHref : ''}
                onChange={(e) => {
                  if (e.target.value) {
                    setPrimaryHref(e.target.value);
                    markDirty();
                  }
                }}
                aria-label="Primary button preset target"
                className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs shrink-0"
              >
                {CTA_PRESETS.map((p) => (
                  <option key={p.label} value={p.value}>
                    {p.label}
                  </option>
                ))}
              </select>
              <input
                value={primaryHref}
                onChange={(e) => {
                  setPrimaryHref(e.target.value);
                  markDirty();
                }}
                placeholder="#explore or https://..."
                className="flex-1 min-w-0 rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs font-mono"
              />
            </div>
          </div>

          <div className="space-y-2.5">
            <div className="text-xs font-semibold uppercase tracking-wider text-[#95a7c8]">
              Secondary Button
            </div>
            <input
              value={secondaryLabel}
              maxLength={40}
              onChange={(e) => {
                setSecondaryLabel(e.target.value);
                markDirty();
              }}
              placeholder="Button label (leave blank to hide)"
              className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
            />
            <div className="flex gap-2">
              <select
                value={CTA_PRESETS.some((p) => p.value === secondaryHref) ? secondaryHref : ''}
                onChange={(e) => {
                  if (e.target.value) {
                    setSecondaryHref(e.target.value);
                    markDirty();
                  }
                }}
                aria-label="Secondary button preset target"
                className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs shrink-0"
              >
                {CTA_PRESETS.map((p) => (
                  <option key={p.label} value={p.value}>
                    {p.label}
                  </option>
                ))}
              </select>
              <input
                value={secondaryHref}
                onChange={(e) => {
                  setSecondaryHref(e.target.value);
                  markDirty();
                }}
                placeholder="#messages or https://..."
                className="flex-1 min-w-0 rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs font-mono"
              />
            </div>
          </div>
        </div>
      </section>

      {/* Actions */}
      <div className="flex flex-wrap items-center gap-3">
        <button
          type="submit"
          disabled={saving || uploading}
          className="nenowa-btn px-6 py-2.5 rounded-full text-sm flex items-center gap-2 disabled:opacity-50"
        >
          <Save className="w-4 h-4" />
          {saving ? 'Saving...' : 'Save Hero Banner'}
        </button>
        <button
          type="button"
          onClick={handleReset}
          disabled={saving || uploading}
          className="px-5 py-2.5 rounded-full text-sm font-medium bg-white/10 hover:bg-white/15 border border-white/10 flex items-center gap-2 disabled:opacity-50"
        >
          <RotateCcw className="w-4 h-4" />
          Reset to defaults
        </button>
      </div>
    </form>
  );
}
