import type { ControllablePageDef, HeroBannerConfig, HeroBannerOverlay, StickerPack } from './types';

export const NENOWA_IMAGES = {
  heroBackdrop: '/src/assets/images/nenowa_hero_backdrop_1798118432680.jpg',
  musicCover: '/src/assets/images/nenowa_music_cover_1798118431874.jpg',
  videoStage: '/src/assets/images/nenowa_video_stage_1798118433511.jpg',
  creatorHub: '/src/assets/images/nenowa_creator_hub_1798118431933.jpg',
  marketplaceGear: '/src/assets/images/nenowa_marketplace_gear_1798118431789.jpg',
} as const;

export const ADMIN_SECTIONS = [
  'Overview',
  'Pages Visibility',
  'Hero Banner',
  'Users',
  'Creators',
  'Content Management',
  'Posts',
  'Videos',
  'Music',
  'Live Streams',
  'Communities',
  'Messages Safety',
  'Opportunities',
  'Jobs',
  'Learning',
  'Events',
  'Marketplace',
  'Orders',
  'Payments',
  'Wallet',
  'Withdrawals',
  'Subscriptions',
  'Monetization',
  'Advertisements',
  'Reports',
  'Moderation',
  'Verification',
  'Notifications',
  'Analytics',
  'AI Management',
  'Storage Management',
  'Platform Settings',
  'Security',
  'Roles and Permissions',
  'Audit Logs',
  'System Health',
] as const;

export const toSlug = (s: string) => s.toLowerCase().replaceAll(' ', '-');

export const CONTROLLABLE_PAGES: ControllablePageDef[] = [
  { id: 'home', label: 'Home', description: 'Main feed, hero banner, and 24h stories', group: 'Core', locked: true },
  { id: 'profile', label: 'Profile', description: 'User profiles and Admin Panel entry button', group: 'Core', locked: true },
  { id: 'settings', label: 'Settings', description: 'Account, avatar, privacy, and preferences', group: 'Core', locked: true },
  { id: 'explore', label: 'Explore', description: 'Trending hashtags, search, and topic discovery', group: 'Media & Discovery' },
  { id: 'watch', label: 'Watch', description: 'Video posts and creator reels feed', group: 'Media & Discovery' },
  { id: 'media', label: 'Media', description: 'Combined photo, video, and audio gallery', group: 'Media & Discovery' },
  { id: 'music', label: 'Music', description: 'Uploaded tracks and audio player feed', group: 'Media & Discovery' },
  { id: 'live', label: 'Live', description: 'Live broadcast rooms and stream links', group: 'Media & Discovery' },
  { id: 'discover', label: 'Discover', description: 'Creator directory and follow suggestions', group: 'Media & Discovery' },
  { id: 'communities', label: 'Communities', description: 'Interest groups and member hubs', group: 'Ecosystem' },
  { id: 'opportunities', label: 'Opportunities', description: 'Jobs, gigs, grants, and collaborations', group: 'Ecosystem' },
  { id: 'learning', label: 'Learning', description: 'Courses, workshops, and tutorials', group: 'Ecosystem' },
  { id: 'events', label: 'Events', description: 'Upcoming concerts, meetups, and RSVPs', group: 'Ecosystem' },
  { id: 'marketplace', label: 'Marketplace', description: 'Products, gear, and creator merch', group: 'Ecosystem' },
  { id: 'create', label: 'Create', description: 'Composer for posts, photos, video, and music', group: 'Account & Tools' },
  { id: 'messages', label: 'Messages', description: 'Real-time direct chats, groups, and voice notes', group: 'Account & Tools' },
  { id: 'notifications', label: 'Notifications', description: 'Activity alerts and mentions inbox', group: 'Account & Tools' },
  { id: 'saved', label: 'Saved', description: 'Bookmarked posts and media', group: 'Account & Tools' },
  { id: 'wallet', label: 'Wallet', description: 'Balance and payout overview', group: 'Account & Tools' },
  { id: 'studio', label: 'Studio', description: 'Creator analytics and publishing workspace', group: 'Account & Tools' },
];

