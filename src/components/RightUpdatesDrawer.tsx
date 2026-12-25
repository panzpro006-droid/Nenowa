import { useMemo } from 'react';
import {
  Flame,
  Hash,
  Megaphone,
  Music,
  PanelRightClose,
  Radio,
  Sparkles,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatRelativeTime } from '../lib/assets';
import type { Post, Story } from '../lib/types';
import { Avatar } from './Avatar';

interface RightUpdatesDrawerProps {
  open: boolean;
  onClose: () => void;
  onNavigate: (hash: string) => void;
  posts: Post[];
  stories: Story[];
  onlineCount: number;
  isPageEnabled: (pageId: string) => boolean;
  onPlayTrack?: (track: { id: string; title: string; artist: string; url: string }) => void;
}

export function RightUpdatesDrawer({
  open,
  onClose,
  onNavigate,
  posts,
  stories,
  onlineCount,
  isPageEnabled,
  onPlayTrack,
}: RightUpdatesDrawerProps) {
  const { platformSettings } = useApp();
  const announcement = (platformSettings.announcement || '').trim();

  const trendingTags = useMemo(() => {
    const counts = new Map<string, { tag: string; posts: number; engagement: number }>();
    for (const p of posts) {
      if (p.status === 'removed') continue;
      const fromField = Array.isArray(p.hashtags) ? p.hashtags : [];
      const fromText = (p.text || '').match(/#[a-zA-Z0-9_]+/g) || [];
      const unique = new Set(
        [...fromField, ...fromText]
          .map((t) => (t.startsWith('#') ? t : `#${t}`).trim())
          .filter((t) => t.length > 1 && t.length <= 40),
      );
      for (const raw of unique) {
        const key = raw.toLowerCase();
        const prev = counts.get(key) || { tag: raw, posts: 0, engagement: 0 };
        prev.posts += 1;
        prev.engagement += (p.likesCount || 0) + (p.commentsCount || 0);
        counts.set(key, prev);
      }
    }
    return Array.from(counts.values())
      .sort((a, b) => b.posts - a.posts || b.engagement - a.engagement)
      .slice(0, 6);
  }, [posts]);

  const trendingSoundPost = useMemo(() => {
    const candidates = posts.filter(
      (p) => p.status !== 'removed' && (Boolean(p.soundUrl) || (p.type === 'music' && Boolean(p.mediaUrl))),
    );
    candidates.sort(
      (a, b) => (b.likesCount || 0) + (b.commentsCount || 0) - ((a.likesCount || 0) + (a.commentsCount || 0)),
    );
    return candidates[0] || null;
  }, [posts]);

  const recentUpdates = useMemo(() => {
    const items: Array<{
      id: string;
      authorName: string;
      authorPhoto?: string;
      label: string;
      createdAt: unknown;
      href: string;
    }> = [];

    for (const s of stories.slice(0, 3)) {
      items.push({
        id: `story_${s.id}`,
        authorName: s.authorName,
        authorPhoto: s.authorPhoto,
        label: `shared a ${s.type} story`,
        createdAt: s.createdAt,
        href: '#home',
      });
    }

    for (const p of posts.filter((x) => x.status !== 'removed').slice(0, 5)) {
      items.push({
        id: `post_${p.id}`,
        authorName: p.authorName,
        authorPhoto: p.authorPhoto,
        label:
          p.type === 'video'
            ? 'posted a new video'
            : p.type === 'music'
              ? 'dropped a new track'
              : p.type === 'photo'
                ? 'shared a new photo'
                : 'published an update',
        createdAt: p.createdAt,
        href: p.type === 'video' && isPageEnabled('watch') ? '#watch' : p.type === 'music' && isPageEnabled('music') ? '#music' : '#home',
      });
    }

    return items.slice(0, 6);
  }, [posts, stories, isPageEnabled]);

  if (!open) return null;

  const showLive = isPageEnabled('live');
  const showExplore = isPageEnabled('explore');

  return (
    <>
      {/* Backdrop for mobile / tablet overlay */}
      <div
        className="fixed inset-0 z-30 bg-black/60 xl:hidden"
        onClick={onClose}
      />

      <aside
        aria-label="Live updates, announcements, and trending"
        className="fixed xl:sticky top-16 right-0 z-40 w-[300px] sm:w-[320px] xl:w-72 h-[calc(100vh-4rem)] overflow-y-auto px-3.5 py-4 border-l border-[var(--nenowa-line)] bg-[var(--nenowa-bg)] shrink-0 space-y-4 shadow-2xl xl:shadow-none"
      >
        {/* Panel Header */}
        <div className="flex items-center justify-between gap-2 px-1">
          <div className="flex items-center gap-2">
            <Sparkles className="w-4 h-4 text-[#e879f9]" />
            <h2 className="text-sm font-bold tracking-tight">Updates &amp; Trending</h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close updates panel"
            title="Close updates panel"
            className="p-1.5 rounded-lg text-[var(--nenowa-dim)] hover:text-white hover:bg-white/[0.08] transition-colors"
          >
            <PanelRightClose className="w-4 h-4 hidden xl:block" />
            <X className="w-4 h-4 xl:hidden" />
          </button>
        </div>

        {/* Admin Announcements / Messages */}
        <section className="rounded-2xl p-3.5 border border-[#d61fd0]/35 bg-[#d61fd0]/10 space-y-2">
          <div className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-[#f59eff]">
            <Megaphone className="w-3.5 h-3.5 shrink-0" />
            <span>Admin Announcement</span>
          </div>
          {announcement ? (
            <p className="text-xs sm:text-[13px] text-white/95 leading-relaxed whitespace-pre-wrap break-words">
              {announcement}
            </p>
          ) : (
            <p className="text-xs text-[var(--nenowa-dim)] leading-relaxed">
              No active admin announcements right now. Official updates and messages will appear here.
            </p>
          )}
        </section>

        {/* Live Features Card */}
        {showLive && (
          <section className="space-y-2">
            <button
              type="button"
              onClick={() => onNavigate('#live')}
              className="w-full text-left rounded-2xl p-3.5 bg-gradient-to-br from-rose-500/20 via-[#2b1026] to-[#12121a] border border-rose-500/35 hover:border-rose-400/60 transition-colors space-y-1.5"
            >
              <div className="flex items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-rose-300">
                  <span className="w-2 h-2 rounded-full bg-rose-400 animate-pulse" />
                  Live Now
                </span>
                <Radio className="w-3.5 h-3.5 text-rose-300" />
              </div>
              <div className="text-xs font-semibold text-white">Join live audio &amp; video rooms</div>
              <div className="text-[11px] text-emerald-300/90 tabular-nums">
                {onlineCount > 0
                  ? `${onlineCount} ${onlineCount === 1 ? 'member' : 'members'} online now`
                  : 'Open LiveKit stage rooms'}
              </div>
            </button>
          </section>
        )}

        {/* Trending Topics */}
        <section className="rounded-2xl p-3.5 bg-white/[0.03] border border-[var(--nenowa-line)] space-y-2.5">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-1.5 text-[10px] font-bold uppercase tracking-wider text-[#e879f9]">
              <Flame className="w-3.5 h-3.5" />
              Trending Now
            </div>
            {showExplore && (
              <button
                type="button"
                onClick={() => onNavigate('#explore')}
                className="text-[10px] font-semibold text-[var(--nenowa-dim)] hover:text-white"
              >
                See all
              </button>
            )}
          </div>

          {trendingTags.length > 0 ? (
            <div className="space-y-1">
              {trendingTags.map((item, idx) => (
                <button
                  key={item.tag.toLowerCase()}
                  type="button"
                  onClick={() => onNavigate(`#explore/${encodeURIComponent(item.tag)}`)}
                  className="w-full flex items-center justify-between gap-2 px-2 py-1.5 rounded-lg hover:bg-white/[0.07] text-left transition-colors"
                >
                  <span className="flex items-center gap-1.5 min-w-0 text-xs font-medium text-white">
                    <span className="text-[10px] font-mono text-[var(--nenowa-dim)] w-3 shrink-0 tabular-nums">
                      {idx + 1}
                    </span>
                    <Hash className="w-3 h-3 text-[#b45cff] shrink-0" />
                    <span className="truncate">{item.tag.replace(/^#/, '')}</span>
                  </span>
                  <span className="text-[10px] text-[var(--nenowa-dim)] tabular-nums shrink-0">
                    {item.posts}
                  </span>
                </button>
              ))}
            </div>
          ) : (
            <p className="text-[11px] text-[var(--nenowa-dim)] leading-snug">
              Post with #hashtags to spark live trends here.
            </p>
          )}

          {trendingSoundPost && onPlayTrack && (
            <button
              type="button"
              onClick={() =>
                onPlayTrack({
                  id: trendingSoundPost.id,
                  title:
                    trendingSoundPost.soundTitle ||
                    trendingSoundPost.mediaTitle ||
                    'Trending sound',
                  artist: trendingSoundPost.authorName,
                  url: trendingSoundPost.soundUrl || trendingSoundPost.mediaUrl || '',
                })
              }
              className="w-full mt-1 flex items-center gap-2 p-2 rounded-xl bg-[#d61fd0]/10 hover:bg-[#d61fd0]/20 border border-[#d61fd0]/25 text-left transition-colors"
            >
              <div className="w-7 h-7 rounded-full nenowa-gradient flex items-center justify-center shrink-0">
                <Music className="w-3.5 h-3.5 text-white" />
              </div>
              <div className="min-w-0 flex-1">
                <div className="text-[10px] font-semibold uppercase tracking-wide text-[#f59eff]">
                  Top Sound
                </div>
                <div className="text-xs font-medium text-white truncate">
                  {trendingSoundPost.soundTitle || trendingSoundPost.mediaTitle || 'Audio track'}
                </div>
              </div>
            </button>
          )}
        </section>

        {/* Live Web App Updates */}
        <section className="rounded-2xl p-3.5 bg-white/[0.03] border border-[var(--nenowa-line)] space-y-2.5">
          <div className="text-[10px] font-bold uppercase tracking-wider text-[var(--nenowa-dim)]">
            Live Updates
          </div>
          {recentUpdates.length > 0 ? (
            <div className="space-y-2">
              {recentUpdates.map((u) => (
                <button
                  key={u.id}
                  type="button"
                  onClick={() => onNavigate(u.href)}
                  className="w-full flex items-center gap-2.5 px-1.5 py-1.5 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                >
                  <Avatar name={u.authorName} src={u.authorPhoto} size="xs" />
                  <div className="min-w-0 flex-1">
                    <div className="text-xs text-white/90 leading-snug line-clamp-2">
                      <span className="font-semibold text-white">{u.authorName}</span>{' '}
                      <span className="text-[var(--nenowa-dim)]">{u.label}</span>
                    </div>
                    <div className="text-[10px] text-white/45 mt-0.5">
                      {formatRelativeTime(u.createdAt)}
                    </div>
                  </div>
                </button>
              ))}
            </div>
          ) : (
            <p className="text-[11px] text-[var(--nenowa-dim)] leading-snug">
              Fresh posts, stories, and live updates from creators will stream in here.
            </p>
          )}
        </section>
      </aside>
    </>
  );
}
