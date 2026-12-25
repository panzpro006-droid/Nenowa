import { useEffect, useRef, useState } from 'react';
import {
  Bookmark,
  CheckCircle2,
  Flag,
  Heart,
  MessageCircle,
  Play,
  Send,
  Share2,
  Trash2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatRelativeTime, isVideoMediaUrl, safeHref } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { InternalRefData, Post, PostComment, ReactionKind } from '../lib/types';
import {
  addComment,
  deletePost,
  listComments,
  submitReport,
  togglePostReaction,
  toggleSavePost,
} from '../services/nenowaService';
import {
  getOptimizedImageUrl,
  getVideoThumbnailUrl,
  normalizeVideoPlaybackUrl,
} from '../services/mediaService';
import { Avatar } from './Avatar';

interface PostCardProps {
  post: Post;
  isSaved: boolean;
  onChanged: () => void;
  onShareToChat: (item: InternalRefData) => void;
  onToggleSaveLocal: (postId: string, nextSaved: boolean) => void;
}

const REACTION_OPTIONS: { kind: ReactionKind; emoji: string; label: string }[] = [
  { kind: 'like', emoji: '👍', label: 'Like' },
  { kind: 'love', emoji: '💜', label: 'Love' },
  { kind: 'funny', emoji: '😂', label: 'Funny' },
  { kind: 'wow', emoji: '🤯', label: 'Wow' },
  { kind: 'sad', emoji: '😢', label: 'Sad' },
  { kind: 'celebrate', emoji: '🎉', label: 'Celebrate' },
];

let activePostAudioEl: HTMLAudioElement | null = null;

function claimActivePostAudio(el: HTMLAudioElement) {
  if (activePostAudioEl && activePostAudioEl !== el) {
    activePostAudioEl.pause();
  }
  activePostAudioEl = el;
}

function releaseActivePostAudio(el: HTMLAudioElement) {
  if (activePostAudioEl === el) {
    activePostAudioEl = null;
  }
}