export const LOCKED_PAGE_IDS = new Set(
  CONTROLLABLE_PAGES.filter((p) => p.locked).map((p) => p.id),
);

export const DEFAULT_HERO_BANNER: HeroBannerConfig = {
  enabled: true,
  mediaType: 'image',
  imageUrl: NENOWA_IMAGES.heroBackdrop,
  title: 'NENOWA\nMore Than Social.',
  subtitle:
    'Create. Connect. Discover. Learn. Earn — unified social feeds, real-time messaging, creator studio, and marketplace in one platform.',
  primaryLabel: 'Explore now',
  primaryHref: '#explore',
  secondaryLabel: 'Open Messages',
  secondaryHref: '#messages',
  overlayStyle: 'brand',
};

export function parseDisabledPages(settings: Record<string, string>): Set<string> {
  const raw = settings.disabled_pages;
  if (!raw) return new Set();
  try {
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return new Set();
    return new Set(
      parsed
        .filter((x): x is string => typeof x === 'string')
        .map((x) => x.toLowerCase().trim())
        .filter((id) => id && !LOCKED_PAGE_IDS.has(id)),
    );
  } catch {
    return new Set();
  }
}

export function isVideoMediaUrl(url: string): boolean {
  const lower = url.toLowerCase();
  return (
    lower.includes('/video/upload/') ||
    /\.(mp4|webm|mov|m4v)(\?|#|$)/.test(lower)
  );
}

export function parseHeroBanner(settings: Record<string, string>): HeroBannerConfig {
  const overlayRaw = settings.hero_banner_overlay;
  const overlayStyle: HeroBannerOverlay =
    overlayRaw === 'dark' || overlayRaw === 'subtle' || overlayRaw === 'none' || overlayRaw === 'brand'
      ? overlayRaw
      : DEFAULT_HERO_BANNER.overlayStyle;

  const imageUrl =
    settings.hero_banner_url !== undefined && settings.hero_banner_url.trim()
      ? settings.hero_banner_url.trim()
      : DEFAULT_HERO_BANNER.imageUrl;

  const mediaType: 'image' | 'video' =
    settings.hero_banner_media_type === 'video' || isVideoMediaUrl(imageUrl)
      ? 'video'
      : 'image';

  return {
    enabled: settings.hero_banner_enabled !== 'off',
    mediaType,
    imageUrl,
    title: settings.hero_banner_title !== undefined && settings.hero_banner_title.trim()
      ? settings.hero_banner_title
      : DEFAULT_HERO_BANNER.title,
    subtitle: settings.hero_banner_subtitle !== undefined
      ? settings.hero_banner_subtitle
      : DEFAULT_HERO_BANNER.subtitle,
    primaryLabel: settings.hero_banner_cta_label !== undefined
      ? settings.hero_banner_cta_label
      : DEFAULT_HERO_BANNER.primaryLabel,
    primaryHref: settings.hero_banner_cta_href !== undefined && settings.hero_banner_cta_href.trim()
      ? settings.hero_banner_cta_href.trim()
      : DEFAULT_HERO_BANNER.primaryHref,
    secondaryLabel: settings.hero_banner_secondary_label !== undefined
      ? settings.hero_banner_secondary_label
      : DEFAULT_HERO_BANNER.secondaryLabel,
    secondaryHref: settings.hero_banner_secondary_href !== undefined && settings.hero_banner_secondary_href.trim()
      ? settings.hero_banner_secondary_href.trim()
      : DEFAULT_HERO_BANNER.secondaryHref,
    overlayStyle,
  };
}

export function getHeroOverlayGradient(style: HeroBannerOverlay): string {
  switch (style) {
    case 'dark':
      return 'linear-gradient(95deg, rgba(5,5,10,0.94) 0%, rgba(7,6,15,0.78) 55%, rgba(7,6,15,0.38) 100%)';
    case 'subtle':
      return 'linear-gradient(180deg, rgba(7,6,15,0.12) 0%, rgba(7,6,15,0.68) 100%)';
    case 'none':
      return 'none';
    case 'brand':
    default:
      return 'linear-gradient(95deg, rgba(7,6,15,0.96) 0%, rgba(20,10,48,0.82) 52%, rgba(214,31,208,0.28) 100%)';
  }
}

export const EMOJI_CATEGORIES: Record<string, string[]> = {
  Smileys: ['😀', '😃', '😄', '😁', '😆', '😅', '😂', '🤣', '😊', '😇', '🙂', '😉', '😍', '🥰', '😘', '😎', '🤩', '🥳', '🤔', '🤗', '🤭', '🤫', '😌', '😴', '🤯', '😱', '😢', '😭', '😤', '🔥', '✨', '💯'],
  People: ['👍', '👎', '👏', '🙌', '🤝', '🙏', '✌️', '🤞', '🤟', '🤘', '👌', '💪', '👋', '🤙', '🫶', '❤️', '💜', '💙', '💚', '🖤', '🤍', '🧡', '💛', '💔', '🎉', '👑', '🌟', '💎'],
  Animals: ['🦁', '🐆', '🦅', '🦋', '🐬', '🐺', '🦊', '🐼', '🐨', '🐯', '🐻', '🐶', '🐱', '🐸', '🐢', '🦄'],
  Food: ['☕', '🍵', '🍕', '🍔', '🍟', '🌮', '🍣', '🍜', '🥗', '🍇', '🍉', '🍓', '🥭', '🍍', '🥑', '🍰'],
  Travel: ['✈️', '🚀', '🚗', '🏍️', '🌍', '🗺️', '🏙️', '🌄', '🏖️', '⛰️', '🏟️', '🏠', '📍', '🧭'],
  Activities: ['🎵', '🎶', '🎤', '🎧', '🎸', '🎹', '🥁', '🎬', '📸', '🎨', '🎮', '⚽', '🏀', '🏆', '💃', '🕺'],
  Objects: ['📱', '💻', '🖥️', '🎙️', '📹', '💡', '🔑', '🔒', '📎', '📌', '📦', '💰', '💳', '📈', '📝', '🔔'],
  Symbols: ['✅', '❌', '⚠️', 'ℹ️', '⚡', '💫', '♾️', '➕', '➖', '✔️', '☑️', '🔔', '🔕', '👁️', '🔄', '▶️'],
  Flags: ['🇺🇬', '🇰🇪', '🇹🇿', '🇷🇼', '🇳🇬', '🇬🇭', '🇿🇦', '🇪🇹', '🇪🇬', '🇺🇸', '🇬🇧', '🇨🇦', '🇫🇷', '🇩🇪', '🇯🇵', '🇧🇷'],
};

export const DEFAULT_STICKER_PACKS: StickerPack[] = [
  {
    id: 'nenowa-vibes',
    name: 'NENOWA Vibes',
    category: 'Official',
    official: true,
    stickers: [
      { id: 'nv-fire', label: 'Pure Fire', emoji: '🔥', bg: 'linear-gradient(135deg,#d61fd0,#ff5c38)' },
      { id: 'nv-studio', label: 'In Studio', emoji: '🎙️', bg: 'linear-gradient(135deg,#7b22f5,#3522ee)' },
      { id: 'nv-groove', label: 'Good Vibes', emoji: '🎧', bg: 'linear-gradient(135deg,#9333ea,#d61fd0)' },
      { id: 'nv-crown', label: 'Big Energy', emoji: '👑', bg: 'linear-gradient(135deg,#f59e0b,#d61fd0)' },
      { id: 'nv-clap', label: 'Respect!', emoji: '🙌', bg: 'linear-gradient(135deg,#2f5fe0,#7b22f5)' },
      { id: 'nv-drop', label: 'New Drop', emoji: '🚀', bg: 'linear-gradient(135deg,#3522ee,#06b6d4)' },
    ],
  },
  {
    id: 'creator-reactions',
    name: 'Creator Reactions',
    category: 'Reactions',
    official: true,
    stickers: [
      { id: 'cr-love', label: 'Love This', emoji: '💜', bg: 'linear-gradient(135deg,#6d28d9,#ec4899)' },
      { id: 'cr-100', label: 'Keep Going', emoji: '💯', bg: 'linear-gradient(135deg,#dc2626,#7b22f5)' },
      { id: 'cr-collab', label: "Let's Collab", emoji: '🤝', bg: 'linear-gradient(135deg,#059669,#2f5fe0)' },
      { id: 'cr-dance', label: 'Dance Time', emoji: '💃', bg: 'linear-gradient(135deg,#db2777,#7c3aed)' },
      { id: 'cr-idea', label: 'Genius Idea', emoji: '💡', bg: 'linear-gradient(135deg,#d97706,#9333ea)' },
      { id: 'cr-soon', label: 'Coming Soon', emoji: '⏳', bg: 'linear-gradient(135deg,#4f46e5,#0f172a)' },
    ],
  },
];

export const STORY_GRADIENTS = [
  'linear-gradient(135deg, #d61fd0 0%, #7b22f5 55%, #3522ee 100%)',
  'linear-gradient(135deg, #0f172a 0%, #6d28d9 60%, #db2777 100%)',
  'linear-gradient(135deg, #1d4ed8 0%, #4f46e5 50%, #a21caf 100%)',
  'linear-gradient(135deg, #047857 0%, #0f766e 50%, #312e81 100%)',
  'linear-gradient(135deg, #b45309 0%, #be185d 60%, #4c1d95 100%)',
];

export const URL_REGEX = /(https?:\/\/[^\s<>"']+)/gi;

export function safeHref(raw?: string): string {
  if (!raw) return '#';
  const trimmed = raw.trim();
  if (trimmed.startsWith('#') || trimmed.startsWith('/')) return trimmed;
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return parsed.toString();
    }
  } catch {
    return '#';
  }
  return '#';
}

export function formatRelativeTime(ts: unknown): string {
  if (!ts) return 'Just now';
  let ms = 0;
  if (typeof ts === 'number') ms = ts;
  else if (typeof ts === 'string') ms = Date.parse(ts);
  else if (typeof ts === 'object' && ts !== null && 'toMillis' in ts && typeof (ts as { toMillis: () => number }).toMillis === 'function') {
    ms = (ts as { toMillis: () => number }).toMillis();
  } else if (typeof ts === 'object' && ts !== null && 'seconds' in ts && typeof (ts as { seconds: number }).seconds === 'number') {
    ms = (ts as { seconds: number }).seconds * 1000;
  }
  if (!ms || Number.isNaN(ms)) return 'Just now';
  const diff = Math.max(0, Date.now() - ms);
  if (diff < 60_000) return 'Just now';
  if (diff < 3_600_000) return `${Math.floor(diff / 60_000)}m`;
  if (diff < 86_400_000) return `${Math.floor(diff / 3_600_000)}h`;
  return new Date(ms).toLocaleDateString(undefined, { month: 'short', day: 'numeric' });
}

export function formatClockTime(ts: unknown): string {
  if (!ts) return '';
  let ms = 0;
  if (typeof ts === 'object' && ts !== null && 'toMillis' in ts && typeof (ts as { toMillis: () => number }).toMillis === 'function') {
    ms = (ts as { toMillis: () => number }).toMillis();
  } else if (typeof ts === 'string') {
    ms = Date.parse(ts);
  }
  if (!ms || Number.isNaN(ms)) return '';
  return new Date(ms).toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' });
}

export function formatDuration(seconds?: number): string {
  const s = Math.max(0, Math.round(seconds || 0));
  const m = Math.floor(s / 60);
  const rem = s % 60;
  return `${m}:${String(rem).padStart(2, '0')}`;
}

export function makeSafeId(prefix: string): string {
  const rand = typeof crypto !== 'undefined' && crypto.randomUUID
    ? crypto.randomUUID().replace(/-/g, '').slice(0, 14)
    : `${Date.now()}_${Math.random().toString(36).slice(2, 10)}`;
  return `${prefix}_${rand}`;
}
