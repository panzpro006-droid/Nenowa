import { useCallback, useEffect, useRef, useState } from 'react';
import {
  Bell,
  Calendar,
  Check,
  CheckCircle2,
  Image as ImageIcon,
  MessageCircle,
  Music,
  Plus,
  Radio,
  Search,
  Settings,
  Share2,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Type,
  Upload,
  Users,
  Video,
  Wallet,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  formatRelativeTime,
  getHeroOverlayGradient,
  NENOWA_IMAGES,
  safeHref,
  STORY_GRADIENTS,
} from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type {
  EcosystemCategory,
  EcosystemItem,
  InternalRefData,
  Post,
  PostType,
  Story,
  UserProfile,
  UserRole,
} from '../lib/types';
import {
  createEcosystemItem,
  createMarketplaceOrder,
  createPost,
  createStory,
  getOrCreateDirectConversation,
  markAllNotificationsRead,
  markNotificationRead,
  openOrCreateCommunityGroup,
  seedStarterEcosystem,
  toggleFollow,
  toggleMembership,
  updateUserPrivacy,
  updateUserProfile,
} from '../services/nenowaService';
import {
  getOptimizedImageUrl,
  getVideoThumbnailUrl,
  normalizeVideoPlaybackUrl,
  uploadMedia,
} from '../services/mediaService';
import { Avatar } from './Avatar';
import { ExternalIntegrationsPanel } from './ExternalIntegrationsPanel';
import { MediaUploadProgress } from './MediaUploadProgress';
import { PostCard } from './PostCard';
import {
  formatSoundLabel,
  SoundDiscButton,
  SoundPickerModal,
  type AttachedSound,
} from './SoundPickerModal';
import { TrendingHashtagsWidget } from './TrendingHashtagsWidget';

interface SharedSocialProps {
  posts: Post[];
  users: UserProfile[];
  stories: Story[];
  ecosystemItems: EcosystemItem[];
  savedIds: Set<string>;
  followingIds: Set<string>;
  membershipIds: Set<string>;
  onRefresh: () => void;
  onNavigate: (hash: string) => void;
  onShareToChat: (item: InternalRefData) => void;
  onToggleSaveLocal: (postId: string, saved: boolean) => void;
  onToggleFollowLocal: (uid: string, following: boolean) => void;
  onToggleMembershipLocal: (itemId: string, joined: boolean) => void;
}

const STORY_PHOTO_TEXT_DURATION_SEC = 15; // 10–20s range
const STORY_VIDEO_MAX_SEC = 60; // max 60s for status videos
const POST_VIDEO_MAX_SEC = 120; // max 2 minutes for post videos

function probeVideoDuration(file: File): Promise<number> {
  return new Promise((resolve, reject) => {
    const objectUrl = URL.createObjectURL(file);
    const vid = document.createElement('video');
    vid.preload = 'metadata';
    const cleanup = () => {
      URL.revokeObjectURL(objectUrl);
      vid.removeAttribute('src');
      vid.load();
    };
    vid.onloadedmetadata = () => {
      const dur = Number.isFinite(vid.duration) ? vid.duration : 0;
      cleanup();
      resolve(dur);
    };
    vid.onerror = () => {
      cleanup();
      reject(new Error('Could not read video duration.'));
    };
    vid.src = objectUrl;
  });
}

function formatVideoSecs(sec: number): string {
  const s = Math.max(0, Math.round(sec));
  const m = Math.floor(s / 60);
  const r = s % 60;
  return `${m}:${r.toString().padStart(2, '0')}`;
}

