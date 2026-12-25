import { useEffect, useState } from 'react';
import { Lock, Plus, Search, ShieldCheck, Sparkles } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ADMIN_SECTIONS, DEFAULT_STICKER_PACKS, formatRelativeTime, makeSafeId, toSlug } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type {
  AuditLogRecord,
  EcosystemItem,
  OrderRecord,
  Post,
  ReportRecord,
  StickerPack,
  UserProfile,
  UserRole,
} from '../lib/types';
import {
  adminRemovePost,
  adminSetUserFlags,
  listAuditLogs,
  listOrders,
  listPlatformSettings,
  listReports,
  listStickerPacks,
  savePlatformSetting,
  saveStickerPack,
  seedStarterEcosystem,
  updateReportStatus,
} from '../services/nenowaService';
import { AdminControlsPanel, isControlSectionSlug } from './AdminControlsPanel';
import { AdminHeroBannerView } from './AdminHeroBannerView';
import { AdminPagesVisibilityView } from './AdminPagesVisibilityView';
import { AdminStorageView } from './AdminStorageView';

interface AdminCenterViewProps {
  sectionSlug: string;
  users: UserProfile[];
  posts: Post[];
  ecosystemItems: EcosystemItem[];
  onRefresh: () => void;
}

export function AdminCenterView({
  sectionSlug,
  users,
  posts,
  ecosystemItems,
  onRefresh,
}: AdminCenterViewProps) {
  const { profile, isAdmin, signInWithGoogle, showToast } = useApp();
  const [reports, setReports] = useState<ReportRecord[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLogRecord[]>([]);
  const [orders, setOrders] = useState<OrderRecord[]>([]);
  const [settings, setSettings] = useState<Record<string, string>>({});
  const [stickerPacks, setStickerPacks] = useState<StickerPack[]>(DEFAULT_STICKER_PACKS);
  const [search, setSearch] = useState('');
  const [newPackName, setNewPackName] = useState('');
  const [newStickerEmoji, setNewStickerEmoji] = useState('🔥');
  const [newStickerLabel, setNewStickerLabel] = useState('Trending');
  const [settingAnnouncement, setSettingAnnouncement] = useState('');
  const [settingMaintenance, setSettingMaintenance] = useState('off');

  const pageTitle =
    sectionSlug === 'storage'
      ? 'Storage Management'
      : ADMIN_SECTIONS.find((s) => toSlug(s) === sectionSlug) || 'Overview';

  const loadAdminData = async () => {
    if (!isAdmin) return;
    try {
      const [rpts, logs, ords, stgs, packs] = await Promise.all([
        listReports().catch(() => []),
        listAuditLogs().catch(() => []),
        listOrders().catch(() => []),
        listPlatformSettings().catch(() => ({} as Record<string, string>)),
        listStickerPacks().catch(() => DEFAULT_STICKER_PACKS),
      ]);
      setReports(rpts);
      setAuditLogs(logs);
      setOrders(ords);
      setSettings(stgs);
      setSettingAnnouncement(stgs.announcement || '');
      setSettingMaintenance(stgs.maintenance_mode || 'off');
      setStickerPacks(packs);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  useEffect(() => {
    loadAdminData();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAdmin, sectionSlug]);

  if (!profile) {
    return (
      <div className="max-w-lg mx-auto nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <Lock className="w-8 h-8 text-[#528bff] mx-auto" />
        <h1 className="text-xl font-bold">Admin Control Center</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">Sign in with an authorized administrator account to access platform controls.</p>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
          Sign in with Google
        </button>
      </div>
    );
  }

  if (!isAdmin) {
    return (
      <div className="max-w-lg mx-auto nenowa-surface rounded-2xl p-8 text-center space-y-3">
        <ShieldCheck className="w-8 h-8 text-amber-400 mx-auto" />
        <h1 className="text-xl font-bold">Restricted area</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">
          Your account ({profile.displayName}) does not have administrator privileges. All permissions are enforced server-side via Firestore security rules.
        </p>
      </div>
    );
  }

  const handleToggleVerify = async (u: UserProfile) => {
    try {
      await adminSetUserFlags(profile, u.uid, { verified: !u.verified });
      showToast(u.verified ? 'Verification removed' : 'Account verified');
      onRefresh();
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleToggleSuspend = async (u: UserProfile) => {
    try {
      await adminSetUserFlags(profile, u.uid, { suspended: !u.suspended });
      showToast(u.suspended ? 'Account restored' : 'Account suspended');
      onRefresh();
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleRoleChange = async (u: UserProfile, role: UserRole) => {
    try {
      await adminSetUserFlags(profile, u.uid, { role });
      showToast(`Role updated to ${role}`);
      onRefresh();
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleRemovePost = async (id: string) => {
    try {
      await adminRemovePost(profile, id);
      showToast('Post removed');
      onRefresh();
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handlePublishStickerPack = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newPackName.trim()) return;
    const pack: StickerPack = {
      id: makeSafeId('pack'),
      name: newPackName.trim(),
      category: 'Official',
      official: true,
      stickers: [
        {
          id: makeSafeId('stk'),
          label: newStickerLabel.trim() || 'Vibe',
          emoji: newStickerEmoji.trim() || '🔥',
          bg: 'linear-gradient(135deg,#2f5fe0,#7b22f5)',
        },
      ],
    };
    try {
      await saveStickerPack(pack, profile);
      setNewPackName('');
      showToast('Official sticker pack published');
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await savePlatformSetting('announcement', settingAnnouncement, profile);
      await savePlatformSetting('maintenance_mode', settingMaintenance, profile);
      showToast('Platform settings saved');
      loadAdminData();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const renderContent = () => {
    if (sectionSlug === 'pages-visibility') {
      return <AdminPagesVisibilityView />;
    }

    if (sectionSlug === 'hero-banner') {
      return <AdminHeroBannerView />;
    }

    if (sectionSlug === 'overview' || sectionSlug === 'analytics') {
      const pendingReports = reports.filter((r) => r.status === 'pending').length;
      const stats = [
        { label: 'Registered users', value: users.length },
        { label: 'Posts published', value: posts.length },
        { label: 'Videos', value: posts.filter((p) => p.type === 'video').length },
        { label: 'Music tracks', value: posts.filter((p) => p.type === 'music').length },
        { label: 'Ecosystem listings', value: ecosystemItems.length },
        { label: 'Pending reports', value: pendingReports },
        { label: 'Marketplace orders', value: orders.length },
        { label: 'Audit log entries', value: auditLogs.length },
      ];
      return (
        <div className="space-y-6">
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            {stats.map((s) => (
              <div key={s.label} className="nenowa-surface rounded-2xl p-5">
                <div className="text-xs text-[var(--nenowa-dim)]">{s.label}</div>
                <div className="text-3xl font-bold font-mono tabular-nums mt-1">{s.value}</div>
              </div>
            ))}
          </div>

          <div className="nenowa-surface rounded-2xl p-5 flex flex-wrap items-center justify-between gap-4">
            <div>
              <h2 className="font-semibold text-sm">Starter catalog</h2>
              <p className="text-xs text-[var(--nenowa-dim)] mt-0.5">
                Quickly publish sample Kampala creator posts and listings into Firestore for testing.
              </p>
            </div>
            <button
              type="button"
              onClick={() =>
                seedStarterEcosystem(profile)
                  .then(() => {
                    showToast('Starter catalog published');
                    onRefresh();
                    loadAdminData();
                  })
                  .catch((err) => showToast(getFriendlyError(err)))
              }
              className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1.5"
            >
              <Sparkles className="w-3.5 h-3.5" /> Publish starter data
            </button>
          </div>
        </div>
      );
    }

    if (sectionSlug === 'users' || sectionSlug === 'creators' || sectionSlug === 'verification' || sectionSlug === 'roles-and-permissions') {
      const list = users.filter((u) =>
        !search.trim()
          ? true
          : u.displayName.toLowerCase().includes(search.toLowerCase()) ||
            u.username.toLowerCase().includes(search.toLowerCase()),
      );
      return (
        <div className="space-y-4">
          <div className="relative max-w-sm">
            <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3 top-1/2 -translate-y-1/2" />
            <input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Search users..." className="w-full rounded-xl bg-[#111a2e] border border-[var(--nenowa-line)] pl-9 pr-4 py-2 text-sm" />
          </div>
          <div className="nenowa-surface rounded-2xl overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
                <tr>
                  <th className="px-4 py-3 font-medium">User</th>
                  <th className="px-4 py-3 font-medium">Role</th>
                  <th className="px-4 py-3 font-medium">Status</th>
                  <th className="px-4 py-3 font-medium text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--nenowa-line)]/60">
                {list.map((u) => (
                  <tr key={u.uid}>
                    <td className="px-4 py-3">
                      <div className="font-medium">{u.displayName}</div>
                      <div className="text-xs text-[var(--nenowa-dim)]">@{u.username}</div>
                    </td>
                    <td className="px-4 py-3">
                      <select
                        value={u.role}
                        onChange={(e) => handleRoleChange(u, e.target.value as UserRole)}
                        className="rounded-lg bg-black/30 border border-[var(--nenowa-line)] px-2 py-1 text-xs"
                      >
                        {(['user', 'creator', 'artist', 'business', 'employer', 'moderator', 'admin', 'super_admin'] as UserRole[]).map((r) => (
                          <option key={r} value={r}>{r}</option>
                        ))}
                      </select>
                    </td>
                    <td className="px-4 py-3 text-xs text-[var(--nenowa-dim)]">
                      {u.suspended ? 'Suspended' : u.verified ? 'Verified' : 'Active'}
                    </td>
                    <td className="px-4 py-3 text-right space-x-2 whitespace-nowrap">
                      <button type="button" onClick={() => handleToggleVerify(u)} className="px-3 py-1.5 rounded-full text-xs bg-white/10 hover:bg-white/15">
                        {u.verified ? 'Unverify' : 'Verify'}
                      </button>
                      <button type="button" onClick={() => handleToggleSuspend(u)} className={`px-3 py-1.5 rounded-full text-xs ${u.suspended ? 'bg-emerald-600/30 text-emerald-200' : 'bg-rose-600/25 text-rose-200'}`}>
                        {u.suspended ? 'Restore' : 'Suspend'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      );
    }

    if (sectionSlug === 'posts' || sectionSlug === 'content-management' || sectionSlug === 'videos' || sectionSlug === 'music') {
      const targetType = sectionSlug === 'videos' ? 'video' : sectionSlug === 'music' ? 'music' : '';
      const list = posts.filter((p) => !targetType || p.type === targetType);
      return (
        <div className="nenowa-surface rounded-2xl overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="px-4 py-3 font-medium">Author</th>
                <th className="px-4 py-3 font-medium">Content</th>
                <th className="px-4 py-3 font-medium">Type</th>
                <th className="px-4 py-3 font-medium text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/60">
              {list.map((p) => (
                <tr key={p.id}>
                  <td className="px-4 py-3 whitespace-nowrap">{p.authorName}</td>
                  <td className="px-4 py-3 max-w-md truncate">{p.mediaTitle || p.text}</td>
                  <td className="px-4 py-3 text-xs capitalize text-[var(--nenowa-dim)]">{p.type}</td>
                  <td className="px-4 py-3 text-right">
                    <button type="button" onClick={() => handleRemovePost(p.id)} className="px-3 py-1.5 rounded-full text-xs bg-rose-600/25 text-rose-200">
                      Remove
                    </button>
                  </td>
                </tr>
              ))}
              {list.length === 0 && (
                <tr><td colSpan={4} className="px-4 py-8 text-center text-[var(--nenowa-dim)]">No posts found.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      );
    }

    if (sectionSlug === 'messages-safety') {
      const msgReports = reports.filter((r) => r.targetType === 'message');
      return (
        <div className="space-y-6">
          <div className="nenowa-surface rounded-2xl p-5 space-y-2">
            <h2 className="font-semibold text-sm">Privacy guarantee</h2>
            <p className="text-xs text-[var(--nenowa-dim)] leading-relaxed">
              Administrators cannot browse private direct conversations or view-once payloads. Only user-submitted safety reports appear here for moderation review, and all actions are logged in the immutable audit log.
            </p>
          </div>

          <div className="nenowa-surface rounded-2xl p-5 space-y-4">
            <h2 className="font-semibold text-sm">Official sticker packs ({stickerPacks.length})</h2>
            <form onSubmit={handlePublishStickerPack} className="flex flex-wrap gap-2">
              <input value={newPackName} onChange={(e) => setNewPackName(e.target.value)} placeholder="New pack name" className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs flex-1 min-w-[160px]" />
              <input value={newStickerEmoji} onChange={(e) => setNewStickerEmoji(e.target.value)} placeholder="Emoji" className="w-16 rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs text-center" />
              <input value={newStickerLabel} onChange={(e) => setNewStickerLabel(e.target.value)} placeholder="Label" className="w-28 rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs" />
              <button type="submit" className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1"><Plus className="w-3.5 h-3.5" /> Publish pack</button>
            </form>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              {stickerPacks.map((pk) => (
                <div key={pk.id} className="p-3 rounded-xl bg-black/25 border border-[var(--nenowa-line)] flex items-center justify-between">
                  <div>
                    <div className="text-sm font-medium">{pk.name}</div>
                    <div className="text-xs text-[var(--nenowa-dim)]">{pk.stickers.length} stickers · {pk.category}</div>
                  </div>
                  <span className="text-xl">{pk.stickers[0]?.emoji}</span>
                </div>
              ))}
            </div>
          </div>

          <div className="nenowa-surface rounded-2xl p-5 space-y-3">
            <h2 className="font-semibold text-sm">Message reports ({msgReports.length})</h2>
            {msgReports.length === 0 ? (
              <p className="text-xs text-[var(--nenowa-dim)]">No message safety reports submitted.</p>
            ) : (
              msgReports.map((r) => (
                <div key={r.id} className="flex items-center justify-between gap-3 border-t border-[var(--nenowa-line)] pt-3 text-xs">
                  <div>
                    <div className="font-medium">{r.reason}</div>
                    <div className="text-[var(--nenowa-dim)]">Target: {r.targetId} · {r.status}</div>
                  </div>
                  {r.status === 'pending' && (
                    <div className="flex gap-2">
                      <button type="button" onClick={() => updateReportStatus(r.id, 'resolved', profile).then(loadAdminData)} className="px-3 py-1 rounded-full bg-emerald-600/25 text-emerald-200">Resolve</button>
                      <button type="button" onClick={() => updateReportStatus(r.id, 'dismissed', profile).then(loadAdminData)} className="px-3 py-1 rounded-full bg-white/10">Dismiss</button>
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </div>
      );
    }

    if (sectionSlug === 'reports' || sectionSlug === 'moderation') {
      return (
        <div className="nenowa-surface rounded-2xl overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="px-4 py-3 font-medium">Type</th>
                <th className="px-4 py-3 font-medium">Reason</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/60">
              {reports.map((r) => (
                <tr key={r.id}>
                  <td className="px-4 py-3 text-xs capitalize">{r.targetType}</td>
                  <td className="px-4 py-3">{r.reason}</td>
                  <td className="px-4 py-3 text-xs capitalize text-[var(--nenowa-dim)]">{r.status}</td>
                  <td className="px-4 py-3 text-right space-x-2">
                    {r.status === 'pending' && (
                      <>
                        <button type="button" onClick={() => updateReportStatus(r.id, 'resolved', profile).then(loadAdminData)} className="px-3 py-1 rounded-full text-xs bg-emerald-600/25 text-emerald-200">Resolve</button>
                        <button type="button" onClick={() => updateReportStatus(r.id, 'dismissed', profile).then(loadAdminData)} className="px-3 py-1 rounded-full text-xs bg-white/10">Dismiss</button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
              {reports.length === 0 && (
                <tr><td colSpan={4} className="px-4 py-8 text-center text-[var(--nenowa-dim)]">No reports in queue.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      );
    }

    if (sectionSlug === 'audit-logs') {
      return (
        <div className="nenowa-surface rounded-2xl overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="px-4 py-3 font-medium">Time</th>
                <th className="px-4 py-3 font-medium">Actor</th>
                <th className="px-4 py-3 font-medium">Action</th>
                <th className="px-4 py-3 font-medium">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/60">
              {auditLogs.map((log) => (
                <tr key={log.id}>
                  <td className="px-4 py-3 text-xs font-mono whitespace-nowrap text-[var(--nenowa-dim)]">{formatRelativeTime(log.createdAt)}</td>
                  <td className="px-4 py-3 text-xs">{log.actorName}</td>
                  <td className="px-4 py-3 text-xs font-medium">{log.action}</td>
                  <td className="px-4 py-3 text-xs text-[var(--nenowa-dim)]">{log.details}</td>
                </tr>
              ))}
              {auditLogs.length === 0 && (
                <tr><td colSpan={4} className="px-4 py-8 text-center text-[var(--nenowa-dim)]">No audit events recorded yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      );
    }

    if (sectionSlug === 'orders') {
      return (
        <div className="nenowa-surface rounded-2xl overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="px-4 py-3 font-medium">Order</th>
                <th className="px-4 py-3 font-medium">Item</th>
                <th className="px-4 py-3 font-medium text-right">Amount (UGX)</th>
                <th className="px-4 py-3 font-medium">Status</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/60">
              {orders.map((o) => (
                <tr key={o.id}>
                  <td className="px-4 py-3 font-mono text-xs">{o.id}</td>
                  <td className="px-4 py-3">{o.itemTitle}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">{o.amountUGX.toLocaleString()}</td>
                  <td className="px-4 py-3 text-xs text-[var(--nenowa-dim)]">{o.status.replace('_', ' ')}</td>
                </tr>
              ))}
              {orders.length === 0 && (
                <tr><td colSpan={4} className="px-4 py-8 text-center text-[var(--nenowa-dim)]">No marketplace orders yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      );
    }

    if (sectionSlug === 'platform-settings') {
      return (
        <div className="space-y-6 max-w-2xl">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <a
              href="#admin/pages-visibility"
              className="nenowa-surface rounded-2xl p-5 hover:bg-white/5 transition-colors space-y-1 block"
            >
              <div className="text-sm font-semibold text-white">Pages Visibility</div>
              <p className="text-xs text-[var(--nenowa-dim)]">
                Turn frontend pages on or off for all users in real time.
              </p>
            </a>
            <a
              href="#admin/hero-banner"
              className="nenowa-surface rounded-2xl p-5 hover:bg-white/5 transition-colors space-y-1 block"
            >
              <div className="text-sm font-semibold text-white">Hero Banner</div>
              <p className="text-xs text-[var(--nenowa-dim)]">
                Upload a custom hero image or video and edit banner copy and buttons.
              </p>
            </a>
          </div>

          <form onSubmit={handleSaveSettings} className="nenowa-surface rounded-2xl p-6 space-y-4">
            <label className="block space-y-1.5 text-sm">
              <span>Platform announcement banner</span>
              <input value={settingAnnouncement} onChange={(e) => setSettingAnnouncement(e.target.value)} placeholder="Optional banner shown to users" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
            </label>
            <label className="block space-y-1.5 text-sm">
              <span>Maintenance mode</span>
              <select value={settingMaintenance} onChange={(e) => setSettingMaintenance(e.target.value)} className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm">
                <option value="off">Off (Normal operation)</option>
                <option value="on">On (Read-only notice)</option>
              </select>
            </label>
            <div className="text-xs text-[var(--nenowa-dim)]">
              Active saved keys: {Object.keys(settings).length}
            </div>
            <button type="submit" className="nenowa-btn px-6 py-2.5 rounded-full text-sm">Save settings</button>
          </form>
        </div>
      );
    }

    const catMap: Record<string, string> = {
      communities: 'communities',
      opportunities: 'opportunities',
      jobs: 'opportunities',
      learning: 'learning',
      events: 'events',
      marketplace: 'marketplace',
    };
    if (catMap[sectionSlug]) {
      const rows = ecosystemItems.filter((i) => i.category === catMap[sectionSlug]);
      return (
        <div className="nenowa-surface rounded-2xl overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
              <tr>
                <th className="px-4 py-3 font-medium">Title</th>
                <th className="px-4 py-3 font-medium">Creator</th>
                <th className="px-4 py-3 font-medium text-right">Members</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--nenowa-line)]/60">
              {rows.map((it) => (
                <tr key={it.id}>
                  <td className="px-4 py-3">{it.title}</td>
                  <td className="px-4 py-3 text-xs text-[var(--nenowa-dim)]">{it.authorName}</td>
                  <td className="px-4 py-3 text-right font-mono tabular-nums">{it.membersCount}</td>
                </tr>
              ))}
              {rows.length === 0 && (
                <tr><td colSpan={3} className="px-4 py-8 text-center text-[var(--nenowa-dim)]">No listings in this section yet.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      );
    }

    if (sectionSlug === 'storage-management' || sectionSlug === 'storage') {
      return <AdminStorageView />;
    }

    if (isControlSectionSlug(sectionSlug)) {
      return (
        <AdminControlsPanel
          sectionSlug={sectionSlug}
          settings={settings}
          users={users}
          posts={posts}
          ecosystemItems={ecosystemItems}
          reports={reports}
          orders={orders}
          auditLogs={auditLogs}
          onReload={loadAdminData}
        />
      );
    }

    return (
      <div className="nenowa-surface rounded-2xl p-6 space-y-2">
        <h2 className="font-semibold text-base">{pageTitle}</h2>
        <p className="text-sm text-[var(--nenowa-dim)] leading-relaxed">
          No active records require attention in this section right now. Use the left sidebar controls to manage pages, users, media, finances, notifications, security, and platform policies.
        </p>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="text-xs text-[var(--nenowa-dim)]">Admin Control Center / {pageTitle}</div>
          <h1 className="text-2xl font-bold mt-0.5">{pageTitle}</h1>
        </div>
      </div>
      {renderContent()}
    </div>
  );
}
