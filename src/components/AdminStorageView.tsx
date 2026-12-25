import { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  Cloud,
  Database,
  Eye,
  Film,
  HardDrive,
  Image as ImageIcon,
  Music,
  RefreshCw,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatRelativeTime, safeHref } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { MediaFile, StorageLimits, StorageStatsResponse } from '../lib/types';
import {
  deleteMediaAsset,
  fetchAdminStorageStats,
  formatBytes,
  getVideoThumbnailUrl,
  listAllMediaFilesAdmin,
  normalizeVideoPlaybackUrl,
  updateAdminUploadLimits,
} from '../services/mediaService';

export function AdminStorageView() {
  const { profile, showToast } = useApp();
  const [stats, setStats] = useState<StorageStatsResponse | null>(null);
  const [assets, setAssets] = useState<MediaFile[]>([]);
  const [loading, setLoading] = useState(true);
  const [statsError, setStatsError] = useState('');

  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('all');
  const [typeFilter, setTypeFilter] = useState('all');
  const [statusFilter, setStatusFilter] = useState('all');

  const [inspecting, setInspecting] = useState<MediaFile | null>(null);
  const [deletingId, setDeletingId] = useState<string | null>(null);

  const [limitsDraft, setLimitsDraft] = useState<StorageLimits>({
    maxImageMB: 10,
    maxVideoMB: 100,
    maxAudioMB: 40,
    maxDocMB: 25,
    warningThresholdPct: 80,
    allowCloudinaryVideo: true,
  });
  const [savingLimits, setSavingLimits] = useState(false);

  const loadAll = async () => {
    setLoading(true);
    setStatsError('');
    try {
      const [s, files] = await Promise.all([
        fetchAdminStorageStats(),
        listAllMediaFilesAdmin(250).catch(() => []),
      ]);
      setStats(s);
      if (s?.limits) setLimitsDraft(s.limits);
      setAssets(files);
    } catch (err) {
      setStatsError(getFriendlyError(err));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!profile?.uid) return;
    loadAll();
  }, [profile?.uid]);

  const computed = useMemo(() => {
    const ready = assets.filter((a) => a.uploadStatus === 'ready');
    const failed = assets.filter((a) => a.uploadStatus === 'failed');
    const deleted = assets.filter((a) => a.uploadStatus === 'deleted');
    const images = ready.filter((a) => a.mimeType.startsWith('image/'));
    const videos = ready.filter((a) => a.mimeType.startsWith('video/'));
    const audio = ready.filter((a) => a.mimeType.startsWith('audio/'));
    const byCategory = new Map<string, { count: number; bytes: number }>();
    for (const a of ready) {
      const cur = byCategory.get(a.mediaCategory) || { count: 0, bytes: 0 };
      byCategory.set(a.mediaCategory, { count: cur.count + 1, bytes: cur.bytes + (a.fileSize || 0) });
    }
    return {
      ready,
      failed,
      deleted,
      images,
      videos,
      audio,
      byCategory: Array.from(byCategory.entries()).sort((a, b) => b[1].bytes - a[1].bytes),
    };
  }, [assets]);

  const filteredAssets = useMemo(() => {
    const q = search.trim().toLowerCase();
    return assets.filter((a) => {
      if (categoryFilter !== 'all' && a.mediaCategory !== categoryFilter) return false;
      if (statusFilter !== 'all' && a.uploadStatus !== statusFilter) return false;
      if (typeFilter !== 'all') {
        if (typeFilter === 'image' && !a.mimeType.startsWith('image/')) return false;
        if (typeFilter === 'video' && !a.mimeType.startsWith('video/')) return false;
        if (typeFilter === 'audio' && !a.mimeType.startsWith('audio/')) return false;
        if (typeFilter === 'raw' && a.resourceType !== 'raw') return false;
      }
      if (!q) return true;
      return (
        a.originalFilename.toLowerCase().includes(q) ||
        (a.cloudinaryPublicId || '').toLowerCase().includes(q) ||
        a.ownerId.toLowerCase().includes(q) ||
        a.mediaCategory.toLowerCase().includes(q)
      );
    });
  }, [assets, search, categoryFilter, typeFilter, statusFilter]);

  const handleDelete = async (media: MediaFile) => {
    if (!profile) return;
    setDeletingId(media.id);
    try {
      await deleteMediaAsset(media, profile);
      showToast('Asset deleted and logged');
      setInspecting(null);
      await loadAll();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setDeletingId(null);
    }
  };

  const handleSaveLimits = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingLimits(true);
    try {
      const updated = await updateAdminUploadLimits(limitsDraft);
      setLimitsDraft(updated);
      showToast('Upload restrictions updated');
      loadAll();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSavingLimits(false);
    }
  };

  const cld = stats?.cloudinary;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-[var(--nenowa-dim)]">
          Live Cloudinary usage, database media registry, provider routing, and upload limits. All numbers come directly from Cloudinary and Firestore.
        </p>
        <button
          type="button"
          onClick={loadAll}
          disabled={loading}
          className="px-4 py-2 rounded-full text-xs font-medium bg-white/10 hover:bg-white/15 flex items-center gap-1.5"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
          Refresh metrics
        </button>
      </div>

      {/* Warnings Banner */}
      {(statsError || stats?.error || (stats?.warnings && stats.warnings.length > 0)) && (
        <div className="rounded-2xl p-4 bg-amber-500/10 border border-amber-500/35 space-y-1.5 text-xs text-amber-100">
          <div className="flex items-center gap-2 font-semibold">
            <AlertTriangle className="w-4 h-4 text-amber-300 shrink-0" />
            Storage Status Notices
          </div>
          {statsError && <div>{statsError}</div>}
          {stats?.error && <div>{stats.error}</div>}
          {stats?.warnings?.map((w) => (
            <div key={w}>{w}</div>
          ))}
        </div>
      )}

      {/* Real Provider KPIs */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
            <Cloud className="w-3.5 h-3.5 text-[#528bff]" /> Active Provider
          </div>
          <div className="text-xl font-bold mt-1.5 capitalize">
            {stats?.configured ? 'Cloudinary' : 'Local Fallback'}
          </div>
          <div className="text-[11px] text-[var(--nenowa-dim)] mt-0.5">
            {cld ? `Plan: ${cld.plan}` : 'Add Cloudinary secrets to switch'}
          </div>
        </div>

        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
            <HardDrive className="w-3.5 h-3.5 text-[#528bff]" /> Storage Usage
          </div>
          <div className="text-2xl font-bold font-mono tabular-nums mt-1">
            {cld ? formatBytes(cld.storageBytes) : formatBytes(stats?.local.totalBytes || 0)}
          </div>
          <div className="text-[11px] text-[var(--nenowa-dim)] mt-0.5 tabular-nums">
            {cld
              ? `${cld.totalObjects.toLocaleString()} Cloudinary objects`
              : `${stats?.local.fileCount || 0} local disk files`}
          </div>
        </div>

        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)]">Bandwidth (Monthly)</div>
          <div className="text-2xl font-bold font-mono tabular-nums mt-1">
            {cld ? formatBytes(cld.bandwidthBytes) : '—'}
          </div>
          <div className="text-[11px] text-[var(--nenowa-dim)] mt-0.5">
            {cld ? `${Number(cld.bandwidthCredits || 0).toFixed(2)} credits used` : 'Requires Cloudinary API'}
          </div>
        </div>

        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)]">Transformations</div>
          <div className="text-2xl font-bold font-mono tabular-nums mt-1">
            {cld ? Number(cld.transformations || 0).toLocaleString() : '—'}
          </div>
          <div className="text-[11px] text-[var(--nenowa-dim)] mt-0.5">
            {cld ? `${Number(cld.transformationsCredits || 0).toFixed(2)} credits used` : 'Requires Cloudinary API'}
          </div>
        </div>
      </div>

      {/* Cloudinary Monthly Credit Bar */}
      {cld && (
        <div className="nenowa-surface rounded-2xl p-5 space-y-2.5">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="font-semibold">Monthly Cloudinary Credits</span>
            <span className="font-mono tabular-nums text-[var(--nenowa-dim)]">
              {Number(cld.creditsUsed || 0).toFixed(2)} / {Number(cld.creditsLimit || 0)} ({Number(cld.creditsUsedPct || 0).toFixed(1)}%)
            </span>
          </div>
          <div className="h-2.5 rounded-full bg-white/10 overflow-hidden">
            <div
              className={`h-full transition-all ${
                cld.creditsUsedPct >= 90
                  ? 'bg-rose-500'
                  : cld.creditsUsedPct >= limitsDraft.warningThresholdPct
                    ? 'bg-amber-400'
                    : 'bg-[#2f5fe0]'
              }`}
              style={{ width: `${Math.min(100, Math.max(1, cld.creditsUsedPct))}%` }}
            />
          </div>
        </div>
      )}

      {/* Database Media Breakdown */}
      <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3">
        {[
          { label: 'Total Tracked', val: assets.length, icon: Database },
          { label: 'Images', val: computed.images.length, icon: ImageIcon },
          { label: 'Videos', val: computed.videos.length, icon: Film },
          { label: 'Audio Assets', val: computed.audio.length, icon: Music },
          { label: 'Failed Uploads', val: computed.failed.length, icon: AlertTriangle },
          { label: 'Deleted', val: computed.deleted.length, icon: Trash2 },
        ].map(({ label, val, icon: Icon }) => (
          <div key={label} className="nenowa-surface rounded-2xl p-4">
            <div className="flex items-center gap-1.5 text-[11px] text-[var(--nenowa-dim)]">
              <Icon className="w-3.5 h-3.5" /> {label}
            </div>
            <div className="text-2xl font-bold font-mono tabular-nums mt-1">{val}</div>
          </div>
        ))}
      </div>

      {/* Category Breakdown + Upload Restrictions */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <div className="nenowa-surface rounded-2xl p-5 space-y-3">
          <h2 className="font-semibold text-sm">Storage by Media Category</h2>
          {computed.byCategory.length === 0 ? (
            <p className="text-xs text-[var(--nenowa-dim)]">No media metadata recorded yet.</p>
          ) : (
            <div className="space-y-2">
              {computed.byCategory.map(([cat, info]) => (
                <div key={cat} className="flex items-center justify-between text-xs border-b border-[var(--nenowa-line)]/50 pb-2">
                  <span className="capitalize font-medium">{cat.replace('_', ' ')}</span>
                  <span className="font-mono tabular-nums text-[var(--nenowa-dim)]">
                    {info.count} files · {formatBytes(info.bytes)}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>

        <form onSubmit={handleSaveLimits} className="nenowa-surface rounded-2xl p-5 space-y-3">
          <h2 className="font-semibold text-sm">Upload Limits & Threshold Warnings</h2>
          <div className="grid grid-cols-2 gap-3 text-xs">
            <label className="space-y-1">
              <span className="text-[var(--nenowa-dim)]">Max Image (MB)</span>
              <input
                type="number"
                min={1}
                max={50}
                value={limitsDraft.maxImageMB}
                onChange={(e) => setLimitsDraft((d) => ({ ...d, maxImageMB: Number(e.target.value) }))}
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 tabular-nums"
              />
            </label>
            <label className="space-y-1">
              <span className="text-[var(--nenowa-dim)]">Max Video (MB)</span>
              <input
                type="number"
                min={5}
                max={500}
                value={limitsDraft.maxVideoMB}
                onChange={(e) => setLimitsDraft((d) => ({ ...d, maxVideoMB: Number(e.target.value) }))}
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 tabular-nums"
              />
            </label>
            <label className="space-y-1">
              <span className="text-[var(--nenowa-dim)]">Max Audio (MB)</span>
              <input
                type="number"
                min={1}
                max={100}
                value={limitsDraft.maxAudioMB}
                onChange={(e) => setLimitsDraft((d) => ({ ...d, maxAudioMB: Number(e.target.value) }))}
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 tabular-nums"
              />
            </label>
            <label className="space-y-1">
              <span className="text-[var(--nenowa-dim)]">Warning Threshold (%)</span>
              <input
                type="number"
                min={50}
                max={99}
                value={limitsDraft.warningThresholdPct}
                onChange={(e) => setLimitsDraft((d) => ({ ...d, warningThresholdPct: Number(e.target.value) }))}
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 tabular-nums"
              />
            </label>
          </div>
          <label className="flex items-center justify-between text-xs cursor-pointer pt-1">
            <span>Allow video uploads directly to Cloudinary</span>
            <input
              type="checkbox"
              checked={limitsDraft.allowCloudinaryVideo}
              onChange={(e) => setLimitsDraft((d) => ({ ...d, allowCloudinaryVideo: e.target.checked }))}
              className="w-4 h-4 accent-[#2f5fe0]"
            />
          </label>
          <button
            type="submit"
            disabled={savingLimits}
            className="px-5 py-2 rounded-full text-xs font-semibold bg-[#2f5fe0] hover:bg-[#3b6cf0] text-white disabled:opacity-50"
          >
            {savingLimits ? 'Saving...' : 'Save limits'}
          </button>
        </form>
      </div>

      {/* Asset Explorer Table */}
      <div className="nenowa-surface rounded-2xl p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-semibold text-sm">Media Registry ({filteredAssets.length})</h2>
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative">
              <Search className="w-3.5 h-3.5 text-[var(--nenowa-dim)] absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Search file, public ID, owner..."
                className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] pl-8 pr-3 py-1.5 text-xs"
              />
            </div>
            <select
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
              className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-2.5 py-1.5 text-xs"
            >
              <option value="all">All categories</option>
              {['avatar', 'cover', 'post', 'story', 'video', 'music', 'community', 'event', 'marketplace', 'chat', 'group_icon'].map((c) => (
                <option key={c} value={c}>{c.replace('_', ' ')}</option>
              ))}
            </select>
            <select
              value={typeFilter}
              onChange={(e) => setTypeFilter(e.target.value)}
              className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-2.5 py-1.5 text-xs"
            >
              <option value="all">All types</option>
              <option value="image">Images</option>
              <option value="video">Videos</option>
              <option value="audio">Audio</option>
              <option value="raw">Docs</option>
            </select>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-2.5 py-1.5 text-xs"
            >
              <option value="all">All statuses</option>
              <option value="ready">Ready</option>
              <option value="failed">Failed</option>
              <option value="deleted">Deleted</option>
            </select>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="py-2.5 pr-3 font-medium">Asset</th>
                <th className="py-2.5 px-3 font-medium">Category</th>
                <th className="py-2.5 px-3 font-medium">Provider</th>
                <th className="py-2.5 px-3 font-medium">Size</th>
                <th className="py-2.5 px-3 font-medium">Status</th>
                <th className="py-2.5 px-3 font-medium">Uploaded</th>
                <th className="py-2.5 pl-3 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/50">
              {filteredAssets.map((m) => (
                <tr key={m.id}>
                  <td className="py-2.5 pr-3">
                    <div className="flex items-center gap-2.5 max-w-[260px]">
                      {m.mimeType.startsWith('image/') && m.secureUrl && m.uploadStatus === 'ready' ? (
                        <img
                          src={safeHref(m.thumbnailUrl || m.secureUrl)}
                          alt={m.originalFilename}
                          referrerPolicy="no-referrer"
                          className="w-9 h-9 rounded-lg object-cover shrink-0 border border-[var(--nenowa-line)]"
                        />
                      ) : (
                        <div className="w-9 h-9 rounded-lg bg-white/5 border border-[var(--nenowa-line)] flex items-center justify-center shrink-0">
                          {m.mimeType.startsWith('video/') ? <Film className="w-4 h-4" /> : m.mimeType.startsWith('audio/') ? <Music className="w-4 h-4" /> : <Database className="w-4 h-4" />}
                        </div>
                      )}
                      <div className="min-w-0">
                        <div className="font-medium truncate">{m.originalFilename}</div>
                        <div className="text-[10px] text-[var(--nenowa-dim)] truncate font-mono">
                          {m.cloudinaryPublicId || m.id}
                        </div>
                      </div>
                    </div>
                  </td>
                  <td className="py-2.5 px-3 capitalize text-[var(--nenowa-dim)]">{m.mediaCategory.replace('_', ' ')}</td>
                  <td className="py-2.5 px-3 capitalize">{m.provider}</td>
                  <td className="py-2.5 px-3 font-mono tabular-nums">{formatBytes(m.fileSize)}</td>
                  <td className="py-2.5 px-3 capitalize">
                    <span className={m.uploadStatus === 'ready' ? 'text-emerald-400' : m.uploadStatus === 'failed' ? 'text-rose-400' : 'text-[var(--nenowa-dim)]'}>
                      {m.uploadStatus}
                    </span>
                  </td>
                  <td className="py-2.5 px-3 text-[var(--nenowa-dim)] whitespace-nowrap">{formatRelativeTime(m.createdAt)}</td>
                  <td className="py-2.5 pl-3 text-right whitespace-nowrap space-x-1">
                    <button
                      type="button"
                      onClick={() => setInspecting(m)}
                      className="p-1.5 rounded-lg bg-white/5 hover:bg-white/15"
                      title="Inspect metadata"
                    >
                      <Eye className="w-3.5 h-3.5" />
                    </button>
                    {m.uploadStatus !== 'deleted' && (
                      <button
                        type="button"
                        disabled={deletingId === m.id}
                        onClick={() => handleDelete(m)}
                        className="p-1.5 rounded-lg bg-rose-500/20 hover:bg-rose-500/35 text-rose-200 disabled:opacity-40"
                        title="Delete asset"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    )}
                  </td>
                </tr>
              ))}
              {filteredAssets.length === 0 && (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-[var(--nenowa-dim)]">
                    No media records match the current filter.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* Inspect Metadata Modal */}
      {inspecting && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4" onClick={() => setInspecting(null)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-lg nenowa-surface rounded-2xl p-5 space-y-4 max-h-[90vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold text-sm truncate pr-3">{inspecting.originalFilename}</h3>
              <button type="button" onClick={() => setInspecting(null)}><X className="w-4 h-4" /></button>
            </div>
            {inspecting.secureUrl && inspecting.uploadStatus === 'ready' && (
              <div className="rounded-xl overflow-hidden bg-black/40 border border-[var(--nenowa-line)]">
                {inspecting.mimeType.startsWith('image/') ? (
                  <img src={safeHref(inspecting.secureUrl)} alt={inspecting.originalFilename} referrerPolicy="no-referrer" className="w-full max-h-64 object-contain" />
                ) : inspecting.mimeType.startsWith('video/') ? (
                  <video
                    src={normalizeVideoPlaybackUrl(inspecting.secureUrl)}
                    poster={getVideoThumbnailUrl(inspecting.secureUrl) || undefined}
                    controls
                    playsInline
                    className="w-full max-h-64 bg-black"
                  />
                ) : inspecting.mimeType.startsWith('audio/') ? (
                  <div className="p-4"><audio src={safeHref(inspecting.secureUrl)} controls className="w-full" /></div>
                ) : null}
              </div>
            )}
            <dl className="grid grid-cols-[120px_1fr] gap-y-2 gap-x-3 text-xs">
              <dt className="text-[var(--nenowa-dim)]">ID</dt><dd className="font-mono break-all">{inspecting.id}</dd>
              <dt className="text-[var(--nenowa-dim)]">Owner UID</dt><dd className="font-mono break-all">{inspecting.ownerId}</dd>
              <dt className="text-[var(--nenowa-dim)]">Provider</dt><dd className="capitalize">{inspecting.provider}</dd>
              <dt className="text-[var(--nenowa-dim)]">Public ID</dt><dd className="font-mono break-all">{inspecting.cloudinaryPublicId || '—'}</dd>
              <dt className="text-[var(--nenowa-dim)]">Asset ID</dt><dd className="font-mono break-all">{inspecting.cloudinaryAssetId || '—'}</dd>
              <dt className="text-[var(--nenowa-dim)]">Resource Type</dt><dd>{inspecting.resourceType} · {inspecting.deliveryType}</dd>
              <dt className="text-[var(--nenowa-dim)]">MIME / Size</dt><dd>{inspecting.mimeType} · {formatBytes(inspecting.fileSize)}</dd>
              <dt className="text-[var(--nenowa-dim)]">Dimensions</dt><dd>{inspecting.width && inspecting.height ? `${inspecting.width} × ${inspecting.height}` : '—'}</dd>
              <dt className="text-[var(--nenowa-dim)]">Duration</dt><dd>{inspecting.duration ? `${inspecting.duration}s` : '—'}</dd>
              <dt className="text-[var(--nenowa-dim)]">Visibility</dt><dd className="capitalize">{inspecting.visibility}</dd>
              <dt className="text-[var(--nenowa-dim)]">Status</dt><dd className="capitalize">{inspecting.uploadStatus}</dd>
              {inspecting.errorMessage && (
                <>
                  <dt className="text-rose-300">Error</dt>
                  <dd className="text-rose-200 break-words">{inspecting.errorMessage}</dd>
                </>
              )}
              {inspecting.sha256 && (
                <>
                  <dt className="text-[var(--nenowa-dim)]">SHA-256</dt>
                  <dd className="font-mono text-[10px] break-all">{inspecting.sha256}</dd>
                </>
              )}
            </dl>
            {inspecting.uploadStatus !== 'deleted' && (
              <button
                type="button"
                disabled={deletingId === inspecting.id}
                onClick={() => handleDelete(inspecting)}
                className="w-full py-2.5 rounded-full text-xs font-semibold bg-rose-600/25 hover:bg-rose-600/40 text-rose-100"
              >
                {deletingId === inspecting.id ? 'Deleting...' : 'Delete asset from storage'}
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