export function HomeView(props: SharedSocialProps) {
  const {
    profile,
    heroBanner,
    platformSettings,
    isPageEnabled,
    onlineUserIds,
    signInWithGoogle,
    showToast,
  } = useApp();
  const [openingContactUid, setOpeningContactUid] = useState<string | null>(null);
  const [togglingFollowUid, setTogglingFollowUid] = useState<string | null>(null);
  const [tab, setTab] = useState<'For You' | 'Following' | 'Videos' | 'Music'>('For You');
  const [storyModalOpen, setStoryModalOpen] = useState(false);
  const [storyType, setStoryType] = useState<'text' | 'photo' | 'video'>('text');
  const [storyText, setStoryText] = useState('');
  const [storyGrad, setStoryGrad] = useState(STORY_GRADIENTS[0]);
  const [storyMediaFile, setStoryMediaFile] = useState<File | null>(null);
  const [storyMediaPreview, setStoryMediaPreview] = useState('');
  const [storyVideoDuration, setStoryVideoDuration] = useState<number | null>(null);
  const [storySound, setStorySound] = useState<AttachedSound | null>(null);
  const [storySoundPickerOpen, setStorySoundPickerOpen] = useState(false);
  const [storySubmitting, setStorySubmitting] = useState(false);
  const [storyProgress, setStoryProgress] = useState(0);
  const [storyError, setStoryError] = useState('');
  const [viewingStory, setViewingStory] = useState<Story | null>(null);
  const [viewerProgress, setViewerProgress] = useState(0);
  const storyAudioRef = useRef<HTMLAudioElement | null>(null);
  const storyVideoRef = useRef<HTMLVideoElement | null>(null);
  const [seeding, setSeeding] = useState(false);

  const musicTracks = props.posts.filter((p) => p.type === 'music' && Boolean(p.mediaUrl));

  const advanceOrCloseStory = useCallback(() => {
    setViewingStory((current) => {
      if (!current) return null;
      const idx = props.stories.findIndex((s) => s.id === current.id);
      if (idx >= 0 && idx + 1 < props.stories.length) {
        return props.stories[idx + 1];
      }
      return null;
    });
  }, [props.stories]);

  useEffect(() => {
    if (!viewingStory) {
      setViewerProgress(0);
      return;
    }
    setViewerProgress(0);

    // Hidden auto-playing audio for stories with attached sound
    const audioEl = storyAudioRef.current;
    const retryAudio = () => {
      if (storyAudioRef.current) {
        storyAudioRef.current.play().catch(() => {});
      }
    };
    if (audioEl && viewingStory.soundUrl) {
      audioEl.currentTime = 0;
      audioEl.play().catch(() => {
        window.addEventListener('pointerdown', retryAudio, { once: true });
      });
    }

    // Text & photo stories auto-advance after 15s (10–20s range)
    let timerId: number | undefined;
    if (viewingStory.type !== 'video' || !viewingStory.mediaUrl) {
      const startedAt = Date.now();
      const durationMs = STORY_PHOTO_TEXT_DURATION_SEC * 1000;
      timerId = window.setInterval(() => {
        const pct = Math.min(100, ((Date.now() - startedAt) / durationMs) * 100);
        setViewerProgress(pct);
        if (pct >= 100) {
          window.clearInterval(timerId);
          advanceOrCloseStory();
        }
      }, 100);
    }

    return () => {
      if (timerId !== undefined) window.clearInterval(timerId);
      window.removeEventListener('pointerdown', retryAudio);
      if (audioEl) {
        audioEl.pause();
      }
    };
  }, [viewingStory, advanceOrCloseStory]);

  const handleSelectStoryMedia = async (f: File) => {
    if (storyType === 'video') {
      try {
        const dur = await probeVideoDuration(f);
        if (dur > STORY_VIDEO_MAX_SEC + 0.5) {
          showToast('Status videos can be up to 60 seconds long.');
          return;
        }
        setStoryVideoDuration(dur);
      } catch {
        setStoryVideoDuration(null);
      }
    } else {
      setStoryVideoDuration(null);
    }
    if (storyMediaPreview) URL.revokeObjectURL(storyMediaPreview);
    setStoryMediaFile(f);
    setStoryMediaPreview(URL.createObjectURL(f));
  };

  const resetStoryModal = () => {
    setStoryModalOpen(false);
    setStoryType('text');
    setStoryText('');
    if (storyMediaPreview) URL.revokeObjectURL(storyMediaPreview);
    setStoryMediaPreview('');
    setStoryMediaFile(null);
    setStoryVideoDuration(null);
    setStorySound(null);
    setStorySoundPickerOpen(false);
    setStoryProgress(0);
    setStoryError('');
  };

  const filteredPosts = props.posts.filter((p) => {
    if (tab === 'Videos') return p.type === 'video';
    if (tab === 'Music') return p.type === 'music';
    if (tab === 'Following') return props.followingIds.has(p.authorId);
    return true;
  });

  const handleCreateStory = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    if (!profile) return showToast('Sign in to post a 24h story.');
    if (storyType === 'text' && !storyText.trim()) return showToast('Write something for your story.');
    if ((storyType === 'photo' || storyType === 'video') && !storyMediaFile) {
      return showToast(`Select a ${storyType} file to publish.`);
    }
    if (storyType === 'video' && storyVideoDuration !== null && storyVideoDuration > STORY_VIDEO_MAX_SEC + 0.5) {
      return showToast('Status videos can be up to 60 seconds long.');
    }
    setStorySubmitting(true);
    setStoryError('');
    setStoryProgress(storyMediaFile || storySound?.file ? 5 : 0);
    try {
      let mediaUrl = '';
      if (storyMediaFile) {
        const up = await uploadMedia(storyMediaFile, {
          category: 'story',
          visibility: 'public',
          onProgress: (p) => setStoryProgress(p),
        });
        mediaUrl = up.url;
      }
      let soundUrl = '';
      let soundTitle = '';
      if (storySound) {
        if (storySound.source === 'upload' && storySound.file) {
          const upSound = await uploadMedia(storySound.file, {
            category: 'story',
            visibility: 'public',
            onProgress: (p) => setStoryProgress(p),
          });
          soundUrl = upSound.url;
          soundTitle = formatSoundLabel(storySound);
        } else if (storySound.url) {
          soundUrl = storySound.url;
          soundTitle = formatSoundLabel(storySound);
        }
      }
      await createStory(profile, {
        type: storyType,
        text: storyText,
        mediaUrl,
        soundUrl,
        soundTitle,
        bgGradient: storyGrad,
      });
      resetStoryModal();
      showToast('Story published (expires in 24h)');
      props.onRefresh();
    } catch (err) {
      const msg = getFriendlyError(err);
      setStoryError(msg);
      showToast(msg);
    } finally {
      setStorySubmitting(false);
    }
  };

  const handleSeed = async () => {
    if (!profile) return signInWithGoogle();
    setSeeding(true);
    try {
      await seedStarterEcosystem(profile);
      showToast('Starter catalog published');
      props.onRefresh();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSeeding(false);
    }
  };

  const announcement = (platformSettings.announcement || '').trim();
  const heroMediaUrl = safeHref(heroBanner.imageUrl);
  const heroImageOptimized =
    heroBanner.mediaType === 'image'
      ? getOptimizedImageUrl(heroMediaUrl, { width: 1600, crop: 'fill' })
      : heroMediaUrl;

  const canShowCta = (label: string, href: string) => {
    if (!label.trim()) return false;
    if (href.startsWith('#')) {
      const target = href.slice(1).split('/')[0].toLowerCase();
      if (target) return isPageEnabled(target);
    }
    return true;
  };

  const renderHeroCta = (label: string, href: string, className: string) => {
    const clean = safeHref(href);
    if (clean.startsWith('#')) {
      return (
        <button
          type="button"
          onClick={() => props.onNavigate(clean)}
          className={className}
        >
          {label}
        </button>
      );
    }
    return (
      <a
        href={clean}
        target="_blank"
        rel="noopener noreferrer"
        className={className}
      >
        {label}
      </a>
    );
  };

  const showPrimaryCta = canShowCta(heroBanner.primaryLabel, heroBanner.primaryHref);
  const showSecondaryCta = canShowCta(heroBanner.secondaryLabel, heroBanner.secondaryHref);

  const firstName = (profile?.displayName || '').trim().split(/\s+/)[0] || '';
  const showLiveShortcut = isPageEnabled('live');
  const showCreateShortcut = isPageEnabled('create');

  const otherUsers = props.users.filter((u) => !u.suspended && u.uid !== profile?.uid);
  const suggestedCreators = otherUsers.filter((u) => !props.followingIds.has(u.uid)).slice(0, 4);
  const fallbackSuggested = suggestedCreators.length > 0 ? suggestedCreators : otherUsers.slice(0, 4);
  const contactsList = [...otherUsers]
    .sort((a, b) => Number(onlineUserIds.has(b.uid)) - Number(onlineUserIds.has(a.uid)))
    .slice(0, 10);
  const shortcutItems = props.ecosystemItems
    .filter(
      (item) =>
        (item.category === 'communities' && isPageEnabled('communities')) ||
        (item.category === 'events' && isPageEnabled('events')),
    )
    .slice(0, 4);

  const handleQuickFollow = async (target: UserProfile) => {
    if (!profile) return signInWithGoogle();
    if (togglingFollowUid === target.uid) return;
    setTogglingFollowUid(target.uid);
    const currentlyFollowing = props.followingIds.has(target.uid);
    try {
      await toggleFollow(profile, target, currentlyFollowing);
      props.onToggleFollowLocal(target.uid, !currentlyFollowing);
      showToast(!currentlyFollowing ? `Following ${target.displayName}` : `Unfollowed ${target.displayName}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setTogglingFollowUid(null);
    }
  };

  const handleOpenContactChat = async (target: UserProfile) => {
    if (!profile) return signInWithGoogle();
    if (!isPageEnabled('messages')) return showToast('Messages is currently turned off.');
    if (openingContactUid === target.uid) return;
    setOpeningContactUid(target.uid);
    try {
      const convoId = await getOrCreateDirectConversation(profile, target);
      props.onNavigate(`#messages/${convoId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setOpeningContactUid(null);
    }
  };

  return (
    <div className="flex items-start justify-center gap-6 2xl:gap-8 w-full">
      {/* Center Facebook-Style Feed Column */}
      <div className="w-full max-w-[680px] min-w-0 space-y-4">
        {announcement && (
          <div className="nenowa-surface rounded-2xl px-4 py-3 text-xs sm:text-sm text-white/90 border border-[#d61fd0]/40 bg-[#d61fd0]/10">
            {announcement}
          </div>
        )}

        {/* Dynamic Admin-Controlled Hero Banner */}
        {heroBanner.enabled && (
          <section className="relative rounded-2xl sm:rounded-3xl overflow-hidden border border-[var(--nenowa-line)] min-h-[190px] sm:min-h-[224px] flex items-end">
            {heroBanner.mediaType === 'video' ? (
              <video
                key={heroMediaUrl}
                src={normalizeVideoPlaybackUrl(heroMediaUrl)}
                poster={getVideoThumbnailUrl(heroMediaUrl) || undefined}
                autoPlay
                loop
                muted
                playsInline
                className="absolute inset-0 w-full h-full object-cover"
              />
            ) : (
              <img
                src={heroImageOptimized}
                alt={heroBanner.title.replace(/\s+/g, ' ').trim() || 'NENOWA banner'}
                className="absolute inset-0 w-full h-full object-cover"
              />
            )}
            {heroBanner.overlayStyle !== 'none' && (
              <div
                className="absolute inset-0"
                style={{
                  background: getHeroOverlayGradient(heroBanner.overlayStyle),
                }}
              />
            )}
            <div className="relative z-10 p-5 sm:p-7 md:p-8 max-w-xl space-y-3">
              <h1 className="text-2xl sm:text-3xl md:text-4xl font-extrabold leading-[1.08] tracking-tight whitespace-pre-line [text-wrap:balance]">
                {heroBanner.title}
              </h1>
              {heroBanner.subtitle.trim() && (
                <p className="text-xs sm:text-sm text-white/80 max-w-md">
                  {heroBanner.subtitle}
                </p>
              )}
              {(showPrimaryCta || showSecondaryCta) && (
                <div className="flex flex-wrap items-center gap-2.5 pt-0.5">
                  {showPrimaryCta &&
                    renderHeroCta(
                      heroBanner.primaryLabel,
                      heroBanner.primaryHref,
                      'nenowa-btn px-5 py-2 rounded-full text-xs sm:text-sm whitespace-nowrap inline-block',
                    )}
                  {showSecondaryCta &&
                    renderHeroCta(
                      heroBanner.secondaryLabel,
                      heroBanner.secondaryHref,
                      'px-5 py-2 rounded-full text-xs sm:text-sm font-medium bg-white/10 hover:bg-white/15 border border-white/15 transition-colors whitespace-nowrap inline-block',
                    )}
                </div>
              )}
            </div>
          </section>
        )}

        {/* Facebook-Style Quick Composer Card */}
        {(showCreateShortcut || showLiveShortcut) && (
          <section className="nenowa-surface rounded-2xl p-3 sm:p-4 space-y-3">
            <div className="flex items-center gap-2.5 sm:gap-3">
              <button
                type="button"
                onClick={() => (profile ? props.onNavigate('#profile') : signInWithGoogle())}
                className="shrink-0 rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-[#d61fd0]"
                aria-label="Open profile"
              >
                <Avatar name={profile?.displayName || 'Guest'} src={profile?.photoURL} size="sm" />
              </button>
              <button
                type="button"
                onClick={() => (profile ? props.onNavigate('#create') : signInWithGoogle())}
                className="flex-1 min-w-0 text-left px-4 py-2.5 rounded-full bg-white/[0.06] hover:bg-white/[0.1] border border-white/[0.08] text-sm text-[var(--nenowa-dim)] transition-colors truncate"
              >
                {firstName ? `What's on your mind, ${firstName}?` : "What's on your mind?"}
              </button>
            </div>
            <div className="border-t border-[var(--nenowa-line)] pt-2 flex items-center gap-1">
              {showLiveShortcut && (
                <button
                  type="button"
                  onClick={() => (profile ? props.onNavigate('#live') : signInWithGoogle())}
                  className="flex-1 min-w-0 flex items-center justify-center gap-2 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-xs sm:text-sm font-medium text-[var(--nenowa-dim)] hover:text-white transition-colors"
                >
                  <Radio className="w-4 h-4 text-rose-400 shrink-0" />
                  <span className="truncate">Live video</span>
                </button>
              )}
              {showCreateShortcut && (
                <button
                  type="button"
                  onClick={() => (profile ? props.onNavigate('#create') : signInWithGoogle())}
                  className="flex-1 min-w-0 flex items-center justify-center gap-2 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-xs sm:text-sm font-medium text-[var(--nenowa-dim)] hover:text-white transition-colors"
                >
                  <ImageIcon className="w-4 h-4 text-emerald-400 shrink-0" />
                  <span className="truncate">Photo/video</span>
                </button>
              )}
              {showCreateShortcut && (
                <button
                  type="button"
                  onClick={() => (profile ? props.onNavigate('#create') : signInWithGoogle())}
                  className="hidden sm:flex flex-1 min-w-0 items-center justify-center gap-2 px-3 py-2 rounded-xl hover:bg-white/[0.06] text-xs sm:text-sm font-medium text-[var(--nenowa-dim)] hover:text-white transition-colors"
                >
                  <Music className="w-4 h-4 text-fuchsia-400 shrink-0" />
                  <span className="truncate">Music/sound</span>
                </button>
              )}
            </div>
          </section>
        )}

        {/* Facebook-Style Vertical 24-Hour Stories Strip */}
        <section className="space-y-2.5" aria-label="24-hour stories">
          <div className="flex gap-2.5 overflow-x-auto pb-1.5 snap-x -mx-1 px-1">
            {/* Create Story Split Card */}
            <button
              type="button"
              onClick={() => (profile ? setStoryModalOpen(true) : signInWithGoogle())}
              className="group relative shrink-0 snap-start w-[104px] sm:w-[116px] md:w-[122px] h-[176px] sm:h-[192px] md:h-[202px] rounded-2xl overflow-hidden nenowa-surface flex flex-col text-center hover:border-[#d61fd0]/50 transition-colors"
            >
              <div className="relative h-[68%] w-full overflow-hidden bg-gradient-to-br from-[#2a1433] via-[#1c1626] to-[#121218] flex items-center justify-center">
                {profile?.photoURL ? (
                  <img
                    src={safeHref(profile.photoURL)}
                    alt={profile.displayName}
                    referrerPolicy="no-referrer"
                    className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                  />
                ) : (
                  <Avatar name={profile?.displayName || 'You'} size="lg" />
                )}
              </div>
              <div className="relative flex-1 w-full bg-[var(--nenowa-card)] flex flex-col items-center justify-end pb-2.5 px-1.5">
                <div className="absolute -top-4 left-1/2 -translate-x-1/2 w-8 h-8 rounded-full nenowa-gradient ring-4 ring-[var(--nenowa-card)] flex items-center justify-center shadow-lg">
                  <Plus className="w-4 h-4 text-white" />
                </div>
                <span className="text-[11px] sm:text-xs font-semibold text-white leading-tight">
                  Create story
                </span>
              </div>
            </button>

            {/* Active Stories */}
            {props.stories.map((s) => (
              <button
                key={s.id}
                type="button"
                onClick={() => setViewingStory(s)}
                className="group relative shrink-0 snap-start w-[104px] sm:w-[116px] md:w-[122px] h-[176px] sm:h-[192px] md:h-[202px] rounded-2xl overflow-hidden text-left border border-white/15 hover:border-white/30 transition-colors"
                style={{ background: s.bgGradient || STORY_GRADIENTS[0] }}
              >
                {s.type === 'photo' && s.mediaUrl && (
                  <img
                    src={safeHref(s.mediaUrl)}
                    alt={s.text || s.authorName}
                    referrerPolicy="no-referrer"
                    className="absolute inset-0 w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                  />
                )}
                {s.type === 'video' && s.mediaUrl && (
                  <video
                    src={normalizeVideoPlaybackUrl(s.mediaUrl)}
                    poster={getVideoThumbnailUrl(s.mediaUrl) || undefined}
                    muted
                    playsInline
                    preload="metadata"
                    className="absolute inset-0 w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                  />
                )}
                <div className="absolute inset-0 bg-gradient-to-t from-black/85 via-black/15 to-black/35" />
                <div className="relative z-10 h-full p-2.5 flex flex-col justify-between">
                  <div className="flex items-start justify-between gap-1">
                    <div className="p-[2px] rounded-full nenowa-gradient shrink-0">
                      <div className="rounded-full ring-2 ring-black/60">
                        <Avatar name={s.authorName} src={s.authorPhoto} size="xs" />
                      </div>
                    </div>
                    {(s.type === 'video' || s.soundUrl) && (
                      <div className="flex items-center gap-0.5 px-1.5 py-0.5 rounded-full bg-black/50 backdrop-blur-sm text-white/95">
                        {s.type === 'video' && <Video className="w-2.5 h-2.5" />}
                        {s.soundUrl && <Music className="w-2.5 h-2.5" />}
                      </div>
                    )}
                  </div>
                  <div className="space-y-0.5">
                    {s.type === 'text' && s.text && (
                      <div className="text-[11px] font-semibold text-white line-clamp-3 leading-snug mb-1.5">
                        {s.text}
                      </div>
                    )}
                    <div className="text-[11px] font-semibold text-white line-clamp-2 leading-tight drop-shadow">
                      {s.authorName}
                    </div>
                  </div>
                </div>
              </button>
            ))}
          </div>
        </section>

        {/* Feed Filter Bar */}
        <div className="nenowa-surface rounded-2xl p-1.5 flex items-center gap-1 overflow-x-auto">
          {(['For You', 'Following', 'Videos', 'Music'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setTab(t)}
              className={`flex-1 min-w-fit px-4 py-2 rounded-xl text-xs sm:text-sm font-semibold transition-colors whitespace-nowrap ${
                tab === t
                  ? 'nenowa-gradient text-white shadow-sm'
                  : 'text-[var(--nenowa-dim)] hover:bg-white/[0.06] hover:text-white'
              }`}
            >
              {t}
            </button>
          ))}
        </div>

        {/* Single-Column Facebook-Style Feed (preserves natural auto-sizing inside PostCard) */}
        {filteredPosts.length > 0 ? (
          <div className="flex flex-col">
            {filteredPosts.map((p) => (
              <PostCard
                key={p.id}
                post={p}
                isSaved={props.savedIds.has(p.id)}
                onChanged={props.onRefresh}
                onShareToChat={props.onShareToChat}
                onToggleSaveLocal={props.onToggleSaveLocal}
              />
            ))}
          </div>
        ) : (
          <div className="nenowa-surface rounded-2xl p-8 text-center space-y-4">
            <h3 className="text-lg font-semibold">No posts in {tab} yet</h3>
            <p className="text-sm text-[var(--nenowa-dim)] max-w-md mx-auto">
              Publish your first text, photo, video, or music update—or populate starter Kampala creator listings to explore the ecosystem right away.
            </p>
            <div className="flex flex-wrap items-center justify-center gap-3">
              <button
                type="button"
                onClick={() => props.onNavigate('#create')}
                className="nenowa-btn px-5 py-2.5 rounded-full text-sm"
              >
                Create a post
              </button>
              {tab === 'For You' && props.posts.length === 0 && (
                <button
                  type="button"
                  disabled={seeding}
                  onClick={handleSeed}
                  className="px-5 py-2.5 rounded-full text-sm bg-white/10 hover:bg-white/15 border border-[var(--nenowa-line)] transition-colors flex items-center gap-2"
                >
                  <Sparkles className="w-4 h-4" />
                  {seeding ? 'Publishing...' : 'Publish starter catalog'}
                </button>
              )}
            </div>
          </div>
        )}

        {/* Mobile, Tablet & Laptop Discovery (shown below feed when extra rail is hidden) */}
        <section className="2xl:hidden space-y-3 pt-2">
          <h2 className="text-base font-bold">Creators you may like</h2>
          <PeopleGrid
            users={otherUsers.slice(0, 6)}
            followingIds={props.followingIds}
            onToggleFollowLocal={props.onToggleFollowLocal}
            onNavigate={props.onNavigate}
            onShareToChat={props.onShareToChat}
          />
        </section>
      </div>

      {/* Extra Home Discovery Rail (Ultrawide displays so toggleable right sidebar stays uncrowded) */}
      <aside
        className="hidden 2xl:flex 2xl:flex-col w-[272px] shrink-0 sticky top-20 self-start gap-4"
        aria-label="Home suggestions"
      >
        {/* Communities & Events Shortcuts */}
        {shortcutItems.length > 0 && (
          <section className="nenowa-surface rounded-2xl p-3.5 space-y-2">
            <div className="flex items-center justify-between px-1">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-[var(--nenowa-dim)]">
                Communities &amp; Events
              </h2>
            </div>
            <div className="space-y-1">
              {shortcutItems.map((item) => {
                const isEvent = item.category === 'events';
                const targetHash = isEvent ? '#events' : '#communities';
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => props.onNavigate(targetHash)}
                    className="w-full flex items-center gap-2.5 px-2 py-2 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                  >
                    <div className="w-9 h-9 rounded-xl overflow-hidden shrink-0 bg-white/10 flex items-center justify-center border border-white/10">
                      {item.imageURL ? (
                        <img
                          src={safeHref(item.imageURL)}
                          alt={item.title}
                          referrerPolicy="no-referrer"
                          className="w-full h-full object-cover"
                        />
                      ) : isEvent ? (
                        <Calendar className="w-4 h-4 text-[#e879f9]" />
                      ) : (
                        <Users className="w-4 h-4 text-[#e879f9]" />
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <div className="text-sm font-medium text-white truncate">{item.title}</div>
                      <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                        {isEvent ? 'Event' : 'Community'}
                        {item.subtitle ? ` · ${item.subtitle}` : ''}
                      </div>
                    </div>
                  </button>
                );
              })}
            </div>
          </section>
        )}

        {/* Suggested Creators */}
        {fallbackSuggested.length > 0 && (
          <section className="nenowa-surface rounded-2xl p-3.5 space-y-2.5">
            <div className="flex items-center justify-between px-1">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-[var(--nenowa-dim)]">
                Suggested for you
              </h2>
              {isPageEnabled('explore') && (
                <button
                  type="button"
                  onClick={() => props.onNavigate('#explore')}
                  className="text-[11px] font-medium text-[#e879f9] hover:underline"
                >
                  See all
                </button>
              )}
            </div>
            <div className="space-y-2">
              {fallbackSuggested.map((u) => {
                const isFollowing = props.followingIds.has(u.uid);
                return (
                  <div key={u.uid} className="flex items-center gap-2.5 px-1">
                    <button
                      type="button"
                      onClick={() => props.onNavigate(`#profile/${u.uid}`)}
                      className="flex items-center gap-2.5 min-w-0 flex-1 text-left group"
                    >
                      <Avatar name={u.displayName} src={u.photoURL} size="sm" />
                      <div className="min-w-0 flex-1">
                        <div className="flex items-center gap-1">
                          <span className="text-sm font-medium text-white truncate group-hover:underline">
                            {u.displayName}
                          </span>
                          {u.verified && <CheckCircle2 className="w-3.5 h-3.5 text-[#d61fd0] shrink-0" />}
                        </div>
                        <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                          @{u.username || u.displayName.toLowerCase().replace(/\s+/g, '')}
                        </div>
                      </div>
                    </button>
                    <button
                      type="button"
                      disabled={togglingFollowUid === u.uid}
                      onClick={() => handleQuickFollow(u)}
                      className={`shrink-0 px-3 py-1 rounded-full text-[11px] font-semibold transition-colors ${
                        isFollowing
                          ? 'bg-white/10 hover:bg-white/15 text-white'
                          : 'nenowa-gradient text-white hover:opacity-90'
                      }`}
                    >
                      {isFollowing ? 'Following' : 'Follow'}
                    </button>
                  </div>
                );
              })}
            </div>
          </section>
        )}

        {/* Contacts (Online-First Direct Chat) */}
        {contactsList.length > 0 && (
          <section className="nenowa-surface rounded-2xl p-3.5 space-y-2">
            <div className="flex items-center justify-between px-1">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-[var(--nenowa-dim)]">
                Contacts
              </h2>
            </div>
            <div className="space-y-0.5">
              {contactsList.map((u) => {
                const isOnline = onlineUserIds.has(u.uid);
                return (
                  <button
                    key={u.uid}
                    type="button"
                    disabled={openingContactUid === u.uid}
                    onClick={() => handleOpenContactChat(u)}
                    className="w-full flex items-center gap-2.5 px-2 py-1.5 rounded-xl hover:bg-white/[0.06] text-left transition-colors"
                  >
                    <Avatar name={u.displayName} src={u.photoURL} size="xs" online={isOnline} />
                    <span className="text-sm text-white/90 truncate flex-1">{u.displayName}</span>
                    {openingContactUid === u.uid && (
                      <MessageCircle className="w-3.5 h-3.5 text-[#e879f9] shrink-0 animate-pulse" />
                    )}
                  </button>
                );
              })}
            </div>
          </section>
        )}
      </aside>

      {/* Story Composer Modal */}
      {storyModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" onClick={resetStoryModal}>
          <form
            onSubmit={handleCreateStory}
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md nenowa-surface rounded-2xl p-5 space-y-4 max-h-[92vh] overflow-y-auto"
          >
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">New 24-hour story</h3>
              <button type="button" onClick={resetStoryModal} aria-label="Close"><X className="w-4 h-4" /></button>
            </div>

            {/* Story mode tabs */}
            <div className="grid grid-cols-3 gap-1.5 p-1 rounded-xl bg-black/30 border border-[var(--nenowa-line)]">
              {(
                [
                  { id: 'text', label: 'Text', icon: Type },
                  { id: 'photo', label: 'Photo', icon: ImageIcon },
                  { id: 'video', label: 'Video', icon: Video },
                ] as const
              ).map(({ id, label, icon: Icon }) => (
                <button
                  key={id}
                  type="button"
                  onClick={() => {
                    if (storyType !== id) {
                      if (storyMediaPreview) URL.revokeObjectURL(storyMediaPreview);
                      setStoryMediaPreview('');
                      setStoryMediaFile(null);
                      setStoryType(id);
                    }
                  }}
                  className={`py-2 px-3 rounded-lg text-xs font-semibold flex items-center justify-center gap-1.5 transition-colors ${
                    storyType === id ? 'nenowa-gradient text-white' : 'text-[var(--nenowa-dim)] hover:text-white'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5" />
                  {label}
                </button>
              ))}
            </div>

            {/* Live Story Preview */}
            <div
              className="relative h-56 rounded-2xl overflow-hidden flex items-center justify-center text-center border border-white/10"
              style={{ background: storyGrad }}
            >
              {storyType === 'photo' && storyMediaPreview && (
                <img src={storyMediaPreview} alt="Story preview" className="absolute inset-0 w-full h-full object-cover" />
              )}
              {storyType === 'video' && storyMediaPreview && (
                <video src={storyMediaPreview} controls playsInline className="w-full h-full object-cover" />
              )}
              {storyType === 'text' ? (
                <textarea
                  value={storyText}
                  onChange={(e) => setStoryText(e.target.value)}
                  maxLength={220}
                  required
                  placeholder="Share a quick moment..."
                  className="relative z-10 w-full h-full p-5 bg-transparent text-white placeholder-white/75 text-center text-lg font-semibold resize-none focus:outline-none flex items-center"
                />
              ) : !storyMediaPreview ? (
                <label className="relative z-10 flex flex-col items-center gap-2 cursor-pointer p-5 text-white/90 hover:text-white">
                  <div className="w-11 h-11 rounded-full bg-black/35 flex items-center justify-center">
                    <Upload className="w-5 h-5" />
                  </div>
                  <span className="text-sm font-semibold">
                    Select {storyType === 'photo' ? 'a photo' : 'a video'} (max 25 MB)
                  </span>
                  <span className="text-[11px] text-white/70">
                    {storyType === 'photo'
                      ? 'JPG, PNG, WebP, or GIF · Shows for 15s'
                      : 'MP4, WebM, or MOV · Max 60 seconds'}
                  </span>
                  <input
                    type="file"
                    accept={storyType === 'photo' ? 'image/*' : 'video/*,.mp4,.mov,.webm,.m4v,.mkv,.3gp'}
                    className="hidden"
                    onChange={(e) => {
                      const f = e.target.files?.[0];
                      e.target.value = '';
                      if (f) void handleSelectStoryMedia(f);
                    }}
                  />
                </label>
              ) : (
                <>
                  {storyType === 'video' && storyVideoDuration !== null && (
                    <span className="absolute top-2.5 left-2.5 z-20 px-2 py-0.5 rounded-full bg-black/70 text-[11px] font-semibold text-white tabular-nums">
                      {formatVideoSecs(storyVideoDuration)} / 1:00
                    </span>
                  )}
                  <label
                    title="Replace media"
                    className="absolute top-2.5 right-2.5 z-20 px-2.5 py-1 rounded-full bg-black/65 text-[11px] font-medium text-white cursor-pointer hover:bg-black/80"
                  >
                    Change
                    <input
                      type="file"
                      accept={storyType === 'photo' ? 'image/*' : 'video/*,.mp4,.mov,.webm,.m4v,.mkv,.3gp'}
                      className="hidden"
                      onChange={(e) => {
                        const f = e.target.files?.[0];
                        e.target.value = '';
                        if (f) void handleSelectStoryMedia(f);
                      }}
                    />
                  </label>
                </>
              )}
              {storyType === 'photo' && storyMediaPreview && storyText.trim() && (
                <div className="absolute inset-x-0 bottom-0 p-3 bg-gradient-to-t from-black/80 to-transparent text-sm font-semibold text-white">
                  {storyText}
                </div>
              )}
            </div>

            {storyType !== 'text' && (
              <input
                value={storyText}
                onChange={(e) => setStoryText(e.target.value)}
                maxLength={220}
                placeholder="Add a caption overlay (optional)"
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2 text-sm"
              />
            )}

            {storyType === 'text' && (
              <div className="flex items-center gap-2">
                {STORY_GRADIENTS.map((g) => (
                  <button
                    key={g}
                    type="button"
                    onClick={() => setStoryGrad(g)}
                    className={`w-7 h-7 rounded-full border-2 ${storyGrad === g ? 'border-white' : 'border-transparent'}`}
                    style={{ background: g }}
                  />
                ))}
              </div>
            )}

            {/* TikTok-Style Sound Attachment */}
            <div className="rounded-xl p-3 bg-black/25 border border-[var(--nenowa-line)] flex flex-wrap items-center justify-between gap-2">
              <div className="text-xs font-semibold text-[var(--nenowa-dim)]">
                Story sound
              </div>
              <SoundDiscButton
                sound={storySound}
                compact
                onClick={() => setStorySoundPickerOpen(true)}
                onRemove={() => setStorySound(null)}
              />
            </div>

            <MediaUploadProgress
              label={storyProgress >= 100 ? 'Upload complete' : 'Uploading story media'}
              progress={storyProgress}
              error={storyError}
              active={storySubmitting && storyProgress > 0}
              onRetry={() => handleCreateStory()}
            />

            <button
              type="submit"
              disabled={storySubmitting}
              className="nenowa-btn w-full py-2.5 rounded-full text-sm disabled:opacity-50"
            >
              {storySubmitting ? 'Publishing story...' : 'Publish story'}
            </button>
          </form>
        </div>
      )}

      <SoundPickerModal
        open={storySoundPickerOpen}
        onClose={() => setStorySoundPickerOpen(false)}
        onSelect={(picked) => setStorySound(picked)}
        musicTracks={musicTracks}
        currentUrl={storySound?.url || ''}
      />

      {/* Story Viewer Modal */}
      {viewingStory && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/85 p-4" onClick={() => setViewingStory(null)}>
          <div
            onClick={(e) => {
              e.stopPropagation();
              if (storyAudioRef.current && viewingStory.soundUrl) {
                storyAudioRef.current.play().catch(() => {});
              }
            }}
            className="relative w-full max-w-sm h-[520px] rounded-3xl overflow-hidden flex flex-col justify-between border border-white/15"
            style={{ background: viewingStory.bgGradient || STORY_GRADIENTS[0] }}
          >
            {/* Top Progress Bar (15s for text/photo, video length capped at 60s) */}
            <div className="absolute top-2.5 inset-x-3 z-20 h-1 rounded-full bg-white/25 overflow-hidden">
              <div
                className="h-full bg-white rounded-full transition-[width] duration-100 ease-linear"
                style={{ width: `${Math.min(100, Math.max(0, viewerProgress))}%` }}
              />
            </div>

            {viewingStory.type === 'photo' && viewingStory.mediaUrl && (
              <img
                src={safeHref(viewingStory.mediaUrl)}
                alt={viewingStory.text || viewingStory.authorName}
                referrerPolicy="no-referrer"
                className="absolute inset-0 w-full h-full object-cover"
              />
            )}
            {viewingStory.type === 'video' && viewingStory.mediaUrl && (
              <video
                ref={storyVideoRef}
                key={viewingStory.id}
                src={normalizeVideoPlaybackUrl(viewingStory.mediaUrl)}
                poster={getVideoThumbnailUrl(viewingStory.mediaUrl) || undefined}
                autoPlay
                playsInline
                onTimeUpdate={(e) => {
                  const v = e.currentTarget;
                  const maxDur = Number.isFinite(v.duration) && v.duration > 0
                    ? Math.min(v.duration, STORY_VIDEO_MAX_SEC)
                    : STORY_VIDEO_MAX_SEC;
                  const pct = Math.min(100, (v.currentTime / maxDur) * 100);
                  setViewerProgress(pct);
                  if (v.currentTime >= STORY_VIDEO_MAX_SEC) {
                    v.pause();
                    advanceOrCloseStory();
                  }
                }}
                onEnded={advanceOrCloseStory}
                className="absolute inset-0 w-full h-full object-contain bg-black"
              />
            )}

            {/* Hidden auto-playing sound attached to this status */}
            {viewingStory.soundUrl && (
              <audio
                ref={storyAudioRef}
                key={`${viewingStory.id}_audio`}
                src={safeHref(viewingStory.soundUrl)}
                autoPlay
                loop
                preload="auto"
                playsInline
                className="hidden"
                aria-hidden="true"
              />
            )}

            <div className="relative z-10 px-5 pt-6 pb-4 bg-gradient-to-b from-black/75 via-black/30 to-transparent flex items-center justify-between">
              <div className="flex items-center gap-2.5 min-w-0">
                <Avatar name={viewingStory.authorName} src={viewingStory.authorPhoto} size="sm" />
                <div className="min-w-0">
                  <div className="text-sm font-semibold text-white truncate">{viewingStory.authorName}</div>
                  <div className="text-[11px] text-white/80">
                    {formatRelativeTime(viewingStory.createdAt)} · {viewingStory.type}
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setViewingStory(null)}
                aria-label="Close story"
                className="p-2 rounded-full bg-black/45 text-white hover:bg-black/65"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {viewingStory.type === 'text' && (
              <p className="relative z-10 px-6 text-2xl font-bold text-white text-center leading-snug break-words">
                {viewingStory.text}
              </p>
            )}

            <div className={`relative z-10 p-5 bg-gradient-to-t from-black/85 via-black/40 to-transparent space-y-2 ${viewingStory.type === 'video' ? 'pointer-events-none' : ''}`}>
              {viewingStory.type !== 'text' && viewingStory.text && (
                <p className="text-sm font-medium text-white leading-snug break-words">{viewingStory.text}</p>
              )}
              <div className="text-center text-[11px] text-white/75">Expires automatically after 24 hours</div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export function PeopleGrid({
  users,
  followingIds,
  onToggleFollowLocal,
  onNavigate,
  onShareToChat,
}: {
  users: UserProfile[];
  followingIds: Set<string>;
  onToggleFollowLocal: (uid: string, following: boolean) => void;
  onNavigate: (hash: string) => void;
  onShareToChat: (item: InternalRefData) => void;
}) {
  const { profile, onlineUserIds, showToast } = useApp();

  const handleFollow = async (target: UserProfile) => {
    if (!profile) return showToast('Sign in to follow creators.');
    const cur = followingIds.has(target.uid);
    onToggleFollowLocal(target.uid, !cur);
    try {
      await toggleFollow(profile, target, cur);
    } catch (err) {
      onToggleFollowLocal(target.uid, cur);
      showToast(getFriendlyError(err));
    }
  };

  const handleMessage = async (target: UserProfile) => {
    if (!profile) return showToast('Sign in to start a conversation.');
    try {
      const convId = await getOrCreateDirectConversation(profile, target);
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  if (users.length === 0) {
    return (
      <div className="nenowa-surface rounded-2xl p-6 text-sm text-[var(--nenowa-dim)]">
        No other creator profiles yet. Share NENOWA or sign in with another account to connect.
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
      {users.map((u) => {
        const isFollowing = followingIds.has(u.uid);
        return (
          <div key={u.uid} className="nenowa-surface rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-3">
              <Avatar name={u.displayName} src={u.photoURL} size="md" online={onlineUserIds.has(u.uid)} />
              <div className="min-w-0">
                <div className="flex items-center gap-1.5">
                  <span className="font-semibold text-sm truncate">{u.displayName}</span>
                  {u.verified && <CheckCircle2 className="w-3.5 h-3.5 text-[#d61fd0] shrink-0" />}
                </div>
                <div className="text-xs text-[var(--nenowa-dim)] truncate">
                  @{u.username} · {u.role.replace('_', ' ')}
                </div>
              </div>
            </div>
            {u.bio && <p className="text-xs text-[var(--nenowa-dim)] line-clamp-2">{u.bio}</p>}
            <div className="flex items-center gap-2 pt-1">
              {profile?.uid !== u.uid && (
                <>
                  <button
                    type="button"
                    onClick={() => handleFollow(u)}
                    className={`flex-1 py-2 px-3 rounded-full text-xs font-semibold transition-colors ${
                      isFollowing ? 'bg-white/10 text-white' : 'nenowa-btn'
                    }`}
                  >
                    {isFollowing ? 'Following' : 'Follow'}
                  </button>
                  <button
                    type="button"
                    onClick={() => handleMessage(u)}
                    className="py-2 px-3 rounded-full text-xs font-medium bg-white/5 hover:bg-white/10 border border-[var(--nenowa-line)]"
                  >
                    Message
                  </button>
                </>
              )}
              <button
                type="button"
                aria-label="Share profile"
                onClick={() =>
                  onShareToChat({
                    kind: 'profile',
                    id: u.uid,
                    title: u.displayName,
                    subtitle: `@${u.username} · ${u.role}`,
                    path: '#discover',
                  })
                }
                className="p-2 rounded-full bg-white/5 hover:bg-white/10"
              >
                <Share2 className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        );
      })}
    </div>
  );
}

export function ExploreView(props: SharedSocialProps & { queryText: string }) {
  const [localQ, setLocalQ] = useState(props.queryText);
  const needle = (localQ || props.queryText || '').trim().toLowerCase();
  const has = (v?: string) => !needle || (v || '').toLowerCase().includes(needle);

  const matchedUsers = props.users.filter((u) => has(u.displayName) || has(u.username) || has(u.role));
  const matchedPosts = props.posts.filter((p) => has(p.text) || has(p.authorName) || has(p.mediaTitle));
  const matchedItems = props.ecosystemItems.filter((i) => has(i.title) || has(i.subtitle) || has(i.category));

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <h1 className="text-2xl font-bold">{needle ? `Results for "${needle}"` : 'Explore NENOWA'}</h1>
        <div className="relative w-full sm:w-72">
          <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            value={localQ}
            onChange={(e) => setLocalQ(e.target.value)}
            placeholder="Search creators, posts, listings..."
            className="w-full rounded-full bg-[var(--nenowa-card)] border border-[var(--nenowa-line)] pl-10 pr-4 py-2 text-sm"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 xl:grid-cols-[1fr_290px] gap-6 items-start">
        <div className="space-y-6 min-w-0">
          <section className="space-y-3">
            <h2 className="text-base font-semibold">Creators ({matchedUsers.length})</h2>
            <PeopleGrid
              users={matchedUsers.slice(0, 6)}
              followingIds={props.followingIds}
              onToggleFollowLocal={props.onToggleFollowLocal}
              onNavigate={props.onNavigate}
              onShareToChat={props.onShareToChat}
            />
          </section>

          <section className="space-y-3">
            <h2 className="text-base font-semibold">Posts ({matchedPosts.length})</h2>
            <div className="columns-1 md:columns-2 gap-4">
              {matchedPosts.map((p) => (
                <PostCard
                  key={p.id}
                  post={p}
                  isSaved={props.savedIds.has(p.id)}
                  onChanged={props.onRefresh}
                  onShareToChat={props.onShareToChat}
                  onToggleSaveLocal={props.onToggleSaveLocal}
                />
              ))}
            </div>
          </section>

          {matchedItems.length > 0 && (
            <section className="space-y-3">
              <h2 className="text-base font-semibold">Communities, Jobs & Gear ({matchedItems.length})</h2>
              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {matchedItems.map((it) => (
                  <button
                    key={it.id}
                    type="button"
                    onClick={() => props.onNavigate(`#${it.category}`)}
                    className="nenowa-surface rounded-2xl p-4 text-left hover:bg-[var(--nenowa-card-hover)] transition-colors"
                  >
                    <div className="text-xs text-[var(--nenowa-dim)] capitalize">{it.category}</div>
                    <div className="font-semibold text-sm mt-1 truncate">{it.title}</div>
                    {it.subtitle && <div className="text-xs text-[var(--nenowa-dim)] mt-0.5 truncate">{it.subtitle}</div>}
                  </button>
                ))}
              </div>
            </section>
          )}
        </div>

        <TrendingHashtagsWidget
          posts={props.posts}
          activeQuery={needle}
          onSelectTag={(tag) => {
            setLocalQ(tag);
            props.onNavigate(tag ? `#explore/${encodeURIComponent(tag)}` : '#explore');
          }}
        />
      </div>
    </div>
  );
}

