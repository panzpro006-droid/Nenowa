export type UserRole =
  | 'user'
  | 'creator'
  | 'artist'
  | 'business'
  | 'employer'
  | 'community_admin'
  | 'moderator'
  | 'admin'
  | 'super_admin';

export interface UserProfile {
  uid: string;
  displayName: string;
  username: string;
  role: UserRole;
  bio?: string;
  location?: string;
  website?: string;
  photoURL?: string;
  coverURL?: string;
  interests?: string[];
  skills?: string[];
  verified: boolean;
  suspended: boolean;
  isPrivate?: boolean;
  followersCount: number;
  followingCount: number;
  postsCount: number;
  lastSeen?: unknown;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface UserPrivate {
  uid: string;
  email: string;
  phone?: string;
  messagingPrivacy: 'everyone' | 'followers' | 'nobody';
  showOnlineStatus: boolean;
  showLastSeen?: boolean;
  showReadReceipts: boolean;
  groupInvitePrivacy?: 'everyone' | 'followers' | 'nobody';
  walletBalanceUGX: number;
  updatedAt?: unknown;
}

export type PostType = 'text' | 'photo' | 'video' | 'music' | 'link' | 'poll';
export type ReactionKind = 'like' | 'love' | 'funny' | 'wow' | 'sad' | 'celebrate';

export interface Post {
  id: string;
  authorId: string;
  authorName: string;
  authorUsername?: string;
  authorPhoto?: string;
  authorVerified?: boolean;
  type: PostType;
  text: string;
  mediaUrl?: string;
  mediaTitle?: string;
  soundUrl?: string;
  soundTitle?: string;
  linkUrl?: string;
  hashtags?: string[];
  visibility: 'public' | 'followers' | 'private';
  status: 'published' | 'removed' | 'scheduled';
  likesCount: number;
  commentsCount: number;
  sharesCount: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface PostComment {
  id: string;
  postId: string;
  authorId: string;
  authorName: string;
  authorPhoto?: string;
  text: string;
  replyToId?: string;
  createdAt?: unknown;
}

export interface Story {
  id: string;
  authorId: string;
  authorName: string;
  authorPhoto?: string;
  type: 'text' | 'photo' | 'video';
  text: string;
  mediaUrl?: string;
  soundUrl?: string;
  soundTitle?: string;
  bgGradient?: string;
  viewsCount?: number;
  expiresAt: string;
  createdAt?: unknown;
}

export type EcosystemCategory = 'communities' | 'opportunities' | 'learning' | 'events' | 'marketplace';

export interface EcosystemItem {
  id: string;
  category: EcosystemCategory;
  title: string;
  subtitle?: string;
  description?: string;
  priceUGX?: number;
  imageURL?: string;
  authorId: string;
  authorName: string;
  membersCount: number;
  status: 'active' | 'archived';
  createdAt?: unknown;
}

export interface LinkPreviewData {
  url: string;
  domain: string;
  title: string;
  description: string;
  image: string;
}

export interface InternalRefData {
  kind: 'profile' | 'post' | 'video' | 'music' | 'community' | 'opportunity' | 'learning' | 'event' | 'marketplace';
  id: string;
  title: string;
  subtitle: string;
  path: string;
}

export interface ConversationMemberMeta {
  displayName: string;
  username?: string;
  photoURL?: string;
  verified?: boolean;
}

export interface Conversation {
  id: string;
  type: 'direct' | 'group';
  visibility?: 'private' | 'public';
  title?: string;
  description?: string;
  photoURL?: string;
  createdBy: string;
  memberIds: string[];
  memberMeta?: Record<string, ConversationMemberMeta>;
  adminIds: string[];
  lastMessageText?: string;
  lastMessageType?: string;
  lastMessageSenderId?: string;
  lastMessageAt?: unknown;
  archivedBy?: string[];
  mutedBy?: string[];
  createdAt?: unknown;
  updatedAt?: unknown;
}

export type MessageType = 'text' | 'voice' | 'image' | 'video' | 'file' | 'sticker' | 'internal_ref' | 'system';

export interface ChatMessage {
  id: string;
  conversationId: string;
  senderId: string;
  senderName: string;
  senderPhoto?: string;
  type: MessageType;
  text?: string;
  mediaUrl?: string;
  mediaName?: string;
  mediaMime?: string;
  mediaSize?: number;
  mediaDuration?: number;
  stickerId?: string;
  stickerLabel?: string;
  stickerColor?: string;
  viewOnce: boolean;
  consumed: boolean;
  openedAt?: unknown;
  openedBy?: string;
  replyToId?: string;
  replyToSender?: string;
  replyToPreview?: string;
  replyToType?: string;
  linkPreview?: LinkPreviewData;
  internalRef?: InternalRefData;
  reactions?: Record<string, string[]>;
  pinned?: boolean;
  edited?: boolean;
  deleted: boolean;
  starredBy?: string[];
  status: 'sent' | 'delivered' | 'read';
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface ViewOncePayload {
  conversationId: string;
  messageId: string;
  senderId: string;
  kind: 'text' | 'voice';
  text?: string;
  token?: string;
  mediaMime?: string;
  mediaDuration?: number;
}

export interface AppNotification {
  id: string;
  recipientId: string;
  actorId: string;
  actorName: string;
  type: string;
  title: string;
  body: string;
  href: string;
  read: boolean;
  createdAt?: unknown;
}

export interface ReportRecord {
  id: string;
  reporterId: string;
  targetType: 'post' | 'user' | 'message' | 'comment';
  targetId: string;
  reason: string;
  status: 'pending' | 'resolved' | 'dismissed';
  createdAt?: unknown;
}

export interface AuditLogRecord {
  id: string;
  actorId: string;
  actorName: string;
  action: string;
  targetType: string;
  targetId: string;
  details: string;
  createdAt?: unknown;
}

export interface StickerDef {
  id: string;
  label: string;
  emoji: string;
  bg: string;
}

export interface StickerPack {
  id: string;
  name: string;
  category: string;
  official: boolean;
  stickers: StickerDef[];
}

export interface OrderRecord {
  id: string;
  buyerId: string;
  itemId: string;
  itemTitle: string;
  amountUGX: number;
  status: 'pending_provider' | 'paid' | 'fulfilled' | 'cancelled';
  createdAt?: unknown;
}

export type MediaProvider = 'cloudinary' | 'backblaze_b2' | 'mux' | 'local';
export type MediaCategory =
  | 'avatar'
  | 'cover'
  | 'post'
  | 'story'
  | 'video'
  | 'music'
  | 'community'
  | 'event'
  | 'marketplace'
  | 'chat'
  | 'creator'
  | 'group_icon'
  | 'sticker';

export interface MediaFile {
  id: string;
  ownerId: string;
  provider: MediaProvider;
  cloudinaryPublicId?: string;
  cloudinaryAssetId?: string;
  resourceType: 'image' | 'video' | 'raw';
  deliveryType: 'upload' | 'authenticated' | 'private';
  mediaCategory: MediaCategory;
  originalFilename: string;
  mimeType: string;
  fileSize: number;
  width?: number;
  height?: number;
  duration?: number;
  sha256?: string;
  secureUrl: string;
  thumbnailUrl?: string;
  visibility: 'public' | 'followers' | 'private';
  uploadStatus: 'pending' | 'ready' | 'failed' | 'deleted';
  errorMessage?: string;
  relatedEntityType?: string;
  relatedEntityId?: string;
  createdAt?: unknown;
  updatedAt?: unknown;
  deletedAt?: string;
}

export interface StorageLimits {
  maxImageMB: number;
  maxVideoMB: number;
  maxAudioMB: number;
  maxDocMB: number;
  warningThresholdPct: number;
  allowCloudinaryVideo: boolean;
}

export interface StorageStatsResponse {
  configured: boolean;
  provider: 'cloudinary' | 'local';
  providers: {
    cloudinary: boolean;
    backblazeB2: boolean;
    mux: boolean;
  };
  limits: StorageLimits;
  local: {
    fileCount: number;
    totalBytes: number;
    images: number;
    videos: number;
    audio: number;
    docs: number;
  };
  cloudinary: {
    plan: string;
    lastUpdated: string;
    totalObjects: number;
    storageBytes: number;
    storageLimitBytes: number;
    storageCredits: number;
    bandwidthBytes: number;
    bandwidthLimitBytes: number;
    bandwidthCredits: number;
    transformations: number;
    transformationsLimit: number;
    transformationsCredits: number;
    creditsUsed: number;
    creditsLimit: number;
    creditsUsedPct: number;
  } | null;
  warnings: string[];
  error?: string;
}

export type HeroBannerOverlay = 'brand' | 'dark' | 'subtle' | 'none';

export interface HeroBannerConfig {
  enabled: boolean;
  mediaType: 'image' | 'video';
  imageUrl: string;
  title: string;
  subtitle: string;
  primaryLabel: string;
  primaryHref: string;
  secondaryLabel: string;
  secondaryHref: string;
  overlayStyle: HeroBannerOverlay;
}

export interface ControllablePageDef {
  id: string;
  label: string;
  description: string;
  group: 'Core' | 'Media & Discovery' | 'Ecosystem' | 'Account & Tools';
  locked?: boolean;
}
