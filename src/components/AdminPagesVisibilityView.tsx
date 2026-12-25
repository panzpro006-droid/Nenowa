import { useMemo, useState } from 'react';
import { Eye, EyeOff, Lock, RotateCcw, Search } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { CONTROLLABLE_PAGES } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { ControllablePageDef } from '../lib/types';
import { savePlatformSetting } from '../services/nenowaService';

const GROUP_ORDER: ControllablePageDef['group'][] = [
  'Core',
  'Media & Discovery',
  'Ecosystem',
  'Account & Tools',
];

export function AdminPagesVisibilityView() {
  const { profile, disabledPages, showToast } = useApp();
  const [search, setSearch] = useState('');
  const [savingId, setSavingId] = useState<string | null>(null);
  const [bulkSaving, setBulkSaving] = useState(false);

  const toggleablePages = useMemo(
    () => CONTROLLABLE_PAGES.filter((p) => !p.locked),
    [],
  );

  const enabledCount = toggleablePages.filter((p) => !disabledPages.has(p.id)).length;
  const hiddenCount = toggleablePages.length - enabledCount;

  const filteredPages = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return CONTROLLABLE_PAGES;
    return CONTROLLABLE_PAGES.filter(
      (p) =>
        p.label.toLowerCase().includes(q) ||
        p.id.toLowerCase().includes(q) ||
        p.description.toLowerCase().includes(q) ||
        p.group.toLowerCase().includes(q),
    );
  }, [search]);

  const persistDisabled = async (nextSet: Set<string>, toastMsg: string) => {
    if (!profile) return;
    const sorted = Array.from(nextSet).sort();
    await savePlatformSetting('disabled_pages', JSON.stringify(sorted), profile);
    showToast(toastMsg);
  };

  const handleToggle = async (page: ControllablePageDef) => {
    if (!profile || page.locked || savingId) return;
    const next = new Set(disabledPages);
    const willDisable = !next.has(page.id);
    if (willDisable) next.add(page.id);
    else next.delete(page.id);

    setSavingId(page.id);
    try {
      await persistDisabled(
        next,
        willDisable ? `${page.label} hidden from users` : `${page.label} turned on for users`,
      );
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSavingId(null);
    }
  };

  const handleEnableAll = async () => {
    if (!profile || bulkSaving || hiddenCount === 0) return;
    setBulkSaving(true);
    try {
      await persistDisabled(new Set(), 'All frontend pages enabled');
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setBulkSaving(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Summary & Search Bar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)]">Toggleable pages</div>
          <div className="text-3xl font-bold font-mono tabular-nums mt-1">{toggleablePages.length}</div>
        </div>
        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)]">Visible to users</div>
          <div className="text-3xl font-bold font-mono tabular-nums mt-1 text-emerald-400">{enabledCount}</div>
        </div>
        <div className="nenowa-surface rounded-2xl p-5">
          <div className="text-xs text-[var(--nenowa-dim)]">Turned off</div>
          <div className="text-3xl font-bold font-mono tabular-nums mt-1 text-amber-400">{hiddenCount}</div>
        </div>
      </div>

      <div className="nenowa-surface rounded-2xl p-4 flex flex-wrap items-center gap-3">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Filter frontend pages..."
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] pl-10 pr-4 py-2 text-sm"
          />
        </div>
        <button
          type="button"
          onClick={handleEnableAll}
          disabled={bulkSaving || hiddenCount === 0}
          className="px-4 py-2 rounded-xl text-xs font-semibold bg-white/10 hover:bg-white/15 border border-white/10 flex items-center gap-1.5 disabled:opacity-40"
        >
          <RotateCcw className="w-3.5 h-3.5" /> Enable all pages
        </button>
      </div>

      <p className="text-xs text-[var(--nenowa-dim)]">
        Changes take effect immediately across all connected users — hidden pages are removed from the sidebar, mobile navigation, top-bar shortcuts, and direct links. Core pages remain locked on so users never lose access to Home or the Admin Panel entry on Profile.
      </p>

      {/* Grouped Toggle Lists */}
      <div className="space-y-6">
        {GROUP_ORDER.map((group) => {
          const items = filteredPages.filter((p) => p.group === group);
          if (items.length === 0) return null;
          return (
            <section key={group} className="space-y-3">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-[#95a7c8] px-1">
                {group}
              </h2>
              <div className="nenowa-surface rounded-2xl divide-y divide-[var(--nenowa-line)]/70">
                {items.map((page) => {
                  const enabled = page.locked || !disabledPages.has(page.id);
                  const busy = savingId === page.id;
                  return (
                    <div
                      key={page.id}
                      className="px-4 sm:px-5 py-4 flex items-center justify-between gap-4"
                    >
                      <div className="min-w-0 space-y-0.5">
                        <div className="flex items-center gap-2">
                          <span className="font-semibold text-sm">{page.label}</span>
                          <span className="font-mono text-[11px] text-[var(--nenowa-dim)]">
                            #{page.id}
                          </span>
                          {page.locked && (
                            <span className="inline-flex items-center gap-1 text-[10px] font-semibold px-2 py-0.5 rounded-full bg-white/10 text-[#95a7c8]">
                              <Lock className="w-2.5 h-2.5" /> Always on
                            </span>
                          )}
                        </div>
                        <p className="text-xs text-[var(--nenowa-dim)]">{page.description}</p>
                      </div>

                      <div className="flex items-center gap-3 shrink-0">
                        <span
                          className={`hidden sm:inline-flex items-center gap-1 text-xs font-medium ${
                            enabled ? 'text-emerald-400' : 'text-amber-400'
                          }`}
                        >
                          {enabled ? (
                            <>
                              <Eye className="w-3.5 h-3.5" /> Visible
                            </>
                          ) : (
                            <>
                              <EyeOff className="w-3.5 h-3.5" /> Hidden
                            </>
                          )}
                        </span>

                        <button
                          type="button"
                          role="switch"
                          aria-checked={enabled}
                          aria-label={`Toggle ${page.label} page`}
                          disabled={page.locked || busy || bulkSaving}
                          onClick={() => handleToggle(page)}
                          className={`relative w-12 h-6 rounded-full transition-colors focus-visible:ring-2 focus-visible:ring-[#528bff] ${
                            page.locked
                              ? 'bg-[#2f5fe0]/40 cursor-not-allowed'
                              : enabled
                              ? 'bg-emerald-500 hover:bg-emerald-400'
                              : 'bg-white/15 hover:bg-white/25'
                          } ${busy ? 'opacity-60' : ''}`}
                        >
                          <span
                            className={`block w-5 h-5 rounded-full bg-white shadow transform transition-transform absolute top-0.5 left-0.5 ${
                              enabled ? 'translate-x-6' : 'translate-x-0'
                            }`}
                          />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            </section>
          );
        })}

        {filteredPages.length === 0 && (
          <div className="nenowa-surface rounded-2xl p-8 text-center text-sm text-[var(--nenowa-dim)]">
            No pages match &ldquo;{search}&rdquo;.
          </div>
        )}
      </div>
    </div>
  );
}
