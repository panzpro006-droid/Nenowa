import { useMemo } from 'react';
import { Hash, TrendingUp } from 'lucide-react';
import type { Post } from '../lib/types';

interface TrendingHashtagsWidgetProps {
  posts: Post[];
  activeQuery?: string;
  onSelectTag: (tag: string) => void;
}

export function TrendingHashtagsWidget({
  posts,
  activeQuery = '',
  onSelectTag,
}: TrendingHashtagsWidgetProps) {
  const trending = useMemo(() => {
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
      .slice(0, 8);
  }, [posts]);

  const normalizedActive = activeQuery.trim().toLowerCase();

  return (
    <aside className="nenowa-surface rounded-2xl p-5 space-y-4 lg:sticky lg:top-22 h-fit">
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <TrendingUp className="w-4 h-4 text-[#e879f9] shrink-0" />
          <h2 className="text-sm font-semibold">Trending Hashtags</h2>
        </div>
        {normalizedActive && (
          <button
            type="button"
            onClick={() => onSelectTag('')}
            className="text-[11px] text-[#e879f9] hover:underline whitespace-nowrap"
          >
            Clear
          </button>
        )}
      </div>

      {trending.length === 0 ? (
        <div className="space-y-2 py-2">
          <p className="text-xs text-[var(--nenowa-dim)] leading-relaxed">
            No hashtags yet. Include tags like <span className="text-[var(--nenowa-text)]">#Kampala</span>,{' '}
            <span className="text-[var(--nenowa-text)]">#Music</span>, or{' '}
            <span className="text-[var(--nenowa-text)]">#Creators</span> in posts to populate trending topics.
          </p>
        </div>
      ) : (
        <div className="divide-y divide-[var(--nenowa-line)]/60">
          {trending.map((item, idx) => {
            const isSelected = normalizedActive === item.tag.toLowerCase();
            return (
              <button
                key={item.tag.toLowerCase()}
                type="button"
                onClick={() => onSelectTag(item.tag)}
                className={`w-full py-2.5 px-2 -mx-2 rounded-xl flex items-center justify-between gap-3 text-left transition-colors ${
                  isSelected ? 'bg-[#7b22f5]/25 text-white' : 'hover:bg-white/5'
                }`}
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <span className="text-[11px] font-mono text-[var(--nenowa-dim)] tabular-nums w-4 shrink-0">
                    {idx + 1}
                  </span>
                  <div className="min-w-0">
                    <div className="text-sm font-semibold truncate flex items-center gap-1">
                      <Hash className="w-3.5 h-3.5 text-[#b45cff] shrink-0" />
                      <span className="truncate">{item.tag.replace(/^#/, '')}</span>
                    </div>
                    <div className="text-[11px] text-[var(--nenowa-dim)] tabular-nums">
                      {item.posts} {item.posts === 1 ? 'post' : 'posts'}
                      {item.engagement > 0 ? ` · ${item.engagement} interactions` : ''}
                    </div>
                  </div>
                </div>
              </button>
            );
          })}
        </div>
      )}
    </aside>
  );
}
