import {
  addDoc,
  arrayRemove,
  arrayUnion,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  increment,
  limit,
  orderBy,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import {
  BOOTSTRAPPED_ADMIN_EMAIL,
  auth,
  db,
  handleFirestoreError,
  OperationType,
} from '../lib/firebase';
import { DEFAULT_STICKER_PACKS, makeSafeId, NENOWA_IMAGES, URL_REGEX } from '../lib/assets';
import type {
  AppNotification,
  AuditLogRecord,
  ChatMessage,
  Conversation,
  EcosystemCategory,
  EcosystemItem,
  InternalRefData,
  LinkPreviewData,
  MessageType,
  OrderRecord,
  Post,
  PostComment,
  PostType,
  ReactionKind,
  ReportRecord,
  StickerPack,
  Story,
  UserPrivate,
  UserProfile,
  UserRole,
  ViewOncePayload,
} from '../lib/types';

// ---- Server Media & Preview API Helpers ----
export async function uploadMediaFile(
  file: File | Blob,
  filename?: string,
  category: import('../lib/types').MediaCategory = 'post',
  onProgress?: (percent: number) => void,
): Promise<{
  url: string;
  thumbnailUrl?: string;
  originalName: string;
  mime: string;
  size: number;
  deduplicated?: boolean;
}> {
  const { uploadMedia } = await import('./mediaService');
  const res = await uploadMedia(file, {
    category,
    filename,
    onProgress,
  });
  return {
    url: res.url,
    thumbnailUrl: res.thumbnailUrl,
    originalName: res.originalName,
    mime: res.mime,
    size: res.size,
    deduplicated: res.deduplicated,
  };
}

export async function uploadViewOnceMedia(file: File | Blob, filename?: string): Promise<{
  token: string;
  mime: string;
  size: number;
}> {
  const form = new FormData();
  form.append('file', file, filename || 'voice-once.webm');
  const res = await fetch('/api/upload-view-once', { method: 'POST', body: form });
  if (!res.ok) {
    const err = await res.json().catch(() => ({ error: 'Secure upload failed' }));
    throw new Error(err.error || 'Secure upload failed');
  }
  return res.json();
}

export async function claimViewOnceMedia(token: string): Promise<Blob> {
  const res = await fetch(`/api/view-once/claim/${encodeURIComponent(token)}`, { method: 'POST' });
  if (!res.ok) {
    const err = await res.json().catch(() => ({ error: 'This view-once message has already been opened and expired.' }));
    throw new Error(err.error || 'Media unavailable');
  }
  return res.blob();
}

export async function fetchLinkPreview(url: string): Promise<LinkPreviewData | null> {
  try {
    const res = await fetch('/api/link-preview', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ url }),
    });
    if (!res.ok) return null;
    const data = (await res.json()) as LinkPreviewData;
    if (!data?.url || !data?.domain) return null;
    return data;
  } catch {
    return null;
  }
}

export function extractFirstUrl(text: string): string | null {
  const match = text.match(URL_REGEX);
  return match?.[0] || null;
}