export function PostCard({
  post,
  isSaved,
  onChanged,
  onShareToChat,
  onToggleSaveLocal,
}: PostCardProps) {
  const { profile, isAdmin, showToast, setPlayingTrack } = useApp();
  const [likesCount, setLikesCount] = useState(post.likesCount || 0);
  const [commentsCount, setCommentsCount] = useState(post.commentsCount || 0);
  const [liked, setLiked] = useState(false);
  const [showReactions, setShowReactions] = useState(false);
  const [commentsOpen, setCommentsOpen] = useState(false);
  const [comments, setComments] = useState<PostComment[]>([]);
  const [commentText, setCommentText] = useState('');
  const [loadingComments, setLoadingComments] = useState(false);
  const [videoFailed, setVideoFailed] = useState(false);
  const cardRef = useRef<HTMLDivElement | null>(null);
  const soundAudioRef = useRef<HTMLAudioElement | null>(null);

  const requireAuth = () => {
    if (!profile) {
      showToast('Please sign in to interact with posts.');
      return false;
    }
    return true;
  };

  const handleReact = async (kind: ReactionKind) => {
    if (!requireAuth() || !profile) return;
    setShowReactions(false);
    try {
      const active = await togglePostReaction(post, profile, kind);
      if (active && !liked) setLikesCount((n) => n + 1);
      if (!active && liked) setLikesCount((n) => Math.max(0, n - 1));
      setLiked(active);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleSave = async () => {
    if (!requireAuth() || !profile) return;
    const next = !isSaved;
    onToggleSaveLocal(post.id, next);
    try {
      await toggleSavePost(profile.uid, post.id, isSaved);
      showToast(next ? 'Saved to bookmarks' : 'Removed from saved');
    } catch (err) {
      onToggleSaveLocal(post.id, isSaved);
      showToast(getFriendlyError(err));
    }
  };

  const handleOpenComments = async () => {
    const next = !commentsOpen;
    setCommentsOpen(next);
    if (next && comments.length === 0) {
      setLoadingComments(true);
      try {
        setComments(await listComments(post.id));
      } catch (err) {
        showToast(getFriendlyError(err));
      } finally {
        setLoadingComments(false);
      }
    }
  };

  const handleAddComment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!requireAuth() || !profile || !commentText.trim()) return;
    const text = commentText.trim();
    setCommentText('');
    try {
      const c = await addComment(post, profile, text);
      setComments((prev) => [...prev, c]);
      setCommentsCount((n) => n + 1);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleReport = async () => {
    if (!requireAuth() || !profile) return;
    try {
      await submitReport(profile.uid, 'post', post.id, `Reported post by ${post.authorName}`);
      showToast('Report submitted for moderation review');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleDelete = async () => {
    if (!profile) return;
    try {
      await deletePost(post.id);
      showToast('Post deleted');
      onChanged();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const isVideoFile = Boolean(
    post.mediaUrl && (post.type === 'video' || isVideoMediaUrl(post.mediaUrl)),
  );
  const isAudioFile =
    post.type === 'music' &&
    Boolean(
      post.mediaUrl &&
        (post.mediaUrl.includes('/video/upload/') ||
          post.mediaUrl.startsWith('/api/media/') ||
          /\.(mp3|wav|ogg|opus|m4a|webm|aac|flac|3gp)(\?|$)/i.test(post.mediaUrl)),
    );
  const resolvedVideoUrl = isVideoFile ? normalizeVideoPlaybackUrl(post.mediaUrl) : '';

  const hasHiddenSound = Boolean(post.soundUrl && (!isAudioFile || post.soundUrl !== post.mediaUrl));

  useEffect(() => {
    if (!hasHiddenSound) return;
    const cardEl = cardRef.current;
    const audioEl = soundAudioRef.current;
    if (!cardEl || !audioEl) return;

    let visible = false;
    let waitingForGesture = false;

    const removeGestureListeners = () => {
      if (!waitingForGesture) return;
      waitingForGesture = false;
      window.removeEventListener('pointerdown', retryOnGesture);
      window.removeEventListener('keydown', retryOnGesture);
    };

    const tryPlay = () => {
      if (!visible) return;
      claimActivePostAudio(audioEl);
      audioEl
        .play()
        .then(() => removeGestureListeners())
        .catch(() => {
          if (visible && !waitingForGesture) {
            waitingForGesture = true;
            window.addEventListener('pointerdown', retryOnGesture, { once: true });
            window.addEventListener('keydown', retryOnGesture, { once: true });
          }
        });
    };

    function retryOnGesture() {
      waitingForGesture = false;
      tryPlay();
    }

    const observer = new IntersectionObserver(
      (entries) => {
        const entry = entries[0];
        if (!entry) return;
        visible = entry.isIntersecting && entry.intersectionRatio >= 0.5;
        if (visible) {
          tryPlay();
        } else {
          removeGestureListeners();
          audioEl.pause();
          releaseActivePostAudio(audioEl);
        }
      },
      { threshold: [0, 0.5, 0.75] },
    );

    observer.observe(cardEl);
    return () => {
      visible = false;
      removeGestureListeners();
      observer.disconnect();
      audioEl.pause();
      releaseActivePostAudio(audioEl);
    };
  }, [hasHiddenSound, post.soundUrl]);

  const isTextOnly = !post.mediaUrl && !post.linkUrl;
  const textLen = (post.text || '').trim().length;
  const textSizeClass =
    isTextOnly && textLen <= 90
      ? 'text-lg md:text-xl font-medium leading-snug'
      : isTextOnly && textLen <= 240
        ? 'text-[15px] leading-relaxed'
        : 'text-sm leading-relaxed';

  return (
    <div ref={cardRef} className="break-inside-avoid inline-block w-full align-top mb-4">
    <article className="nenowa-surface rounded-2xl overflow-hidden flex flex-col w-full">
      <div className="flex items-start justify-between gap-3 px-4 pt-3.5 pb-2.5">
        <div className="flex items-center gap-2.5 min-w-0">
          <Avatar name={post.authorName} src={post.authorPhoto} size="md" />
          <div className="min-w-0">
            <div className="flex items-center gap-1.5">
              <span className="font-semibold text-sm truncate">{post.authorName}</span>
              {post.authorVerified && <CheckCircle2 className="w-3.5 h-3.5 text-[#d61fd0] shrink-0" />}
            </div>
            <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
              <span className="capitalize">{post.type}</span>
              <span aria-hidden="true">·</span>
              <span>{formatRelativeTime(post.createdAt)}</span>
            </div>
          </div>
        </div>
        {(profile?.uid === post.authorId || isAdmin) && (
          <button
            type="button"
            onClick={handleDelete}
            title="Delete post"
            aria-label="Delete post"
            className="p-1.5 rounded-lg text-[var(--nenowa-dim)] hover:text-rose-400 hover:bg-white/5 transition-colors"
          >
            <Trash2 className="w-4 h-4" />
          </button>
        )}
      </div>

      {post.mediaTitle && (
        <h3 className="text-base font-semibold leading-snug px-4 pb-1.5">{post.mediaTitle}</h3>
      )}

      {post.text && (
        <p
          className={`text-[var(--nenowa-text)]/90 whitespace-pre-wrap break-words px-4 ${
            post.mediaUrl ? 'pb-2.5' : 'pb-3'
          } ${textSizeClass}`}
        >
          {post.text}
        </p>
      )}

      {post.mediaUrl && (
        isAudioFile || videoFailed ? (
          <div className="mx-4 mb-2 rounded-xl overflow-hidden border border-[var(--nenowa-line)] bg-black/40">
            {videoFailed ? (
              <div className="p-6 text-center space-y-2 text-xs text-[var(--nenowa-dim)]">
                <div>This video could not be played inline by your browser.</div>
                <a
                  href={resolvedVideoUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-block text-[#e879f9] hover:underline font-medium"
                >
                  Open video file
                </a>
              </div>
            ) : (
              <div className="p-4 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="text-sm font-semibold truncate">{post.mediaTitle || 'Audio Track'}</div>
                  <div className="text-xs text-[var(--nenowa-dim)]">{post.authorName}</div>
                </div>
                <button
                  type="button"
                  onClick={() =>
                    setPlayingTrack({
                      id: post.id,
                      title: post.mediaTitle || 'Audio Track',
                      artist: post.authorName,
                      url: safeHref(post.mediaUrl),
                    })
                  }
                  className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1.5 shrink-0"
                >
                  <Play className="w-3.5 h-3.5" /> Play
                </button>
              </div>
            )}
          </div>
        ) : (
          <div className="w-full overflow-hidden border-y border-[var(--nenowa-line)] leading-none bg-black">
            {isVideoFile ? (
              <video
                src={resolvedVideoUrl}
                poster={getVideoThumbnailUrl(post.mediaUrl) || undefined}
                controls
                playsInline
                preload="metadata"
                onError={() => setVideoFailed(true)}
                className="block w-full h-auto m-0 p-0"
              />
            ) : (
              <img
                src={getOptimizedImageUrl(post.mediaUrl, { width: 1200, crop: 'limit' })}
                alt={post.mediaTitle || post.text.slice(0, 60) || 'Post media'}
                loading="lazy"
                referrerPolicy="no-referrer"
                className="block w-full h-auto m-0 p-0"
              />
            )}
          </div>
        )
      )}

      {/* Hidden auto-playing background sound attached to this post */}
      {hasHiddenSound && (
        <audio
          ref={soundAudioRef}
          src={safeHref(post.soundUrl)}
          loop
          preload="auto"
          playsInline
          className="hidden"
          aria-hidden="true"
        />
      )}

      {post.linkUrl && (
        <a
          href={safeHref(post.linkUrl)}
          target="_blank"
          rel="noopener noreferrer"
          className="text-xs text-[#e879f9] hover:underline truncate px-4 pt-2.5"
        >
          {post.linkUrl}
        </a>
      )}

      {/* Action bar */}
      <div
        className={`relative flex flex-wrap items-center gap-1.5 px-4 py-2.5 ${
          post.mediaUrl && !isAudioFile && !videoFailed && !post.linkUrl
            ? ''
            : 'mt-2 border-t border-[var(--nenowa-line)]'
        }`}
      >
        <button
          type="button"
          onClick={() => handleReact('like')}
          onContextMenu={(e) => {
            e.preventDefault();
            setShowReactions((v) => !v);
          }}
          className={`px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 transition-colors whitespace-nowrap ${
            liked ? 'bg-[#d61fd0]/20 text-[#f59eff]' : 'bg-white/5 hover:bg-white/10 text-[var(--nenowa-text)]'
          }`}
        >
          <Heart className={`w-3.5 h-3.5 ${liked ? 'fill-current' : ''}`} />
          <span className="tabular-nums">{likesCount}</span>
        </button>

        <button
          type="button"
          onClick={() => setShowReactions((v) => !v)}
          className="px-2 py-1.5 rounded-full text-xs bg-white/5 hover:bg-white/10 transition-colors"
          aria-label="More reactions"
        >
          +
        </button>

        {showReactions && (
          <div className="absolute bottom-11 left-4 z-20 flex items-center gap-1 px-2 py-1.5 rounded-full nenowa-surface shadow-xl">
            {REACTION_OPTIONS.map((r) => (
              <button
                key={r.kind}
                type="button"
                title={r.label}
                onClick={() => handleReact(r.kind)}
                className="w-8 h-8 rounded-full hover:bg-white/10 text-base transition-transform hover:scale-110"
              >
                {r.emoji}
              </button>
            ))}
          </div>
        )}

        <button
          type="button"
          onClick={handleOpenComments}
          className="px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 bg-white/5 hover:bg-white/10 transition-colors whitespace-nowrap"
        >
          <MessageCircle className="w-3.5 h-3.5" />
          <span className="tabular-nums">{commentsCount}</span>
        </button>

        <button
          type="button"
          onClick={handleSave}
          className={`px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 transition-colors whitespace-nowrap ${
            isSaved ? 'bg-[#7b22f5]/30 text-white' : 'bg-white/5 hover:bg-white/10'
          }`}
        >
          <Bookmark className={`w-3.5 h-3.5 ${isSaved ? 'fill-current' : ''}`} />
          {isSaved ? 'Saved' : 'Save'}
        </button>

        <button
          type="button"
          onClick={() => {
            if (!requireAuth()) return;
            onShareToChat({
              kind: post.type === 'video' ? 'video' : post.type === 'music' ? 'music' : 'post',
              id: post.id,
              title: post.mediaTitle || post.text.slice(0, 60) || `${post.authorName}'s post`,
              subtitle: `By ${post.authorName}`,
              path: '#/home',
            });
          }}
          className="px-3 py-1.5 rounded-full text-xs font-medium flex items-center gap-1.5 bg-white/5 hover:bg-white/10 transition-colors whitespace-nowrap"
        >
          <Share2 className="w-3.5 h-3.5" />
          Share
        </button>

        <button
          type="button"
          onClick={handleReport}
          aria-label="Report post"
          title="Report"
          className="ml-auto p-1.5 rounded-full text-[var(--nenowa-dim)] hover:text-amber-400 hover:bg-white/5 transition-colors"
        >
          <Flag className="w-3.5 h-3.5" />
        </button>
      </div>

      {commentsOpen && (
        <div className="px-4 pb-3.5 pt-2 border-t border-[var(--nenowa-line)] space-y-2.5">
          {loadingComments ? (
            <div className="text-xs text-[var(--nenowa-dim)]">Loading comments...</div>
          ) : comments.length === 0 ? (
            <div className="text-xs text-[var(--nenowa-dim)]">No comments yet. Start the conversation.</div>
          ) : (
            <div className="space-y-2 max-h-52 overflow-y-auto pr-1">
              {comments.map((c) => (
                <div key={c.id} className="text-xs flex items-start gap-2">
                  <Avatar name={c.authorName} src={c.authorPhoto} size="xs" />
                  <div className="bg-black/25 rounded-xl px-3 py-2 flex-1 min-w-0">
                    <span className="font-semibold">{c.authorName}</span>{' '}
                    <span className="text-[var(--nenowa-text)]/85 break-words">{c.text}</span>
                  </div>
                </div>
              ))}
            </div>
          )}

          <form onSubmit={handleAddComment} className="flex items-center gap-2">
            <input
              value={commentText}
              onChange={(e) => setCommentText(e.target.value)}
              placeholder="Write a comment..."
              className="flex-1 min-w-0 rounded-full bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2 text-xs"
            />
            <button
              type="submit"
              disabled={!commentText.trim()}
              aria-label="Send comment"
              className="nenowa-btn p-2 rounded-full shrink-0 disabled:opacity-40"
            >
              <Send className="w-3.5 h-3.5" />
            </button>
          </form>
        </div>
      )}
    </article>
    </div>
  );
}