export function CreateView({
  onCreated,
  musicTracks = [],
}: {
  onCreated: () => void;
  musicTracks?: Post[];
}) {
  const { profile, signInWithGoogle, showToast } = useApp();
  const [type, setType] = useState<PostType>('text');
  const [title, setTitle] = useState('');
  const [text, setText] = useState('');
  const [linkUrl, setLinkUrl] = useState('');
  const [visibility, setVisibility] = useState<'public' | 'followers' | 'private'>('public');
  const [file, setFile] = useState<File | null>(null);
  const [attachedSound, setAttachedSound] = useState<AttachedSound | null>(null);
  const [soundPickerOpen, setSoundPickerOpen] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [uploadError, setUploadError] = useState('');
  const [previewUrl, setPreviewUrl] = useState('');
  const [postVideoDuration, setPostVideoDuration] = useState<number | null>(null);

  if (!profile) {
    return (
      <div className="max-w-lg mx-auto nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <h1 className="text-2xl font-bold">Sign in to publish</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">Share posts, photos, videos, and music tracks with your audience.</p>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
          Continue with Google
        </button>
      </div>
    );
  }

  const handleSubmit = async (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    if (!text.trim() && !file) return showToast('Write something or attach media.');
    if (type === 'video' && postVideoDuration !== null && postVideoDuration > POST_VIDEO_MAX_SEC + 0.5) {
      return showToast('Post videos can be up to 2 minutes (120 seconds) long.');
    }
    setSubmitting(true);
    setUploadError('');
    setUploadProgress(file || attachedSound?.file ? 5 : 0);
    try {
      let mediaUrl = '';
      if (file) {
        const up = await uploadMedia(file, {
          category: type === 'video' ? 'video' : type === 'music' ? 'music' : 'post',
          visibility,
          onProgress: (p) => setUploadProgress(p),
        });
        mediaUrl = up.url;
        if (up.deduplicated) showToast('Reused existing identical upload to save storage');
      }
      let soundUrl = '';
      let finalSoundTitle = '';
      if (type !== 'music' && attachedSound) {
        if (attachedSound.source === 'upload' && attachedSound.file) {
          const upSound = await uploadMedia(attachedSound.file, {
            category: 'music',
            visibility,
            onProgress: (p) => setUploadProgress(p),
          });
          soundUrl = upSound.url;
          finalSoundTitle = formatSoundLabel(attachedSound);
        } else if (attachedSound.url) {
          soundUrl = attachedSound.url;
          finalSoundTitle = formatSoundLabel(attachedSound);
        }
      }
      await createPost(profile, {
        type,
        text,
        mediaUrl,
        mediaTitle: title,
        soundUrl,
        soundTitle: finalSoundTitle,
        linkUrl,
        visibility,
      });
      showToast('Published to NENOWA');
      if (previewUrl) URL.revokeObjectURL(previewUrl);
      setPreviewUrl('');
      setText('');
      setTitle('');
      setLinkUrl('');
      setFile(null);
      setPostVideoDuration(null);
      setAttachedSound(null);
      setSoundPickerOpen(false);
      setUploadProgress(0);
      onCreated();
    } catch (err) {
      const msg = getFriendlyError(err);
      setUploadError(msg);
      showToast(msg);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold">Create post</h1>
        {type !== 'music' && (
          <SoundDiscButton
            sound={attachedSound}
            onClick={() => setSoundPickerOpen(true)}
            onRemove={() => setAttachedSound(null)}
          />
        )}
      </div>
      <form onSubmit={handleSubmit} className="nenowa-surface rounded-2xl p-6 space-y-4">
        <div className="flex flex-wrap gap-2">
          {(['text', 'photo', 'video', 'music', 'link'] as PostType[]).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setType(t)}
              className={`px-4 py-1.5 rounded-full text-xs font-semibold capitalize ${
                type === t ? 'nenowa-gradient text-white' : 'bg-white/5 text-[var(--nenowa-dim)] hover:bg-white/10'
              }`}
            >
              {t}
            </button>
          ))}
        </div>

        {(type === 'video' || type === 'music' || type === 'photo') && (
          <input
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            maxLength={120}
            placeholder={`Title for your ${type} (optional)`}
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-4 py-2.5 text-sm"
          />
        )}

        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          required={!file}
          rows={4}
          maxLength={2000}
          placeholder="What are you creating today? Add #hashtags..."
          className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-4 py-3 text-sm resize-y"
        />

        {type === 'link' && (
          <input
            type="url"
            value={linkUrl}
            onChange={(e) => setLinkUrl(e.target.value)}
            placeholder="https://example.com"
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-4 py-2.5 text-sm"
          />
        )}

        {(type === 'photo' || type === 'video' || type === 'music') && (
          <div className="space-y-3">
            <label className="flex items-center gap-3 p-4 rounded-xl border border-dashed border-[var(--nenowa-line)] bg-black/20 cursor-pointer hover:bg-white/5 transition-colors">
              <Upload className="w-5 h-5 text-[#e879f9] shrink-0" />
              <div className="min-w-0 flex-1">
                <div className="text-sm font-medium truncate">
                  {file
                    ? `${file.name}${type === 'video' && postVideoDuration !== null ? ` · ${formatVideoSecs(postVideoDuration)}` : ''} (click to replace)`
                    : `Upload ${type} file via Media Engine`}
                </div>
                <div className="text-xs text-[var(--nenowa-dim)]">
                  {type === 'video'
                    ? 'Maximum video length for posts is 2 minutes.'
                    : 'Optimized delivery with duplicate prevention. Upload only work you have rights to share.'}
                </div>
              </div>
              <input
                type="file"
                accept={
                  type === 'photo'
                    ? 'image/*'
                    : type === 'video'
                      ? 'video/*,.mp4,.mov,.webm,.m4v,.mkv,.3gp'
                      : 'audio/*,.mp3,.m4a,.wav,.ogg,.aac,.flac,.opus'
                }
                onChange={async (e) => {
                  const picked = e.target.files?.[0] || null;
                  e.target.value = '';
                  if (!picked) return;
                  if (type === 'video') {
                    try {
                      const dur = await probeVideoDuration(picked);
                      if (dur > POST_VIDEO_MAX_SEC + 0.5) {
                        showToast('Post videos can be up to 2 minutes (120 seconds) long.');
                        return;
                      }
                      setPostVideoDuration(dur);
                    } catch {
                      setPostVideoDuration(null);
                    }
                  } else {
                    setPostVideoDuration(null);
                  }
                  if (previewUrl) URL.revokeObjectURL(previewUrl);
                  setFile(picked);
                  setUploadError('');
                  setUploadProgress(0);
                  setPreviewUrl(type === 'photo' || type === 'video' ? URL.createObjectURL(picked) : '');
                }}
                className="hidden"
              />
            </label>
            {previewUrl && type === 'photo' && (
              <div className="relative w-fit max-w-full rounded-xl overflow-hidden border border-[var(--nenowa-line)] bg-black/40">
                <img src={previewUrl} alt="Upload preview" className="block w-auto h-auto max-w-full max-h-[420px]" />
                <button
                  type="button"
                  onClick={() => {
                    URL.revokeObjectURL(previewUrl);
                    setPreviewUrl('');
                    setFile(null);
                  }}
                  className="absolute top-2 right-2 p-1.5 rounded-full bg-black/70 text-white hover:bg-black"
                  aria-label="Remove image"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>
            )}
            {previewUrl && type === 'video' && (
              <div className="relative w-fit max-w-full rounded-xl overflow-hidden border border-[var(--nenowa-line)] bg-black/40">
                <video src={previewUrl} controls playsInline className="block w-auto h-auto max-w-full max-h-[420px]" />
                <button
                  type="button"
                  onClick={() => {
                    URL.revokeObjectURL(previewUrl);
                    setPreviewUrl('');
                    setFile(null);
                  }}
                  className="absolute top-2 right-2 p-1.5 rounded-full bg-black/70 text-white hover:bg-black"
                  aria-label="Remove video"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              </div>
            )}
          </div>
        )}

        {/* TikTok-Style Sound Bar */}
        {type !== 'music' && (
          <div className="rounded-xl p-4 border border-[var(--nenowa-line)] bg-black/20 flex flex-wrap items-center justify-between gap-3">
            <div className="min-w-0">
              <div className="flex items-center gap-2 text-xs font-semibold text-white">
                <Music className="w-4 h-4 text-[#e879f9]" />
                Post sound
              </div>
              <p className="text-[11px] text-[var(--nenowa-dim)] mt-0.5">
                Pick a trending online preview, a NENOWA track, or upload your own audio.
              </p>
            </div>
            <SoundDiscButton
              sound={attachedSound}
              onClick={() => setSoundPickerOpen(true)}
              onRemove={() => setAttachedSound(null)}
            />
          </div>
        )}

        <MediaUploadProgress
          label={uploadProgress >= 100 ? 'Upload verified' : 'Uploading to cloud storage'}
          progress={uploadProgress}
          error={uploadError}
          active={submitting && uploadProgress > 0}
          onRetry={() => handleSubmit()}
        />

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2">
          <select
            value={visibility}
            onChange={(e) => setVisibility(e.target.value as 'public' | 'followers' | 'private')}
            className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-2 text-xs"
          >
            <option value="public">Public</option>
            <option value="followers">Followers only</option>
            <option value="private">Private draft</option>
          </select>
          <button
            type="submit"
            disabled={submitting}
            className="nenowa-btn px-7 py-2.5 rounded-full text-sm disabled:opacity-50"
          >
            {submitting ? 'Publishing...' : 'Publish'}
          </button>
        </div>
      </form>

      <SoundPickerModal
        open={soundPickerOpen}
        onClose={() => setSoundPickerOpen(false)}
        onSelect={(picked) => setAttachedSound(picked)}
        musicTracks={musicTracks}
        currentUrl={attachedSound?.url || ''}
      />
    </div>
  );
}