// ---- User & Auth Sync ----
export async function syncUserOnSignIn(firebaseUser: {
  uid: string;
  displayName: string | null;
  email: string | null;
  photoURL: string | null;
  emailVerified: boolean;
}): Promise<{ profile: UserProfile; priv: UserPrivate; isAdmin: boolean }> {
  const userRef = doc(db, 'users', firebaseUser.uid);
  const privRef = doc(db, 'usersPrivate', firebaseUser.uid);

  let profileSnap;
  try {
    profileSnap = await getDoc(userRef);
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, `users/${firebaseUser.uid}`);
  }

  const baseName = (firebaseUser.displayName || firebaseUser.email?.split('@')[0] || 'Creator').slice(0, 60);
  const slugName = baseName.toLowerCase().replace(/[^a-z0-9]/g, '').slice(0, 20) || 'creator';
  const username = `${slugName}_${firebaseUser.uid.slice(0, 4)}`.toLowerCase();

  let profile: UserProfile;
  if (!profileSnap.exists()) {
    const isSuper = firebaseUser.emailVerified && firebaseUser.email === BOOTSTRAPPED_ADMIN_EMAIL;
    profile = {
      uid: firebaseUser.uid,
      displayName: baseName,
      username,
      role: isSuper ? 'super_admin' : 'creator',
      bio: '',
      location: 'Kampala, Uganda',
      website: '',
      photoURL: (firebaseUser.photoURL || '').slice(0, 500),
      coverURL: '',
      interests: [],
      skills: [],
      verified: false,
      suspended: false,
      isPrivate: false,
      followersCount: 0,
      followingCount: 0,
      postsCount: 0,
    };
    try {
      await setDoc(userRef, {
        ...profile,
        lastSeen: serverTimestamp(),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } catch (error) {
      handleFirestoreError(error, OperationType.CREATE, `users/${firebaseUser.uid}`);
    }
  } else {
    profile = profileSnap.data() as UserProfile;
    try {
      await updateDoc(userRef, {
        lastSeen: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } catch {
      // Non-fatal presence touch
    }
  }

  let privSnap;
  try {
    privSnap = await getDoc(privRef);
  } catch (error) {
    handleFirestoreError(error, OperationType.GET, `usersPrivate/${firebaseUser.uid}`);
  }

  let priv: UserPrivate;
  if (!privSnap.exists()) {
    priv = {
      uid: firebaseUser.uid,
      email: (firebaseUser.email || '').slice(0, 160),
      phone: '',
      messagingPrivacy: 'everyone',
      showOnlineStatus: true,
      showLastSeen: true,
      showReadReceipts: true,
      groupInvitePrivacy: 'everyone',
      walletBalanceUGX: 0,
    };
    try {
      await setDoc(privRef, {
        ...priv,
        updatedAt: serverTimestamp(),
      });
    } catch (error) {
      handleFirestoreError(error, OperationType.CREATE, `usersPrivate/${firebaseUser.uid}`);
    }
  } else {
    priv = privSnap.data() as UserPrivate;
  }

  let isAdmin = firebaseUser.emailVerified && firebaseUser.email === BOOTSTRAPPED_ADMIN_EMAIL;
  if (!isAdmin) {
    try {
      const adminSnap = await getDoc(doc(db, 'admins', firebaseUser.uid));
      isAdmin = adminSnap.exists();
    } catch {
      isAdmin = false;
    }
  }

  return { profile, priv, isAdmin };
}

export async function updateUserProfile(
  uid: string,
  patch: Partial<Pick<UserProfile, 'displayName' | 'username' | 'bio' | 'location' | 'website' | 'photoURL' | 'coverURL' | 'role' | 'isPrivate' | 'interests' | 'skills'>>,
) {
  const safePatch: Record<string, unknown> = { updatedAt: serverTimestamp() };
  if (patch.displayName !== undefined) safePatch.displayName = patch.displayName.trim().slice(0, 60);
  if (patch.username !== undefined) safePatch.username = patch.username.trim().toLowerCase().replace(/[^a-z0-9._-]/g, '').slice(0, 40);
  if (patch.bio !== undefined) safePatch.bio = patch.bio.slice(0, 400);
  if (patch.location !== undefined) safePatch.location = patch.location.slice(0, 80);
  if (patch.website !== undefined) safePatch.website = patch.website.slice(0, 200);
  if (patch.photoURL !== undefined) safePatch.photoURL = patch.photoURL.slice(0, 500);
  if (patch.coverURL !== undefined) safePatch.coverURL = patch.coverURL.slice(0, 500);
  if (patch.isPrivate !== undefined) safePatch.isPrivate = patch.isPrivate;
  if (patch.role && ['user', 'creator', 'artist', 'business', 'employer'].includes(patch.role)) {
    safePatch.role = patch.role;
  }
  if (patch.interests) safePatch.interests = patch.interests.slice(0, 10);
  if (patch.skills) safePatch.skills = patch.skills.slice(0, 10);

  try {
    await updateDoc(doc(db, 'users', uid), safePatch);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `users/${uid}`);
  }
}

export async function updateUserPrivacy(
  uid: string,
  patch: Partial<Pick<UserPrivate, 'phone' | 'messagingPrivacy' | 'showOnlineStatus' | 'showLastSeen' | 'showReadReceipts' | 'groupInvitePrivacy'>>,
) {
  try {
    await updateDoc(doc(db, 'usersPrivate', uid), {
      ...patch,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `usersPrivate/${uid}`);
  }
}

export async function listUsers(max = 60): Promise<UserProfile[]> {
  try {
    const q = query(collection(db, 'users'), limit(max));
    const snap = await getDocs(q);
    return snap.docs.map((d) => d.data() as UserProfile);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'users');
  }
}

export async function listMyFollowingIds(uid: string): Promise<Set<string>> {
  try {
    const q = query(collection(db, 'follows'), where('followerId', '==', uid), limit(200));
    const snap = await getDocs(q);
    return new Set(snap.docs.map((d) => (d.data() as { followingId: string }).followingId));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'follows');
  }
}

export async function toggleFollow(me: UserProfile, target: UserProfile, currentlyFollowing: boolean) {
  const followId = `${me.uid}_${target.uid}`;
  const ref = doc(db, 'follows', followId);
  try {
    if (currentlyFollowing) {
      await deleteDoc(ref);
      await updateDoc(doc(db, 'users', target.uid), { followersCount: increment(-1), updatedAt: serverTimestamp() }).catch(() => {});
      await updateDoc(doc(db, 'users', me.uid), { followingCount: increment(-1), updatedAt: serverTimestamp() }).catch(() => {});
    } else {
      await setDoc(ref, {
        followerId: me.uid,
        followingId: target.uid,
        createdAt: serverTimestamp(),
      });
      await updateDoc(doc(db, 'users', target.uid), { followersCount: increment(1), updatedAt: serverTimestamp() }).catch(() => {});
      await updateDoc(doc(db, 'users', me.uid), { followingCount: increment(1), updatedAt: serverTimestamp() }).catch(() => {});
      await pushNotification(target.uid, me, 'follow', 'New follower', `${me.displayName} started following you`, '#/discover');
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `follows/${followId}`);
  }
}

export async function toggleBlockUser(blockerId: string, blockedId: string, currentlyBlocked: boolean) {
  const id = `${blockerId}_${blockedId}`;
  try {
    if (currentlyBlocked) {
      await deleteDoc(doc(db, 'blocks', id));
    } else {
      await setDoc(doc(db, 'blocks', id), { blockerId, blockedId, createdAt: serverTimestamp() });
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `blocks/${id}`);
  }
}

// ---- Posts, Comments, Reactions, Stories, Saves ----
export async function listPublicPosts(max = 40): Promise<Post[]> {
  try {
    const q = query(
      collection(db, 'posts'),
      where('visibility', '==', 'public'),
      orderBy('createdAt', 'desc'),
      limit(max),
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => ({ ...(d.data() as Post), id: d.id })).filter((p) => p.status !== 'removed');
  } catch {
    // Fallback without orderBy index if database is newly provisioned
    try {
      const q2 = query(collection(db, 'posts'), where('visibility', '==', 'public'), limit(max));
      const snap = await getDocs(q2);
      return snap.docs.map((d) => ({ ...(d.data() as Post), id: d.id })).filter((p) => p.status !== 'removed');
    } catch (error) {
      handleFirestoreError(error, OperationType.LIST, 'posts');
    }
  }
}

export async function createPost(
  author: UserProfile,
  payload: {
    type: PostType;
    text: string;
    mediaUrl?: string;
    mediaTitle?: string;
    soundUrl?: string;
    soundTitle?: string;
    linkUrl?: string;
    visibility?: 'public' | 'followers' | 'private';
  },
): Promise<Post> {
  const id = makeSafeId('post');
  const hashtags = Array.from(new Set((payload.text.match(/#[a-zA-Z0-9_]+/g) || []).slice(0, 10)));
  const data: Post = {
    id,
    authorId: author.uid,
    authorName: author.displayName.slice(0, 60),
    authorUsername: author.username.slice(0, 40),
    authorPhoto: (author.photoURL || '').slice(0, 500),
    authorVerified: Boolean(author.verified),
    type: payload.type,
    text: payload.text.trim().slice(0, 2000),
    mediaUrl: (payload.mediaUrl || '').slice(0, 600),
    mediaTitle: (payload.mediaTitle || '').slice(0, 120),
    soundUrl: (payload.soundUrl || '').slice(0, 600),
    soundTitle: (payload.soundTitle || '').slice(0, 120),
    linkUrl: (payload.linkUrl || '').slice(0, 500),
    hashtags,
    visibility: payload.visibility || 'public',
    status: 'published',
    likesCount: 0,
    commentsCount: 0,
    sharesCount: 0,
  };
  try {
    await setDoc(doc(db, 'posts', id), {
      ...data,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await updateDoc(doc(db, 'users', author.uid), {
      postsCount: increment(1),
      updatedAt: serverTimestamp(),
    }).catch(() => {});
    return data;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `posts/${id}`);
  }
}

export async function deletePost(postId: string) {
  try {
    await deleteDoc(doc(db, 'posts', postId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, `posts/${postId}`);
  }
}

export async function togglePostReaction(post: Post, me: UserProfile, reaction: ReactionKind = 'like'): Promise<boolean> {
  const ref = doc(db, 'posts', post.id, 'reactions', me.uid);
  try {
    const snap = await getDoc(ref);
    if (snap.exists() && (snap.data() as { reaction: string }).reaction === reaction) {
      await deleteDoc(ref);
      await updateDoc(doc(db, 'posts', post.id), { likesCount: increment(-1), updatedAt: serverTimestamp() });
      return false;
    }
    const wasNew = !snap.exists();
    await setDoc(ref, { userId: me.uid, reaction, createdAt: serverTimestamp() });
    if (wasNew) {
      await updateDoc(doc(db, 'posts', post.id), { likesCount: increment(1), updatedAt: serverTimestamp() });
      if (post.authorId !== me.uid) {
        await pushNotification(post.authorId, me, 'reaction', 'New reaction', `${me.displayName} reacted to your post`, '#/home');
      }
    }
    return true;
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `posts/${post.id}/reactions/${me.uid}`);
  }
}

export async function listComments(postId: string): Promise<PostComment[]> {
  try {
    const q = query(collection(db, 'posts', postId, 'comments'), orderBy('createdAt', 'asc'), limit(50));
    const snap = await getDocs(q);
    return snap.docs.map((d) => ({ ...(d.data() as PostComment), id: d.id }));
  } catch {
    const q2 = query(collection(db, 'posts', postId, 'comments'), limit(50));
    const snap = await getDocs(q2);
    return snap.docs.map((d) => ({ ...(d.data() as PostComment), id: d.id }));
  }
}

export async function addComment(post: Post, me: UserProfile, text: string): Promise<PostComment> {
  const id = makeSafeId('cmt');
  const comment: PostComment = {
    id,
    postId: post.id,
    authorId: me.uid,
    authorName: me.displayName.slice(0, 60),
    authorPhoto: (me.photoURL || '').slice(0, 500),
    text: text.trim().slice(0, 800),
  };
  try {
    await setDoc(doc(db, 'posts', post.id, 'comments', id), {
      ...comment,
      createdAt: serverTimestamp(),
    });
    await updateDoc(doc(db, 'posts', post.id), {
      commentsCount: increment(1),
      updatedAt: serverTimestamp(),
    });
    if (post.authorId !== me.uid) {
      await pushNotification(post.authorId, me, 'comment', 'New comment', `${me.displayName}: ${comment.text.slice(0, 80)}`, '#/home');
    }
    return comment;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `posts/${post.id}/comments/${id}`);
  }
}

export async function listSavedPostIds(uid: string): Promise<Set<string>> {
  try {
    const q = query(collection(db, 'savedItems'), where('userId', '==', uid), limit(150));
    const snap = await getDocs(q);
    return new Set(snap.docs.map((d) => (d.data() as { postId: string }).postId));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'savedItems');
  }
}

export async function toggleSavePost(uid: string, postId: string, currentlySaved: boolean) {
  const id = `${uid}_${postId}`;
  try {
    if (currentlySaved) await deleteDoc(doc(db, 'savedItems', id));
    else await setDoc(doc(db, 'savedItems', id), { userId: uid, postId, createdAt: serverTimestamp() });
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `savedItems/${id}`);
  }
}

export async function listStories(max = 20): Promise<Story[]> {
  try {
    const snap = await getDocs(query(collection(db, 'stories'), limit(max)));
    const now = Date.now();
    return snap.docs
      .map((d) => ({ ...(d.data() as Story), id: d.id }))
      .filter((s) => !s.expiresAt || Date.parse(s.expiresAt) > now);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'stories');
  }
}

export async function createStory(
  me: UserProfile,
  payload: {
    type: 'text' | 'photo' | 'video';
    text: string;
    mediaUrl?: string;
    soundUrl?: string;
    soundTitle?: string;
    bgGradient?: string;
  },
): Promise<Story> {
  const id = makeSafeId('story');
  const expiresAt = new Date(Date.now() + 24 * 60 * 60 * 1000).toISOString();
  const story: Story = {
    id,
    authorId: me.uid,
    authorName: me.displayName.slice(0, 60),
    authorPhoto: (me.photoURL || '').slice(0, 500),
    type: payload.type,
    text: payload.text.trim().slice(0, 280),
    mediaUrl: (payload.mediaUrl || '').slice(0, 600),
    soundUrl: (payload.soundUrl || '').slice(0, 600),
    soundTitle: (payload.soundTitle || '').slice(0, 120),
    bgGradient: payload.bgGradient || 'linear-gradient(135deg,#d61fd0,#7b22f5,#3522ee)',
    viewsCount: 0,
    expiresAt,
  };
  try {
    await setDoc(doc(db, 'stories', id), { ...story, createdAt: serverTimestamp() });
    return story;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `stories/${id}`);
  }
}

// ---- Ecosystem (Communities, Opportunities, Learning, Events, Marketplace) ----
export async function listEcosystemItems(category?: EcosystemCategory, max = 50): Promise<EcosystemItem[]> {
  try {
    const q = category
      ? query(collection(db, 'ecosystemItems'), where('category', '==', category), limit(max))
      : query(collection(db, 'ecosystemItems'), limit(max));
    const snap = await getDocs(q);
    return snap.docs.map((d) => ({ ...(d.data() as EcosystemItem), id: d.id }));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'ecosystemItems');
  }
}

