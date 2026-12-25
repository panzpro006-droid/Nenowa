import { useState } from 'react';
import { BarChart3, Film, Music, Plus, Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatRelativeTime } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { Post } from '../lib/types';
import { deletePost } from '../services/nenowaService';

export function CreatorStudioView({
  posts,
  onNavigate,
  onRefresh,
}: {
  posts: Post[];
  onNavigate: (hash: string) => void;
  onRefresh: () => void;
}) {
  const { profile, signInWithGoogle, showToast } = useApp();
  const [filter, setFilter] = useState<'all' | 'video' | 'music' | 'photo' | 'text'>('all');

  if (!profile) {
    return (
      <div className="max-w-lg mx-auto nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <h1 className="text-2xl font-bold">Creator Studio</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">Sign in to manage uploads and view real audience analytics.</p>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
          Sign in with Google
        </button>
      </div>
    );
  }

  const mine = posts.filter((p) => p.authorId === profile.uid);
  const filtered = filter === 'all' ? mine : mine.filter((p) => p.type === filter);
  const totalLikes = mine.reduce((a, p) => a + (p.likesCount || 0), 0);
  const totalComments = mine.reduce((a, p) => a + (p.commentsCount || 0), 0);
  const videoCount = mine.filter((p) => p.type === 'video').length;
  const musicCount = mine.filter((p) => p.type === 'music').length;

  const handleDelete = async (id: string) => {
    try {
      await deletePost(id);
      showToast('Content removed');
      onRefresh();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">Creator Studio</h1>
          <p className="text-sm text-[var(--nenowa-dim)]">Manage your content library and live engagement metrics.</p>
        </div>
        <button
          type="button"
          onClick={() => onNavigate('#create')}
          className="nenowa-btn px-5 py-2.5 rounded-full text-xs flex items-center gap-1.5"
        >
          <Plus className="w-4 h-4" /> Upload content
        </button>
      </div>

      {/* KPI Row */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        {[
          { label: 'Published posts', value: mine.length, icon: BarChart3 },
          { label: 'Total reactions', value: totalLikes, icon: BarChart3 },
          { label: 'Total comments', value: totalComments, icon: BarChart3 },
          { label: 'Videos / Music', value: `${videoCount} / ${musicCount}`, icon: videoCount >= musicCount ? Film : Music },
        ].map((kpi) => (
          <div key={kpi.label} className="nenowa-surface rounded-2xl p-5 space-y-1">
            <div className="text-xs text-[var(--nenowa-dim)]">{kpi.label}</div>
            <div className="text-3xl font-bold font-mono tabular-nums">{kpi.value}</div>
          </div>
        ))}
      </div>

      {/* Content Manager Table */}
      <div className="nenowa-surface rounded-2xl overflow-hidden">
        <div className="p-4 border-b border-[var(--nenowa-line)] flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-semibold text-sm">Content manager</h2>
          <div className="flex flex-wrap gap-1.5">
            {(['all', 'text', 'photo', 'video', 'music'] as const).map((f) => (
              <button
                key={f}
                type="button"
                onClick={() => setFilter(f)}
                className={`px-3 py-1 rounded-full text-xs capitalize ${
                  filter === f ? 'nenowa-gradient text-white' : 'bg-white/5 text-[var(--nenowa-dim)]'
                }`}
              >
                {f}
              </button>
            ))}
          </div>
        </div>
        {filtered.length === 0 ? (
          <div className="p-8 text-center text-sm text-[var(--nenowa-dim)]">
            No {filter === 'all' ? '' : filter + ' '}content uploaded yet.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
                <tr>
                  <th className="px-4 py-3 font-medium">Title / Text</th>
                  <th className="px-4 py-3 font-medium">Type</th>
                  <th className="px-4 py-3 font-medium text-right">Likes</th>
                  <th className="px-4 py-3 font-medium text-right">Comments</th>
                  <th className="px-4 py-3 font-medium">Published</th>
                  <th className="px-4 py-3 font-medium text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--nenowa-line)]/60">
                {filtered.map((p) => (
                  <tr key={p.id} className="hover:bg-white/[0.03]">
                    <td className="px-4 py-3 max-w-xs truncate">{p.mediaTitle || p.text || '(No text)'}</td>
                    <td className="px-4 py-3 capitalize text-xs text-[var(--nenowa-dim)]">{p.type}</td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums">{p.likesCount}</td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums">{p.commentsCount}</td>
                    <td className="px-4 py-3 text-xs text-[var(--nenowa-dim)] whitespace-nowrap">{formatRelativeTime(p.createdAt)}</td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => handleDelete(p.id)}
                        className="p-1.5 rounded-lg text-[var(--nenowa-dim)] hover:text-rose-400 hover:bg-white/5"
                        aria-label="Delete"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