export function EcosystemView({
  category,
  title,
  actionLabel,
  items,
  membershipIds,
  users,
  onNavigate,
  onToggleMembershipLocal,
  onRefresh,
  onShareToChat,
}: {
  category: EcosystemCategory;
  title: string;
  actionLabel: string;
  items: EcosystemItem[];
  membershipIds: Set<string>;
  users?: UserProfile[];
  onNavigate?: (hash: string) => void;
  onToggleMembershipLocal: (itemId: string, joined: boolean) => void;
  onRefresh: () => void;
  onShareToChat: (item: InternalRefData) => void;
}) {
  const { profile, showToast } = useApp();
  const [composerOpen, setComposerOpen] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newSub, setNewSub] = useState('');
  const [newPrice, setNewPrice] = useState('');
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [imagePreview, setImagePreview] = useState('');
  const [uploadProgress, setUploadProgress] = useState(0);
  const [creating, setCreating] = useState(false);
  const [openingChatId, setOpeningChatId] = useState<string | null>(null);

  const filtered = items.filter((i) => i.category === category);

  const handleOpenCommunityChat = async (item: EcosystemItem) => {
    if (!profile) return showToast('Sign in to join and chat.');
    if (!onNavigate) return;
    setOpeningChatId(item.id);
    try {
      const convId = await openOrCreateCommunityGroup(profile, item);
      if (!membershipIds.has(item.id)) {
        onToggleMembershipLocal(item.id, true);
        toggleMembership(profile.uid, item, false).catch(() => {});
      }
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setOpeningChatId(null);
    }
  };

  const handleInboxCommunityHost = async (item: EcosystemItem) => {
    if (!profile) return showToast('Sign in to message the host.');
    if (!onNavigate || item.authorId === profile.uid) return;
    const host = users?.find((u) => u.uid === item.authorId);
    if (!host) {
      showToast('Host profile is unavailable right now.');
      return;
    }
    setOpeningChatId(item.id);
    try {
      const convId = await getOrCreateDirectConversation(profile, host);
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setOpeningChatId(null);
    }
  };

  const handleToggle = async (item: EcosystemItem) => {
    if (!profile) return showToast('Sign in to save or join listings.');
    const cur = membershipIds.has(item.id);
    onToggleMembershipLocal(item.id, !cur);
    try {
      await toggleMembership(profile.uid, item, cur);
      if (category === 'marketplace' && !cur) {
        await createMarketplaceOrder(profile.uid, item);
        showToast('Added to orders (awaiting payment provider)');
      } else {
        showToast(cur ? 'Removed' : 'Updated');
      }
    } catch (err) {
      onToggleMembershipLocal(item.id, cur);
      showToast(getFriendlyError(err));
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile) return showToast('Sign in to publish listings.');
    setCreating(true);
    try {
      let imageURL: string =
        category === 'marketplace'
          ? NENOWA_IMAGES.marketplaceGear
          : category === 'events'
            ? NENOWA_IMAGES.videoStage
            : category === 'learning'
              ? NENOWA_IMAGES.musicCover
              : NENOWA_IMAGES.creatorHub;
      if (imageFile) {
        const mediaCat =
          category === 'communities'
            ? 'community'
            : category === 'events'
              ? 'event'
              : category === 'marketplace'
                ? 'marketplace'
                : 'creator';
        const up = await uploadMedia(imageFile, {
          category: mediaCat,
          visibility: 'public',
          onProgress: (p) => setUploadProgress(p),
        });
        imageURL = up.url;
      }
      await createEcosystemItem(profile, {
        category,
        title: newTitle,
        subtitle: newSub,
        priceUGX: Number(newPrice || 0),
        imageURL,
      });
      if (imagePreview) URL.revokeObjectURL(imagePreview);
      setImagePreview('');
      setImageFile(null);
      setUploadProgress(0);
      setNewTitle('');
      setNewSub('');
      setNewPrice('');
      setComposerOpen(false);
      showToast('Listing published');
      onRefresh();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setCreating(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold">{title}</h1>
          <p className="text-sm text-[var(--nenowa-dim)]">Live listings stored in the unified NENOWA database.</p>
        </div>
        <button
          type="button"
          onClick={() => (profile ? setComposerOpen(true) : showToast('Sign in to add a listing.'))}
          className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1.5"
        >
          <Plus className="w-3.5 h-3.5" /> Add listing
        </button>
      </div>

      {filtered.length === 0 ? (
        <div className="nenowa-surface rounded-2xl p-8 text-center text-sm text-[var(--nenowa-dim)]">
          No {title.toLowerCase()} listings published yet. Click &ldquo;Add listing&rdquo; to create the first one.
        </div>
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {filtered.map((item) => {
            const joined = membershipIds.has(item.id);
            return (
              <div key={item.id} className="nenowa-surface rounded-2xl overflow-hidden flex flex-col">
                {item.imageURL && (
                  <img
                    src={safeHref(item.imageURL)}
                    alt={item.title}
                    referrerPolicy="no-referrer"
                    className="w-full h-36 object-cover border-b border-[var(--nenowa-line)]"
                  />
                )}
                <div className="p-5 flex-1 flex flex-col gap-2.5">
                  <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
                    <span>{item.authorName}</span>
                    <span aria-hidden="true">·</span>
                    <span className="tabular-nums">{item.membersCount} joined</span>
                  </div>
                  <h3 className="font-semibold text-base leading-snug">{item.title}</h3>
                  {item.subtitle && <p className="text-xs text-[var(--nenowa-dim)]">{item.subtitle}</p>}
                  {item.priceUGX ? (
                    <div className="font-mono text-sm font-semibold text-[#e879f9] tabular-nums">
                      UGX {item.priceUGX.toLocaleString()}
                    </div>
                  ) : null}
                  <div className="mt-auto pt-3 flex items-center gap-2 flex-wrap">
                    <button
                      type="button"
                      onClick={() => handleToggle(item)}
                      className={`flex-1 py-2 px-3 rounded-full text-xs font-semibold flex items-center justify-center gap-1.5 whitespace-nowrap ${
                        joined ? 'bg-white/10 text-white' : 'nenowa-btn'
                      }`}
                    >
                      {joined && <Check className="w-3.5 h-3.5" />}
                      {joined ? (category === 'communities' ? 'Joined' : 'Added (undo)') : actionLabel}
                    </button>
                    {category === 'communities' && onNavigate && (
                      joined ? (
                        <button
                          type="button"
                          disabled={openingChatId === item.id}
                          onClick={() => handleOpenCommunityChat(item)}
                          className="py-2 px-3 rounded-full text-xs font-semibold nenowa-gradient text-white flex items-center gap-1.5 whitespace-nowrap disabled:opacity-50"
                        >
                          <MessageCircle className="w-3.5 h-3.5" />
                          {openingChatId === item.id ? 'Opening...' : 'Group chat'}
                        </button>
                      ) : item.authorId !== profile?.uid ? (
                        <button
                          type="button"
                          disabled={openingChatId === item.id}
                          onClick={() => handleInboxCommunityHost(item)}
                          title="Inbox host before joining"
                          className="py-2 px-3 rounded-full text-xs font-semibold bg-white/10 hover:bg-white/15 flex items-center gap-1.5 whitespace-nowrap disabled:opacity-50"
                        >
                          <MessageCircle className="w-3.5 h-3.5" />
                          Inbox
                        </button>
                      ) : null
                    )}
                    <button
                      type="button"
                      aria-label="Share listing"
                      onClick={() =>
                        onShareToChat({
                          kind: category === 'opportunities' ? 'opportunity' : category === 'communities' ? 'community' : category === 'events' ? 'event' : category === 'marketplace' ? 'marketplace' : 'learning',
                          id: item.id,
                          title: item.title,
                          subtitle: item.subtitle || category,
                          path: `#${category}`,
                        })
                      }
                      className="p-2 rounded-full bg-white/5 hover:bg-white/10"
                    >
                      <Share2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {composerOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" onClick={() => setComposerOpen(false)}>
          <form onSubmit={handleCreate} onClick={(e) => e.stopPropagation()} className="w-full max-w-md nenowa-surface rounded-2xl p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">New {title.slice(0, -1) || title}</h3>
              <button type="button" onClick={() => setComposerOpen(false)}><X className="w-4 h-4" /></button>
            </div>
            <input required value={newTitle} onChange={(e) => setNewTitle(e.target.value)} placeholder="Title" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
            <input value={newSub} onChange={(e) => setNewSub(e.target.value)} placeholder="Details / location / schedule" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
            {(category === 'marketplace' || category === 'opportunities') && (
              <input type="number" min={0} value={newPrice} onChange={(e) => setNewPrice(e.target.value)} placeholder="Amount (UGX)" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm tabular-nums" />
            )}
            <label className="flex items-center gap-3 p-3 rounded-xl border border-dashed border-[var(--nenowa-line)] bg-black/20 cursor-pointer hover:bg-white/5 text-xs">
              {imagePreview ? (
                <img src={imagePreview} alt="Cover preview" className="w-12 h-12 rounded-lg object-cover shrink-0" />
              ) : (
                <ImageIcon className="w-5 h-5 text-[#e879f9] shrink-0" />
              )}
              <span className="truncate">{imageFile ? imageFile.name : 'Upload cover / product image (optional)'}</span>
              <input
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => {
                  const f = e.target.files?.[0];
                  if (!f) return;
                  if (imagePreview) URL.revokeObjectURL(imagePreview);
                  setImageFile(f);
                  setImagePreview(URL.createObjectURL(f));
                }}
              />
            </label>
            <MediaUploadProgress progress={uploadProgress} active={creating && uploadProgress > 0} label="Uploading image" />
            <button type="submit" disabled={creating} className="nenowa-btn w-full py-2.5 rounded-full text-sm disabled:opacity-50">
              {creating ? 'Publishing...' : 'Publish'}
            </button>
          </form>
        </div>
      )}
    </div>
  );
}

export function LiveView({
  onStartLiveRoom,
}: {
  onStartLiveRoom?: (roomName: string, mode: 'audio' | 'video', title: string) => void;
} = {}) {
  const { profile, signInWithGoogle, showToast } = useApp();
  const [liveKitReady, setLiveKitReady] = useState<boolean | null>(null);
  const [roomInput, setRoomInput] = useState('nenowa_stage_main');
  const [roomMode, setRoomMode] = useState<'video' | 'audio'>('video');

  useEffect(() => {
    let cancelled = false;
    fetch('/api/livekit/status')
      .then((r) => r.json())
      .then((d: { configured?: boolean }) => {
        if (!cancelled) setLiveKitReady(Boolean(d.configured));
      })
      .catch(() => {
        if (!cancelled) setLiveKitReady(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const handleJoinRoom = (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile) {
      signInWithGoogle();
      return;
    }
    const sanitized = roomInput.trim().toLowerCase().replace(/[^a-z0-9_-]/g, '_').replace(/_+/g, '_').slice(0, 60);
    if (sanitized.length < 2) {
      showToast('Enter a room name with at least 2 characters.');
      return;
    }
    onStartLiveRoom?.(sanitized.startsWith('nenowa_') ? sanitized : `nenowa_live_${sanitized}`, roomMode, `Live Room: ${roomInput.trim()}`);
  };

  return (
    <div className="max-w-4xl space-y-6">
      <div className="space-y-1">
        <h1 className="text-2xl font-bold">Live Streaming & Media Cloud</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">
          Launch real-time voice and video rooms powered by LiveKit, or manage streaming and media storage providers.
        </p>
      </div>

      <form onSubmit={handleJoinRoom} className="nenowa-surface rounded-2xl p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-3">
            <Radio className={`w-5 h-5 ${liveKitReady ? 'text-emerald-400' : 'text-[#e879f9]'}`} />
            <h2 className="font-semibold">LiveKit Stage & Call Room</h2>
          </div>
          <span
            className={`text-xs font-medium ${
              liveKitReady === null
                ? 'text-[var(--nenowa-dim)]'
                : liveKitReady
                  ? 'text-emerald-400'
                  : 'text-amber-300'
            }`}
          >
            {liveKitReady === null ? 'Checking server...' : liveKitReady ? 'LiveKit connected' : 'Server credentials needed'}
          </span>
        </div>

        <p className="text-sm text-[var(--nenowa-dim)] leading-relaxed">
          {liveKitReady
            ? 'Start or join a real-time LiveKit voice or video room. Share the same room name with others to connect live.'
            : 'Configure LIVEKIT_URL, LIVEKIT_API_KEY, and LIVEKIT_API_SECRET in your server environment to enable live rooms.'}
        </p>

        <div className="flex flex-wrap items-center gap-2.5">
          <input
            value={roomInput}
            onChange={(e) => setRoomInput(e.target.value)}
            maxLength={60}
            placeholder="Room name (e.g. creators_lounge)"
            className="flex-1 min-w-[200px] rounded-full bg-black/30 border border-[var(--nenowa-line)] px-4 py-2 text-sm"
          />
          <select
            value={roomMode}
            onChange={(e) => setRoomMode(e.target.value as 'audio' | 'video')}
            aria-label="Room mode"
            className="rounded-full bg-black/30 border border-[var(--nenowa-line)] px-4 py-2 text-sm"
          >
            <option value="video">Video & audio</option>
            <option value="audio">Audio only</option>
          </select>
          <button
            type="submit"
            disabled={liveKitReady === false || !onStartLiveRoom}
            className="nenowa-btn px-6 py-2 rounded-full text-sm disabled:opacity-50"
          >
            {profile ? 'Join room' : 'Sign in to join'}
          </button>
        </div>
      </form>

      <div className="space-y-3">
        <h2 className="text-base font-semibold">Streaming & Storage Integrations</h2>
        <ExternalIntegrationsPanel filterIds={['cloudinary', 'backblaze_b2', 'mux', 'livekit', 'cloudflare_stream', 'cloudflare_r2']} />
      </div>
    </div>
  );
}

export function WalletView() {
  const { priv, profile, signInWithGoogle } = useApp();
  if (!profile) {
    return (
      <div className="max-w-md nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <Wallet className="w-8 h-8 text-[#e879f9] mx-auto" />
        <h1 className="text-xl font-bold">Creator Wallet</h1>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">Sign in</button>
      </div>
    );
  }
  return (
    <div className="max-w-4xl space-y-6">
      <h1 className="text-2xl font-bold">Wallet</h1>
      <div className="nenowa-surface rounded-2xl p-7 space-y-3">
        <div className="text-xs text-[var(--nenowa-dim)]">Available balance</div>
        <div className="text-4xl font-bold font-mono tabular-nums">
          UGX {(priv?.walletBalanceUGX || 0).toLocaleString()}
        </div>
        <p className="text-sm text-[var(--nenowa-dim)]">
          Deposits, payouts, and creator withdrawals require a verified payment provider integration. Balances are protected from client-side modification.
        </p>
      </div>
      <div className="nenowa-surface rounded-2xl p-6 flex items-center gap-3 text-sm text-[var(--nenowa-dim)]">
        <ShoppingBag className="w-4 h-4 shrink-0" />
        Marketplace order intents are stored in Firestore and visible to administrators inside the Admin Control Center.
      </div>
      <div className="space-y-3">
        <h2 className="text-base font-semibold">Payment Provider Links</h2>
        <ExternalIntegrationsPanel filterIds={['stripe', 'mobile_money']} />
      </div>
    </div>
  );
}

export function NotificationsView({ onNavigate }: { onNavigate: (hash: string) => void }) {
  const { notifications, profile, showToast } = useApp();
  if (!profile) {
    return <div className="nenowa-surface rounded-2xl p-8 text-center text-sm text-[var(--nenowa-dim)]">Sign in to view notifications.</div>;
  }

  return (
    <div className="max-w-2xl space-y-4">
      <div className="flex items-center justify-between">
        <h1 className="text-2xl font-bold">Notifications</h1>
        {notifications.some((n) => !n.read) && (
          <button
            type="button"
            onClick={() => markAllNotificationsRead(notifications).catch((e) => showToast(getFriendlyError(e)))}
            className="text-xs font-medium text-[#e879f9] hover:underline"
          >
            Mark all as read
          </button>
        )}
      </div>
      {notifications.length === 0 ? (
        <div className="nenowa-surface rounded-2xl p-8 text-center space-y-2 text-[var(--nenowa-dim)]">
          <Bell className="w-6 h-6 mx-auto opacity-60" />
          <div className="text-sm">You are all caught up.</div>
        </div>
      ) : (
        <div className="space-y-2.5">
          {notifications.map((n) => (
            <button
              key={n.id}
              type="button"
              onClick={() => {
                if (!n.read) markNotificationRead(n.id).catch(() => {});
                if (n.href) onNavigate(n.href);
              }}
              className={`w-full text-left nenowa-surface rounded-2xl p-4 flex items-start justify-between gap-3 hover:bg-[var(--nenowa-card-hover)] transition-colors ${
                !n.read ? 'border-[#d61fd0]/60' : ''
              }`}
            >
              <div className="min-w-0">
                <div className="text-sm font-semibold">{n.title}</div>
                <div className="text-xs text-[var(--nenowa-dim)] mt-0.5">{n.body}</div>
              </div>
              <div className="text-[11px] text-[var(--nenowa-dim)] whitespace-nowrap shrink-0">
                {formatRelativeTime(n.createdAt)}
              </div>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export function ProfileView(props: SharedSocialProps) {
  const { profile, firebaseUser, isAdmin, isPageEnabled, signInWithGoogle } = useApp();
  if (!profile) {
    return (
      <div className="max-w-md mx-auto nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <h1 className="text-2xl font-bold">Join NENOWA</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">
          Sign in with your Google account to sync posts, messages, saved bookmarks, and your creator studio.
        </p>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
          Continue with Google
        </button>
      </div>
    );
  }
  const canOpenAdmin =
    isAdmin || (Boolean(firebaseUser?.emailVerified) && firebaseUser?.email === 'panzpro006@gmail.com');
  const mine = props.posts.filter((p) => p.authorId === profile.uid);
  return (
    <div className="space-y-6">
      <div className="nenowa-surface rounded-3xl overflow-hidden">
        {profile.coverURL && (
          <div className="h-36 md:h-44 w-full bg-black/40 border-b border-[var(--nenowa-line)]">
            <img
              src={getOptimizedImageUrl(profile.coverURL, { width: 1200, crop: 'limit' })}
              alt={`${profile.displayName} cover`}
              referrerPolicy="no-referrer"
              className="w-full h-full object-cover"
            />
          </div>
        )}
        <div className="p-6 md:p-8 flex flex-col sm:flex-row sm:items-center justify-between gap-5">
          <div className="flex items-center gap-4">
            <Avatar name={profile.displayName} src={profile.photoURL} size="xl" />
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <h1 className="text-2xl font-bold">{profile.displayName}</h1>
                {profile.verified && <CheckCircle2 className="w-5 h-5 text-[#d61fd0]" />}
              </div>
              <div className="text-xs text-[var(--nenowa-dim)]">
                @{profile.username} · {profile.role.replace('_', ' ')} · {profile.location || 'Uganda'}
              </div>
              {profile.bio && <p className="text-sm text-[var(--nenowa-text)]/85 max-w-lg pt-1">{profile.bio}</p>}
            <div className="flex items-center gap-4 pt-2 text-xs text-[var(--nenowa-dim)] tabular-nums">
              <span><b className="text-white">{profile.followersCount}</b> Followers</span>
              <span><b className="text-white">{profile.followingCount}</b> Following</span>
              <span><b className="text-white">{mine.length}</b> Posts</span>
            </div>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          {isPageEnabled('studio') && (
            <button
              type="button"
              onClick={() => props.onNavigate('#studio')}
              className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1.5 whitespace-nowrap"
            >
              <Sparkles className="w-3.5 h-3.5" /> Creator Studio
            </button>
          )}
          <button
            type="button"
            onClick={() => props.onNavigate('#settings')}
            className="px-4 py-2 rounded-full text-xs font-medium bg-white/10 hover:bg-white/15 flex items-center gap-1.5 whitespace-nowrap transition-colors"
          >
            <Settings className="w-3.5 h-3.5" /> Settings
          </button>
          {canOpenAdmin && (
            <button
              type="button"
              onClick={() => props.onNavigate('#admin/overview')}
              className="px-4 py-2 rounded-full text-xs font-semibold bg-[#2f5fe0] hover:bg-[#3b6cf0] text-white flex items-center gap-1.5 whitespace-nowrap transition-colors"
            >
              <ShieldCheck className="w-3.5 h-3.5" /> Admin Panel
            </button>
          )}
        </div>
        </div>
      </div>

      {mine.length > 0 ? (
        <div className="columns-1 md:columns-2 gap-4">
          {mine.map((p) => (
            <PostCard
              key={p.id}
              post={p}
              isSaved={props.savedIds.has(p.id)}
              onChanged={props.onRefresh}
              onShareToChat={props.onShareToChat}
              onToggleSaveLocal={props.onToggleSaveLocal}
            />
          ))}
        </div>
      ) : (
        <div className="nenowa-surface rounded-2xl p-6 text-sm text-[var(--nenowa-dim)]">
          You haven&rsquo;t posted anything yet.
        </div>
      )}
    </div>
  );
}

export function SettingsView() {
  const { profile, priv, refreshProfile, logOut, showToast, signInWithGoogle } = useApp();
  const [displayName, setDisplayName] = useState(profile?.displayName || '');
  const [username, setUsername] = useState(profile?.username || '');
  const [bio, setBio] = useState(profile?.bio || '');
  const [location, setLocation] = useState(profile?.location || '');
  const [role, setRole] = useState<UserRole>(profile?.role || 'creator');
  const [messagingPrivacy, setMessagingPrivacy] = useState(priv?.messagingPrivacy || 'everyone');
  const [showOnlineStatus, setShowOnlineStatus] = useState(priv?.showOnlineStatus ?? true);
  const [showReadReceipts, setShowReadReceipts] = useState(priv?.showReadReceipts ?? true);
  const [photoURL, setPhotoURL] = useState(profile?.photoURL || '');
  const [coverURL, setCoverURL] = useState(profile?.coverURL || '');
  const [avatarProgress, setAvatarProgress] = useState(0);
  const [coverProgress, setCoverProgress] = useState(0);
  const [avatarError, setAvatarError] = useState('');
  const [coverError, setCoverError] = useState('');
  const [saving, setSaving] = useState(false);

  if (!profile) {
    return (
      <div className="max-w-md nenowa-surface rounded-2xl p-8 text-center space-y-4">
        <h1 className="text-xl font-bold">Account Settings</h1>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">Sign in with Google</button>
      </div>
    );
  }

  const handleUploadAvatar = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    setAvatarError('');
    setAvatarProgress(5);
    try {
      const res = await uploadMedia(f, {
        category: 'avatar',
        visibility: 'public',
        relatedEntityType: 'user',
        relatedEntityId: profile.uid,
        onProgress: setAvatarProgress,
      });
      setPhotoURL(res.url);
      await updateUserProfile(profile.uid, { photoURL: res.url });
      await refreshProfile();
      showToast('Profile picture updated');
    } catch (err) {
      const msg = getFriendlyError(err);
      setAvatarError(msg);
      showToast(msg);
    } finally {
      setTimeout(() => setAvatarProgress(0), 1200);
    }
  };

  const handleUploadCover = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    e.target.value = '';
    if (!f) return;
    setCoverError('');
    setCoverProgress(5);
    try {
      const res = await uploadMedia(f, {
        category: 'cover',
        visibility: 'public',
        relatedEntityType: 'user',
        relatedEntityId: profile.uid,
        onProgress: setCoverProgress,
      });
      setCoverURL(res.url);
      await updateUserProfile(profile.uid, { coverURL: res.url });
      await refreshProfile();
      showToast('Cover image updated');
    } catch (err) {
      const msg = getFriendlyError(err);
      setCoverError(msg);
      showToast(msg);
    } finally {
      setTimeout(() => setCoverProgress(0), 1200);
    }
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    try {
      await updateUserProfile(profile.uid, { displayName, username, bio, location, role, photoURL, coverURL });
      await updateUserPrivacy(profile.uid, { messagingPrivacy, showOnlineStatus, showReadReceipts });
      await refreshProfile();
      showToast('Profile and privacy settings saved');
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="max-w-2xl space-y-5">
      <h1 className="text-2xl font-bold">Settings</h1>
      <form onSubmit={handleSave} className="nenowa-surface rounded-2xl p-6 space-y-4">
        <h2 className="font-semibold text-base">Profile & Cover Media</h2>
        <div className="space-y-3">
          <div className="relative h-28 rounded-2xl overflow-hidden border border-[var(--nenowa-line)] bg-black/30 flex items-center justify-center">
            {coverURL ? (
              <img src={getOptimizedImageUrl(coverURL, { width: 960, crop: 'limit' })} alt="Cover" referrerPolicy="no-referrer" className="w-full h-full object-cover" />
            ) : (
              <span className="text-xs text-[var(--nenowa-dim)]">No cover image yet</span>
            )}
            <label className="absolute bottom-2 right-2 px-3 py-1.5 rounded-full text-[11px] font-semibold bg-black/70 hover:bg-black text-white cursor-pointer flex items-center gap-1.5">
              <Upload className="w-3 h-3" /> {coverURL ? 'Replace cover' : 'Upload cover'}
              <input type="file" accept="image/*" onChange={handleUploadCover} className="hidden" />
            </label>
          </div>
          <MediaUploadProgress label="Uploading cover image" progress={coverProgress} error={coverError} active={coverProgress > 0} />

          <div className="flex items-center gap-4">
            <Avatar name={displayName || profile.displayName} src={photoURL} size="lg" />
            <div className="flex-1 space-y-2">
              <div className="flex flex-wrap items-center gap-2">
                <label className="px-4 py-2 rounded-full text-xs font-semibold bg-white/10 hover:bg-white/15 cursor-pointer inline-flex items-center gap-1.5">
                  <Upload className="w-3.5 h-3.5" /> {photoURL ? 'Replace avatar' : 'Upload avatar'}
                  <input type="file" accept="image/*" onChange={handleUploadAvatar} className="hidden" />
                </label>
                {photoURL && (
                  <button
                    type="button"
                    onClick={() => setPhotoURL('')}
                    className="px-3 py-2 rounded-full text-xs text-rose-300 hover:bg-rose-500/15"
                  >
                    Remove
                  </button>
                )}
              </div>
              <MediaUploadProgress label="Uploading profile picture" progress={avatarProgress} error={avatarError} active={avatarProgress > 0} />
            </div>
          </div>
        </div>

        <h2 className="font-semibold text-base pt-2">Public profile</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input value={displayName} onChange={(e) => setDisplayName(e.target.value)} required maxLength={60} placeholder="Display name" className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
          <input value={username} onChange={(e) => setUsername(e.target.value)} required maxLength={40} placeholder="Username" className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <input value={location} onChange={(e) => setLocation(e.target.value)} maxLength={80} placeholder="Location" className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
          <select value={role} onChange={(e) => setRole(e.target.value as UserRole)} className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm">
            <option value="user">Normal User</option>
            <option value="creator">Creator</option>
            <option value="artist">Artist</option>
            <option value="business">Business</option>
            <option value="employer">Employer</option>
          </select>
        </div>
        <textarea value={bio} onChange={(e) => setBio(e.target.value)} rows={3} maxLength={400} placeholder="Short bio" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />

        <div className="pt-3 border-t border-[var(--nenowa-line)] space-y-3">
          <h2 className="font-semibold text-base">Messaging privacy</h2>
          <label className="flex items-center justify-between text-sm">
            <span>Who can message me</span>
            <select value={messagingPrivacy} onChange={(e) => setMessagingPrivacy(e.target.value as 'everyone' | 'followers' | 'nobody')} className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-1.5 text-xs">
              <option value="everyone">Everyone</option>
              <option value="followers">Followers</option>
              <option value="nobody">Nobody</option>
            </select>
          </label>
          <label className="flex items-center justify-between text-sm cursor-pointer">
            <span>Show online status</span>
            <input type="checkbox" checked={showOnlineStatus} onChange={(e) => setShowOnlineStatus(e.target.checked)} className="w-4 h-4 accent-[#d61fd0]" />
          </label>
          <label className="flex items-center justify-between text-sm cursor-pointer">
            <span>Send read receipts</span>
            <input type="checkbox" checked={showReadReceipts} onChange={(e) => setShowReadReceipts(e.target.checked)} className="w-4 h-4 accent-[#d61fd0]" />
          </label>
          <p className="text-xs text-[var(--nenowa-dim)]">
            Security note: NENOWA uses TLS in transit and Firestore rule-enforced access control. View-once messages limit replay inside the app, though external screen or audio capture cannot be technically prevented.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3 pt-2">
          <button type="submit" disabled={saving} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
            {saving ? 'Saving...' : 'Save changes'}
          </button>
          <button type="button" onClick={logOut} className="px-5 py-2.5 rounded-full text-sm bg-white/10 hover:bg-white/15">
            Log out
          </button>
        </div>
      </form>
    </div>
  );
}