export async function createEcosystemItem(
  me: UserProfile,
  payload: {
    category: EcosystemCategory;
    title: string;
    subtitle?: string;
    description?: string;
    priceUGX?: number;
    imageURL?: string;
  },
): Promise<EcosystemItem> {
  const id = makeSafeId('item');
  const item: EcosystemItem = {
    id,
    category: payload.category,
    title: payload.title.trim().slice(0, 120),
    subtitle: (payload.subtitle || '').trim().slice(0, 240),
    description: (payload.description || '').trim().slice(0, 1500),
    priceUGX: Math.max(0, Math.round(payload.priceUGX || 0)),
    imageURL: (payload.imageURL || '').slice(0, 500),
    authorId: me.uid,
    authorName: me.displayName.slice(0, 60),
    membersCount: 1,
    status: 'active',
  };
  try {
    await setDoc(doc(db, 'ecosystemItems', id), { ...item, createdAt: serverTimestamp() });
    return item;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `ecosystemItems/${id}`);
  }
}

export async function listMyMemberships(uid: string): Promise<Set<string>> {
  try {
    const q = query(collection(db, 'memberships'), where('userId', '==', uid), limit(200));
    const snap = await getDocs(q);
    return new Set(snap.docs.map((d) => (d.data() as { itemId: string }).itemId));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'memberships');
  }
}

export async function toggleMembership(uid: string, item: EcosystemItem, joined: boolean) {
  const id = `${uid}_${item.id}`;
  try {
    if (joined) {
      await deleteDoc(doc(db, 'memberships', id));
      await updateDoc(doc(db, 'ecosystemItems', item.id), { membersCount: increment(-1) }).catch(() => {});
    } else {
      await setDoc(doc(db, 'memberships', id), {
        userId: uid,
        category: item.category,
        itemId: item.id,
        itemTitle: item.title.slice(0, 120),
        createdAt: serverTimestamp(),
      });
      await updateDoc(doc(db, 'ecosystemItems', item.id), { membersCount: increment(1) }).catch(() => {});
    }
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `memberships/${id}`);
  }
}

export async function createMarketplaceOrder(buyerId: string, item: EcosystemItem): Promise<OrderRecord> {
  const id = makeSafeId('ord');
  const order: OrderRecord = {
    id,
    buyerId,
    itemId: item.id,
    itemTitle: item.title.slice(0, 120),
    amountUGX: Math.max(0, Math.round(item.priceUGX || 0)),
    status: 'pending_provider',
  };
  try {
    await setDoc(doc(db, 'orders', id), { ...order, createdAt: serverTimestamp() });
    return order;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `orders/${id}`);
  }
}

// ---- WhatsApp-Style Messaging ----
export async function getOrCreateDirectConversation(me: UserProfile, other: UserProfile): Promise<string> {
  const sorted = [me.uid, other.uid].sort();
  const convId = `dm_${sorted[0].slice(0, 20)}_${sorted[1].slice(0, 20)}`;
  const ref = doc(db, 'conversations', convId);
  try {
    const snap = await getDoc(ref);
    if (!snap.exists()) {
      await setDoc(ref, {
        id: convId,
        type: 'direct',
        title: '',
        description: '',
        createdBy: me.uid,
        memberIds: [me.uid, other.uid],
        adminIds: [me.uid, other.uid],
        memberMeta: {
          [me.uid]: { displayName: me.displayName, username: me.username, photoURL: me.photoURL || '', verified: Boolean(me.verified) },
          [other.uid]: { displayName: other.displayName, username: other.username, photoURL: other.photoURL || '', verified: Boolean(other.verified) },
        },
        lastMessageText: '',
        lastMessageType: 'text',
        lastMessageSenderId: '',
        archivedBy: [],
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
    return convId;
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `conversations/${convId}`);
  }
}

export async function createGroupConversation(
  me: UserProfile,
  title: string,
  description: string,
  others: UserProfile[],
  photoURL = '',
  visibility: 'private' | 'public' = 'private',
): Promise<string> {
  const convId = makeSafeId('grp');
  const memberIds = Array.from(new Set([me.uid, ...others.map((u) => u.uid)])).slice(0, 50);
  const memberMeta: Conversation['memberMeta'] = {
    [me.uid]: { displayName: me.displayName, username: me.username, photoURL: me.photoURL || '', verified: Boolean(me.verified) },
  };
  for (const u of others) {
    memberMeta[u.uid] = { displayName: u.displayName, username: u.username, photoURL: u.photoURL || '', verified: Boolean(u.verified) };
  }
  try {
    await setDoc(doc(db, 'conversations', convId), {
      id: convId,
      type: 'group',
      visibility,
      title: title.trim().slice(0, 80),
      description: description.trim().slice(0, 300),
      photoURL: photoURL.slice(0, 500),
      createdBy: me.uid,
      memberIds,
      adminIds: [me.uid],
      memberMeta,
      lastMessageText: `${me.displayName} created group "${title.trim()}"`,
      lastMessageType: 'system',
      lastMessageSenderId: me.uid,
      archivedBy: [],
      mutedBy: [],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    return convId;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `conversations/${convId}`);
  }
}

export async function listPublicGroups(max = 30): Promise<Conversation[]> {
  try {
    const q = query(
      collection(db, 'conversations'),
      where('type', '==', 'group'),
      where('visibility', '==', 'public'),
      limit(max),
    );
    const snap = await getDocs(q);
    return snap.docs.map((d) => ({ ...(d.data() as Conversation), id: d.id }));
  } catch {
    return [];
  }
}

export async function getConversationIfAccessible(convId: string): Promise<Conversation | null> {
  try {
    const snap = await getDoc(doc(db, 'conversations', convId));
    if (!snap.exists()) return null;
    return { ...(snap.data() as Conversation), id: snap.id };
  } catch {
    return null;
  }
}

export async function joinPublicGroup(conv: Conversation, me: UserProfile): Promise<void> {
  if (conv.memberIds.includes(me.uid)) return;
  const nextMembers = Array.from(new Set([...conv.memberIds, me.uid])).slice(0, 50);
  const nextMeta: Conversation['memberMeta'] = {
    ...(conv.memberMeta || {}),
    [me.uid]: {
      displayName: me.displayName,
      username: me.username,
      photoURL: me.photoURL || '',
      verified: Boolean(me.verified),
    },
  };
  try {
    await updateDoc(doc(db, 'conversations', conv.id), {
      memberIds: nextMembers,
      memberMeta: nextMeta,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${conv.id}`);
  }
}

export async function openOrCreateCommunityGroup(
  me: UserProfile,
  item: EcosystemItem,
): Promise<string> {
  const safeId = `comm_${item.id.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 90)}`;
  const ref = doc(db, 'conversations', safeId);
  try {
    const snap = await getDoc(ref);
    if (!snap.exists()) {
      await setDoc(ref, {
        id: safeId,
        type: 'group',
        visibility: 'public',
        title: item.title.trim().slice(0, 80),
        description: (item.subtitle || item.description || '').trim().slice(0, 300),
        photoURL: (item.imageURL || '').slice(0, 500),
        createdBy: me.uid,
        memberIds: [me.uid],
        adminIds: [me.uid],
        memberMeta: {
          [me.uid]: {
            displayName: me.displayName,
            username: me.username,
            photoURL: me.photoURL || '',
            verified: Boolean(me.verified),
          },
        },
        lastMessageText: `${me.displayName} opened community chat`,
        lastMessageType: 'system',
        lastMessageSenderId: me.uid,
        archivedBy: [],
        mutedBy: [],
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      const existing = { ...(snap.data() as Conversation), id: snap.id };
      if (!existing.memberIds.includes(me.uid)) {
        await joinPublicGroup(existing, me);
      }
    }
    return safeId;
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `conversations/${safeId}`);
  }
}

export async function toggleArchiveConversation(convId: string, uid: string, currentlyArchived: boolean) {
  try {
    await updateDoc(doc(db, 'conversations', convId), {
      archivedBy: currentlyArchived ? arrayRemove(uid) : arrayUnion(uid),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}`);
  }
}

export async function toggleMuteConversation(convId: string, uid: string, currentlyMuted: boolean) {
  try {
    await updateDoc(doc(db, 'conversations', convId), {
      mutedBy: currentlyMuted ? arrayRemove(uid) : arrayUnion(uid),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}`);
  }
}

export async function updateGroupInfo(
  convId: string,
  patch: { title?: string; description?: string; photoURL?: string; visibility?: 'private' | 'public' },
) {
  const safe: Record<string, unknown> = { updatedAt: serverTimestamp() };
  if (patch.title !== undefined) safe.title = patch.title.trim().slice(0, 80);
  if (patch.description !== undefined) safe.description = patch.description.trim().slice(0, 300);
  if (patch.photoURL !== undefined) safe.photoURL = patch.photoURL.slice(0, 500);
  if (patch.visibility !== undefined) safe.visibility = patch.visibility;
  try {
    await updateDoc(doc(db, 'conversations', convId), safe);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}`);
  }
}

export async function updateGroupMembers(
  convId: string,
  memberIds: string[],
  adminIds: string[],
  memberMeta: Conversation['memberMeta'],
) {
  try {
    await updateDoc(doc(db, 'conversations', convId), {
      memberIds: memberIds.slice(0, 50),
      adminIds: adminIds.slice(0, 20),
      memberMeta,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}`);
  }
}

export async function leaveGroupConversation(conv: Conversation, uid: string) {
  const nextMembers = conv.memberIds.filter((id) => id !== uid);
  if (nextMembers.length === 0) return;
  let nextAdmins = conv.adminIds.filter((id) => id !== uid);
  if (nextAdmins.length === 0) {
    nextAdmins = [nextMembers[0]];
  }
  try {
    await updateDoc(doc(db, 'conversations', conv.id), {
      memberIds: nextMembers,
      adminIds: nextAdmins,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${conv.id}`);
  }
}

export async function isUserBlocked(blockerId: string, blockedId: string): Promise<boolean> {
  try {
    const snap = await getDoc(doc(db, 'blocks', `${blockerId}_${blockedId}`));
    return snap.exists();
  } catch {
    return false;
  }
}

export async function sendChatMessage(
  conv: Conversation,
  me: UserProfile,
  opts: {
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
    viewOnce?: boolean;
    viewOnceToken?: string;
    replyTo?: ChatMessage | null;
    internalRef?: InternalRefData;
  },
): Promise<string> {
  const msgId = makeSafeId('msg');
  const isViewOnce = Boolean(opts.viewOnce && (opts.type === 'text' || opts.type === 'voice'));

  let linkPreview: LinkPreviewData | undefined;
  if (!isViewOnce && opts.type === 'text' && opts.text) {
    const foundUrl = extractFirstUrl(opts.text);
    if (foundUrl) {
      linkPreview = (await fetchLinkPreview(foundUrl)) || undefined;
    }
  }

  const baseMsg: Record<string, unknown> = {
    id: msgId,
    conversationId: conv.id,
    senderId: me.uid,
    senderName: me.displayName.slice(0, 60),
    senderPhoto: (me.photoURL || '').slice(0, 500),
    type: opts.type,
    // View-once messages never store raw protected text/media in the visible message record
    text: isViewOnce ? '' : (opts.text || '').slice(0, 4000),
    mediaUrl: isViewOnce ? '' : (opts.mediaUrl || '').slice(0, 600),
    mediaName: (opts.mediaName || '').slice(0, 160),
    mediaMime: (opts.mediaMime || '').slice(0, 100),
    mediaSize: opts.mediaSize || 0,
    mediaDuration: opts.mediaDuration || 0,
    stickerId: (opts.stickerId || '').slice(0, 80),
    stickerLabel: (opts.stickerLabel || '').slice(0, 80),
    stickerColor: (opts.stickerColor || '').slice(0, 40),
    viewOnce: isViewOnce,
    consumed: false,
    pinned: false,
    edited: false,
    deleted: false,
    starredBy: [],
    status: 'delivered',
    reactions: {},
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  if (opts.replyTo) {
    baseMsg.replyToId = opts.replyTo.id;
    baseMsg.replyToSender = opts.replyTo.senderName.slice(0, 60);
    baseMsg.replyToPreview = (
      opts.replyTo.deleted
        ? 'Message deleted'
        : opts.replyTo.viewOnce
          ? 'View-once message'
          : opts.replyTo.type === 'voice'
            ? 'Voice message'
            : opts.replyTo.type === 'sticker'
              ? `Sticker: ${opts.replyTo.stickerLabel || ''}`
              : opts.replyTo.text || opts.replyTo.mediaName || opts.replyTo.type
    ).slice(0, 200);
    baseMsg.replyToType = opts.replyTo.type;
  }

  if (linkPreview) baseMsg.linkPreview = linkPreview;
  if (opts.internalRef) baseMsg.internalRef = opts.internalRef;

  const previewSummary = isViewOnce
    ? opts.type === 'voice'
      ? '1 View-once voice message'
      : '1 View-once message'
    : opts.type === 'voice'
      ? 'Voice message'
      : opts.type === 'sticker'
        ? `Sticker: ${opts.stickerLabel || 'Sticker'}`
        : opts.type === 'internal_ref'
          ? `Shared ${opts.internalRef?.kind || 'item'}: ${opts.internalRef?.title || ''}`
          : opts.type === 'image'
            ? 'Photo'
            : opts.type === 'video'
              ? 'Video'
              : opts.type === 'file'
                ? opts.mediaName || 'Attachment'
                : (opts.text || '').slice(0, 120);

  try {
    const batch = writeBatch(db);
    const msgRef = doc(db, 'conversations', conv.id, 'messages', msgId);
    batch.set(msgRef, baseMsg);

    if (isViewOnce) {
      const payloadRef = doc(db, 'conversations', conv.id, 'viewOncePayloads', msgId);
      batch.set(payloadRef, {
        conversationId: conv.id,
        messageId: msgId,
        senderId: me.uid,
        kind: opts.type === 'voice' ? 'voice' : 'text',
        text: opts.type === 'text' ? (opts.text || '').slice(0, 4000) : '',
        token: opts.type === 'voice' ? (opts.viewOnceToken || '') : '',
        mediaMime: opts.mediaMime || '',
        mediaDuration: opts.mediaDuration || 0,
        createdAt: serverTimestamp(),
      });
    }

    batch.update(doc(db, 'conversations', conv.id), {
      lastMessageText: previewSummary.slice(0, 240),
      lastMessageType: opts.type,
      lastMessageSenderId: me.uid,
      lastMessageAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    await batch.commit();

    // Send targeted notifications to recipients
    const recipients = conv.memberIds.filter((id) => id !== me.uid).slice(0, 10);
    for (const rId of recipients) {
      pushNotification(rId, me, 'message', `Message from ${me.displayName}`, previewSummary, `#/messages/${conv.id}`).catch(() => {});
    }
    return msgId;
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `conversations/${conv.id}/messages/${msgId}`);
  }
}

export async function openViewOnceMessage(
  convId: string,
  msgId: string,
  uid: string,
): Promise<{ kind: 'text' | 'voice'; text?: string; audioUrl?: string; duration?: number }> {
  const msgRef = doc(db, 'conversations', convId, 'messages', msgId);
  const payloadRef = doc(db, 'conversations', convId, 'viewOncePayloads', msgId);

  let payloadData: ViewOncePayload;
  try {
    payloadData = await runTransaction(db, async (tx) => {
      const mSnap = await tx.get(msgRef);
      if (!mSnap.exists()) throw new Error('Message not found.');
      const m = mSnap.data() as ChatMessage;
      if (m.senderId === uid) {
        throw new Error('View-once messages can only be opened by the recipient.');
      }
      if (m.consumed) {
        throw new Error('This view-once message has already been opened and expired.');
      }
      const pSnap = await tx.get(payloadRef);
      if (!pSnap.exists()) {
        throw new Error('This view-once message is no longer available.');
      }
      const payload = pSnap.data() as ViewOncePayload;
      tx.update(msgRef, {
        consumed: true,
        openedAt: serverTimestamp(),
        openedBy: uid,
        status: 'read',
        updatedAt: serverTimestamp(),
      });
      tx.delete(payloadRef);
      return payload;
    });
  } catch (error) {
    if (error instanceof Error && (error.message.includes('already been opened') || error.message.includes('only be opened'))) {
      throw error;
    }
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/viewOncePayloads/${msgId}`);
  }

  if (payloadData.kind === 'voice' && payloadData.token) {
    const blob = await claimViewOnceMedia(payloadData.token);
    return {
      kind: 'voice',
      audioUrl: URL.createObjectURL(blob),
      duration: payloadData.mediaDuration || 0,
    };
  }
  return {
    kind: 'text',
    text: payloadData.text || '',
  };
}

export async function toggleMessageReaction(convId: string, msg: ChatMessage, uid: string, emoji: string) {
  const reactions = { ...(msg.reactions || {}) };
  const current = new Set(reactions[emoji] || []);
  if (current.has(uid)) current.delete(uid);
  else current.add(uid);
  if (current.size === 0) delete reactions[emoji];
  else reactions[emoji] = Array.from(current).slice(0, 50);

  try {
    await updateDoc(doc(db, 'conversations', convId, 'messages', msg.id), {
      reactions,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/messages/${msg.id}`);
  }
}

export async function togglePinMessage(convId: string, msg: ChatMessage) {
  try {
    await updateDoc(doc(db, 'conversations', convId, 'messages', msg.id), {
      pinned: !msg.pinned,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/messages/${msg.id}`);
  }
}

export async function toggleStarMessage(convId: string, msg: ChatMessage, uid: string) {
  const starred = (msg.starredBy || []).includes(uid);
  try {
    await updateDoc(doc(db, 'conversations', convId, 'messages', msg.id), {
      starredBy: starred ? arrayRemove(uid) : arrayUnion(uid),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/messages/${msg.id}`);
  }
}

export async function editChatMessage(convId: string, msgId: string, newText: string) {
  try {
    await updateDoc(doc(db, 'conversations', convId, 'messages', msgId), {
      text: newText.trim().slice(0, 4000),
      edited: true,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/messages/${msgId}`);
  }
}

export async function deleteChatMessage(convId: string, msgId: string) {
  try {
    await updateDoc(doc(db, 'conversations', convId, 'messages', msgId), {
      text: '',
      deleted: true,
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `conversations/${convId}/messages/${msgId}`);
  }
}

// ---- Notifications ----
export async function pushNotification(
  recipientId: string,
  actor: Pick<UserProfile, 'uid' | 'displayName'>,
  type: string,
  title: string,
  body: string,
  href: string,
) {
  if (recipientId === actor.uid) return;
  const id = makeSafeId('ntf');
  try {
    await setDoc(doc(db, 'notifications', id), {
      id,
      recipientId,
      actorId: actor.uid,
      actorName: actor.displayName.slice(0, 60),
      type,
      title: title.slice(0, 120),
      body: body.slice(0, 300),
      href: href.slice(0, 200),
      read: false,
      createdAt: serverTimestamp(),
    });
  } catch {
    // Notifications must not break primary social actions
  }
}

export async function markNotificationRead(id: string) {
  try {
    await updateDoc(doc(db, 'notifications', id), { read: true });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `notifications/${id}`);
  }
}

export async function markAllNotificationsRead(list: AppNotification[]) {
  const unread = list.filter((n) => !n.read);
  if (!unread.length) return;
  const batch = writeBatch(db);
  for (const n of unread.slice(0, 50)) {
    batch.update(doc(db, 'notifications', n.id), { read: true });
  }
  await batch.commit();
}

// ---- Reports, Stickers & Admin ----
export async function submitReport(
  reporterId: string,
  targetType: 'post' | 'user' | 'message' | 'comment',
  targetId: string,
  reason: string,
) {
  const id = makeSafeId('rpt');
  try {
    await setDoc(doc(db, 'reports', id), {
      id,
      reporterId,
      targetType,
      targetId: targetId.slice(0, 128),
      reason: reason.trim().slice(0, 400) || 'Reported for review',
      status: 'pending',
      createdAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `reports/${id}`);
  }
}

export async function listReports(): Promise<ReportRecord[]> {
  try {
    const snap = await getDocs(query(collection(db, 'reports'), limit(100)));
    return snap.docs.map((d) => ({ ...(d.data() as ReportRecord), id: d.id }));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'reports');
  }
}

export async function updateReportStatus(reportId: string, status: 'resolved' | 'dismissed', admin: UserProfile) {
  try {
    await updateDoc(doc(db, 'reports', reportId), { status });
    await writeAuditLog(admin, `Report ${status}`, 'report', reportId, `Marked report as ${status}`);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `reports/${reportId}`);
  }
}

export async function adminSetUserFlags(
  admin: UserProfile,
  targetUid: string,
  patch: { verified?: boolean; suspended?: boolean; role?: UserRole },
) {
  try {
    await updateDoc(doc(db, 'users', targetUid), {
      ...patch,
      updatedAt: serverTimestamp(),
    });
    await writeAuditLog(admin, 'Updated user status', 'user', targetUid, JSON.stringify(patch));
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `users/${targetUid}`);
  }
}

export async function adminRemovePost(admin: UserProfile, postId: string) {
  try {
    await updateDoc(doc(db, 'posts', postId), { status: 'removed', updatedAt: serverTimestamp() });
    await writeAuditLog(admin, 'Removed post', 'post', postId, 'Post removed via moderation console');
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `posts/${postId}`);
  }
}

export async function listAuditLogs(): Promise<AuditLogRecord[]> {
  try {
    const snap = await getDocs(query(collection(db, 'auditLogs'), orderBy('createdAt', 'desc'), limit(100)));
    return snap.docs.map((d) => ({ ...(d.data() as AuditLogRecord), id: d.id }));
  } catch {
    const snap = await getDocs(query(collection(db, 'auditLogs'), limit(100)));
    return snap.docs.map((d) => ({ ...(d.data() as AuditLogRecord), id: d.id }));
  }
}

export async function writeAuditLog(
  actor: Pick<UserProfile, 'uid' | 'displayName'>,
  action: string,
  targetType: string,
  targetId: string,
  details: string,
) {
  const id = makeSafeId('aud');
  try {
    await setDoc(doc(db, 'auditLogs', id), {
      id,
      actorId: actor.uid,
      actorName: actor.displayName.slice(0, 60),
      action: action.slice(0, 120),
      targetType: targetType.slice(0, 60),
      targetId: targetId.slice(0, 128),
      details: details.slice(0, 500),
      createdAt: serverTimestamp(),
    });
  } catch {
    // Non-blocking audit fallback
  }
}

export async function listStickerPacks(): Promise<StickerPack[]> {
  try {
    const snap = await getDocs(query(collection(db, 'stickerPacks'), limit(30)));
    if (snap.empty) return DEFAULT_STICKER_PACKS;
    return snap.docs.map((d) => ({ ...(d.data() as StickerPack), id: d.id }));
  } catch {
    return DEFAULT_STICKER_PACKS;
  }
}

export async function saveStickerPack(pack: StickerPack, admin: UserProfile) {
  try {
    await setDoc(doc(db, 'stickerPacks', pack.id), pack);
    await writeAuditLog(admin, 'Published sticker pack', 'stickerPack', pack.id, pack.name);
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `stickerPacks/${pack.id}`);
  }
}

export async function listOrders(): Promise<OrderRecord[]> {
  try {
    const snap = await getDocs(query(collection(db, 'orders'), limit(100)));
    return snap.docs.map((d) => ({ ...(d.data() as OrderRecord), id: d.id }));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'orders');
  }
}

export async function updateOrderStatus(
  orderId: string,
  status: OrderRecord['status'],
  admin: UserProfile,
) {
  try {
    await updateDoc(doc(db, 'orders', orderId), { status });
    await writeAuditLog(admin, 'Updated order status', 'order', orderId, `Status set to ${status}`);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `orders/${orderId}`);
  }
}

export async function sendAdminBroadcastNotifications(
  admin: UserProfile,
  recipientIds: string[],
  title: string,
  body: string,
  href = '#home',
): Promise<number> {
  const targets = Array.from(new Set(recipientIds.filter(Boolean))).slice(0, 50);
  if (targets.length === 0) return 0;
  try {
    const batch = writeBatch(db);
    for (const recipientId of targets) {
      const id = makeSafeId('ntf');
      batch.set(doc(db, 'notifications', id), {
        id,
        recipientId,
        actorId: admin.uid,
        actorName: admin.displayName,
        type: 'admin_broadcast',
        title: title.trim().slice(0, 120),
        body: body.trim().slice(0, 300),
        href: href.trim().slice(0, 200) || '#home',
        read: false,
        createdAt: serverTimestamp(),
      });
    }
    await batch.commit();
    await writeAuditLog(
      admin,
      'Sent notification broadcast',
      'notification',
      targets.length === 1 ? targets[0] : 'bulk',
      `${title.trim().slice(0, 80)} (${targets.length} recipients)`,
    );
    return targets.length;
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, 'notifications');
  }
}

export async function listPlatformSettings(): Promise<Record<string, string>> {
  try {
    const snap = await getDocs(query(collection(db, 'platformSettings'), limit(100)));
    const out: Record<string, string> = {};
    snap.docs.forEach((d) => {
      out[d.id] = String((d.data() as { value?: string }).value || '');
    });
    return out;
  } catch {
    return {};
  }
}

export async function savePlatformSetting(key: string, value: string, admin: UserProfile) {
  const safeKey = key.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 80);
  try {
    await setDoc(doc(db, 'platformSettings', safeKey), { key: safeKey, value: value.slice(0, 1200), updatedAt: serverTimestamp() });
    await writeAuditLog(admin, 'Updated setting', 'platformSetting', safeKey, value.slice(0, 120));
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `platformSettings/${safeKey}`);
  }
}

export async function savePlatformSettingsBatch(
  entries: Record<string, string>,
  admin: UserProfile,
  auditLabel = 'Updated platform settings',
  auditTarget = 'platformSettings',
) {
  try {
    const batch = writeBatch(db);
    const keys: string[] = [];
    for (const [key, value] of Object.entries(entries)) {
      const safeKey = key.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 80);
      keys.push(safeKey);
      batch.set(doc(db, 'platformSettings', safeKey), {
        key: safeKey,
        value: String(value ?? '').slice(0, 1200),
        updatedAt: serverTimestamp(),
      });
    }
    await batch.commit();
    await writeAuditLog(admin, auditLabel, 'platformSetting', auditTarget, keys.join(', ').slice(0, 120));
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `platformSettings/${auditTarget}`);
  }
}

// Explicit one-time starter catalog seeder (runs ONLY when user clicks a button, <= 10 docs)
export async function seedStarterEcosystem(me: UserProfile) {
  const batch = writeBatch(db);
  const starterPosts: Array<Pick<Post, 'id' | 'type' | 'text' | 'mediaUrl' | 'mediaTitle'>> = [
    {
      id: 'seed_post_dance',
      type: 'video',
      text: 'Kampala night showcase — contemporary choreography and lighting rehearsal for the weekend stage. #Kampala #Dance',
      mediaUrl: NENOWA_IMAGES.videoStage,
      mediaTitle: 'Kampala Night Showcase',
    },
    {
      id: 'seed_post_music',
      type: 'music',
      text: 'Dream Bigger (Studio Session Cut) — recorded late night on analog synths. Share your remix ideas below! #Music #Producers',
      mediaUrl: NENOWA_IMAGES.musicCover,
      mediaTitle: 'Dream Bigger (Session Cut)',
    },
    {
      id: 'seed_post_hub',
      type: 'photo',
      text: 'Open mic & podcast recording night at the NENOWA creator loft this Friday. Drop a comment to RSVP. #Creators #Community',
      mediaUrl: NENOWA_IMAGES.creatorHub,
      mediaTitle: 'Creator Loft Meetup',
    },
  ];
  for (const sp of starterPosts) {
    batch.set(doc(db, 'posts', sp.id), {
      id: sp.id,
      authorId: me.uid,
      authorName: me.displayName,
      authorUsername: me.username,
      authorPhoto: me.photoURL || '',
      authorVerified: Boolean(me.verified),
      type: sp.type,
      text: sp.text,
      mediaUrl: sp.mediaUrl || '',
      mediaTitle: sp.mediaTitle || '',
      linkUrl: '',
      hashtags: sp.text.match(/#[a-zA-Z0-9_]+/g) || [],
      visibility: 'public',
      status: 'published',
      likesCount: 0,
      commentsCount: 0,
      sharesCount: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
  }

  const starterItems: Array<Omit<EcosystemItem, 'authorId' | 'authorName' | 'membersCount' | 'status'>> = [
    { id: 'seed_comm_ug', category: 'communities', title: 'Ugandan Creators Collective', subtitle: 'Audio, video, and digital storytellers collaborating daily', imageURL: NENOWA_IMAGES.creatorHub },
    { id: 'seed_comm_prod', category: 'communities', title: 'Music Producers Lab', subtitle: 'Stems, beat critiques, and synth sessions', imageURL: NENOWA_IMAGES.musicCover },
    { id: 'seed_opp_editor', category: 'opportunities', title: 'Freelance Video Editor', subtitle: 'Kampala · Paid per project · Music & reel cuts', priceUGX: 450000 },
    { id: 'seed_learn_prod', category: 'learning', title: 'Music Production Essentials', subtitle: '6 modules · Mixing, arrangement, and licensing', imageURL: NENOWA_IMAGES.musicCover },
    { id: 'seed_event_battle', category: 'events', title: 'Kampala Beat Battle', subtitle: 'Saturday 7:00 PM EAT · Live showcase & Q&A', imageURL: NENOWA_IMAGES.videoStage },
    { id: 'seed_mkt_gear', category: 'marketplace', title: 'Studio Headphones & Ring Light Kit', subtitle: 'Ready for podcasting, reels, and studio monitoring', priceUGX: 320000, imageURL: NENOWA_IMAGES.marketplaceGear },
  ];
  for (const it of starterItems) {
    batch.set(doc(db, 'ecosystemItems', it.id), {
      ...it,
      authorId: me.uid,
      authorName: me.displayName,
      membersCount: 1,
      status: 'active',
      createdAt: serverTimestamp(),
    });
  }

  await batch.commit();
  await addDoc(collection(db, 'auditLogs'), {
    id: makeSafeId('aud'),
    actorId: me.uid,
    actorName: me.displayName,
    action: 'Published starter catalog',
    targetType: 'ecosystem',
    targetId: 'starter',
    details: 'Published 3 starter posts and 6 ecosystem listings',
    createdAt: serverTimestamp(),
  }).catch(() => {});
}

export function getCurrentAuthUid(): string | null {
  return auth.currentUser?.uid || null;
}
