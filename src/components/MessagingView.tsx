import { useEffect, useMemo, useRef, useState } from 'react';
import { collection, limit, onSnapshot, orderBy, query, where } from 'firebase/firestore';
import {
  Archive,
  ArrowLeft,
  BellOff,
  Camera,
  Check,
  CheckCheck,
  Compass,
  Copy,
  Edit3,
  ExternalLink,
  Flag,
  Globe,
  Info,
  Lock,
  MessageCircle,
  Mic,
  Paperclip,
  Phone,
  Pin,
  Plus,
  Reply,
  Search,
  Send,
  ShieldAlert,
  Smile,
  Star,
  Sticker,
  Trash2,
  Users,
  Video,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import {
  DEFAULT_STICKER_PACKS,
  EMOJI_CATEGORIES,
  formatClockTime,
  formatDuration,
  safeHref,
} from '../lib/assets';
import { db, getFriendlyError } from '../lib/firebase';
import { realtimeClient } from '../lib/realtime';
import type { ChatMessage, Conversation, StickerPack, UserProfile } from '../lib/types';
import {
  createGroupConversation,
  deleteChatMessage,
  editChatMessage,
  getConversationIfAccessible,
  getOrCreateDirectConversation,
  joinPublicGroup,
  listPublicGroups,
  listStickerPacks,
  openViewOnceMessage,
  sendChatMessage,
  submitReport,
  toggleArchiveConversation,
  toggleMessageReaction,
  togglePinMessage,
  toggleStarMessage,
  uploadMediaFile,
  uploadViewOnceMedia,
} from '../services/nenowaService';
import { getVideoThumbnailUrl, normalizeVideoPlaybackUrl } from '../services/mediaService';
import { Avatar } from './Avatar';
import { ChatInfoPanel } from './ChatInfoPanel';
import { VoiceMessagePlayer } from './VoiceMessagePlayer';

import type { ActiveCallSession } from './CallModal';

interface MessagingViewProps {
  initialConversationId?: string;
  users: UserProfile[];
  onNavigate: (hash: string) => void;
  onStartCall?: (session: ActiveCallSession) => void;
}

interface RevealedOnce {
  kind: 'text' | 'voice';
  text?: string;
  audioUrl?: string;
  duration?: number;
}

const QUICK_REACTIONS = ['❤️', '😂', '😮', '😢', '🙏', '🔥'];

export function MessagingView({ initialConversationId, users, onNavigate, onStartCall }: MessagingViewProps) {
  const { profile, onlineUserIds, signInWithGoogle, showToast } = useApp();

  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [selectedId, setSelectedId] = useState<string>(initialConversationId || '');
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [stickerPacks, setStickerPacks] = useState<StickerPack[]>(DEFAULT_STICKER_PACKS);

  const [convSearch, setConvSearch] = useState('');
  const [showArchived, setShowArchived] = useState(false);
  const [msgSearchOpen, setMsgSearchOpen] = useState(false);
  const [msgSearch, setMsgSearch] = useState('');

  const [draft, setDraft] = useState('');
  const [viewOnce, setViewOnce] = useState(false);
  const [replyTo, setReplyTo] = useState<ChatMessage | null>(null);
  const [editingMsg, setEditingMsg] = useState<ChatMessage | null>(null);
  const [sending, setSending] = useState(false);

  const [picker, setPicker] = useState<'none' | 'emoji' | 'sticker'>('none');
  const [emojiCategory, setEmojiCategory] = useState<string>('Smileys');
  const [emojiQuery, setEmojiQuery] = useState('');
  const [recentEmojis, setRecentEmojis] = useState<string[]>(() => {
    try {
      return JSON.parse(localStorage.getItem('nenowa_recent_emojis') || '[]');
    } catch {
      return [];
    }
  });

  // Modals & Info panel
  const [infoOpen, setInfoOpen] = useState(false);
  const [newChatOpen, setNewChatOpen] = useState(false);
  const [newGroupOpen, setNewGroupOpen] = useState(false);
  const [discoverOpen, setDiscoverOpen] = useState(false);
  const [publicGroups, setPublicGroups] = useState<Conversation[]>([]);
  const [loadingGroups, setLoadingGroups] = useState(false);
  const [joiningGroupId, setJoiningGroupId] = useState<string | null>(null);
  const [previewGroup, setPreviewGroup] = useState<Conversation | null>(null);
  const [groupTitle, setGroupTitle] = useState('');
  const [groupDesc, setGroupDesc] = useState('');
  const [groupVisibility, setGroupVisibility] = useState<'private' | 'public'>('private');
  const [groupIconFile, setGroupIconFile] = useState<File | null>(null);
  const [groupIconPreview, setGroupIconPreview] = useState('');
  const [groupMembers, setGroupMembers] = useState<Set<string>>(new Set());
  const [creatingGroup, setCreatingGroup] = useState(false);

  // Typing & presence
  const [typingUsers, setTypingUsers] = useState<Record<string, string>>({});
  const typingTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Voice recording state
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const recTimerRef = useRef<ReturnType<typeof setInterval> | null>(null);
  const recSecondsRef = useRef(0);
  const [recording, setRecording] = useState(false);
  const [recSeconds, setRecSeconds] = useState(0);
  const [recordedBlob, setRecordedBlob] = useState<{ blob: Blob; url: string; duration: number; mime: string } | null>(null);

  // Revealed view-once modal
  const [revealed, setRevealed] = useState<{ msgId: string; data: RevealedOnce } | null>(null);
  const [openingId, setOpeningId] = useState<string | null>(null);

  // Active message menu
  const [menuMsgId, setMenuMsgId] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (initialConversationId) setSelectedId(initialConversationId);
  }, [initialConversationId]);

  useEffect(() => {
    listStickerPacks().then(setStickerPacks).catch(() => {});
  }, []);

  // Real-time conversation list
  useEffect(() => {
    if (!profile) return;
    const q = query(
      collection(db, 'conversations'),
      where('memberIds', 'array-contains', profile.uid),
      limit(50),
    );
    const unsub = onSnapshot(
      q,
      (snap) => {
        const list = snap.docs
          .map((d) => ({ ...(d.data() as Conversation), id: d.id }))
          .sort((a, b) => {
            const ta = (a.lastMessageAt as { seconds?: number } | null)?.seconds || (a.updatedAt as { seconds?: number } | null)?.seconds || 0;
            const tb = (b.lastMessageAt as { seconds?: number } | null)?.seconds || (b.updatedAt as { seconds?: number } | null)?.seconds || 0;
            return tb - ta;
          });
        setConversations(list);
      },
      (err) => {
        console.error('Conversations listener error:', err);
      },
    );
    return unsub;
  }, [profile]);

  const activeConv = useMemo(
    () => conversations.find((c) => c.id === selectedId) || null,
    [conversations, selectedId],
  );

  // Real-time messages for selected conversation (only when user is a member)
  const isMemberOfSelected = Boolean(activeConv);
  useEffect(() => {
    if (!profile || !selectedId || !isMemberOfSelected) {
      setMessages([]);
      realtimeClient.joinRoom(null);
      return;
    }
    realtimeClient.joinRoom(selectedId);
    setTypingUsers({});
    const q = query(
      collection(db, 'conversations', selectedId, 'messages'),
      orderBy('createdAt', 'asc'),
      limit(120),
    );
    let fallbackUnsub: (() => void) | null = null;
    const unsub = onSnapshot(
      q,
      (snap) => {
        setMessages(snap.docs.map((d) => ({ ...(d.data() as ChatMessage), id: d.id })));
        setTimeout(() => bottomRef.current?.scrollIntoView({ behavior: 'smooth' }), 60);
      },
      () => {
        // Fallback query if index isn't ready
        const q2 = query(collection(db, 'conversations', selectedId, 'messages'), limit(120));
        fallbackUnsub = onSnapshot(q2, (snap2) => {
          const list = snap2.docs
            .map((d) => ({ ...(d.data() as ChatMessage), id: d.id }))
            .sort((a, b) => {
              const ta = (a.createdAt as { seconds?: number } | null)?.seconds || 0;
              const tb = (b.createdAt as { seconds?: number } | null)?.seconds || 0;
              return ta - tb;
            });
          setMessages(list);
        });
      },
    );
    return () => {
      unsub();
      if (fallbackUnsub) fallbackUnsub();
    };
  }, [profile, selectedId, isMemberOfSelected]);

  // If user opens a #messages/<publicGroupId> link before joining, load its join card
  useEffect(() => {
    if (!profile || !selectedId || isMemberOfSelected) {
      setPreviewGroup(null);
      return;
    }
    let cancelled = false;
    getConversationIfAccessible(selectedId).then((conv) => {
      if (cancelled) return;
      if (conv && conv.type === 'group' && conv.visibility === 'public' && !conv.memberIds.includes(profile.uid)) {
        setPreviewGroup(conv);
      } else {
        setPreviewGroup(null);
      }
    });
    return () => {
      cancelled = true;
    };
  }, [profile, selectedId, isMemberOfSelected]);

  // WebSocket typing events
  useEffect(() => {
    return realtimeClient.subscribe((ev) => {
      if (ev.type === 'typing:start' && ev.conversationId === selectedId) {
        setTypingUsers((prev) => ({ ...prev, [ev.userId]: ev.displayName }));
      } else if (ev.type === 'typing:stop' && ev.conversationId === selectedId) {
        setTypingUsers((prev) => {
          const next = { ...prev };
          delete next[ev.userId];
          return next;
        });
      }
    });
  }, [selectedId]);

  if (!profile) {
    return (
      <div className="max-w-lg mx-auto nenowa-surface rounded-3xl p-10 text-center space-y-4">
        <h1 className="text-2xl font-bold">NENOWA Messages</h1>
        <p className="text-sm text-[var(--nenowa-dim)]">
          Sign in to access real-time direct chats, groups, voice notes, view-once messages, stickers, and link previews.
        </p>
        <button type="button" onClick={signInWithGoogle} className="nenowa-btn px-6 py-2.5 rounded-full text-sm">
          Sign in with Google
        </button>
      </div>
    );
  }

  const getConvTitle = (c: Conversation) => {
    if (c.type === 'group') return c.title || 'Group chat';
    const otherId = c.memberIds.find((id) => id !== profile.uid) || '';
    return c.memberMeta?.[otherId]?.displayName || 'Direct message';
  };

  const getConvPhoto = (c: Conversation) => {
    if (c.type === 'group') return c.photoURL;
    const otherId = c.memberIds.find((id) => id !== profile.uid) || '';
    return c.memberMeta?.[otherId]?.photoURL;
  };

  const isOtherOnline = (c: Conversation) => {
    if (c.type === 'group') return c.memberIds.some((id) => id !== profile.uid && onlineUserIds.has(id));
    const otherId = c.memberIds.find((id) => id !== profile.uid) || '';
    return onlineUserIds.has(otherId);
  };

  const filteredConvs = conversations.filter((c) => {
    const isArchived = (c.archivedBy || []).includes(profile.uid);
    if (showArchived ? !isArchived : isArchived) return false;
    if (!convSearch.trim()) return true;
    return (
      getConvTitle(c).toLowerCase().includes(convSearch.toLowerCase()) ||
      (c.lastMessageText || '').toLowerCase().includes(convSearch.toLowerCase())
    );
  });

  const visibleMessages = messages.filter((m) =>
    !msgSearch.trim()
      ? true
      : (m.text || '').toLowerCase().includes(msgSearch.toLowerCase()) ||
        (m.senderName || '').toLowerCase().includes(msgSearch.toLowerCase()),
  );

  const pinnedMessages = messages.filter((m) => m.pinned && !m.deleted);

  const emitTyping = (val: string) => {
    setDraft(val);
    if (!selectedId) return;
    realtimeClient.sendTyping(selectedId, val.length > 0);
    if (typingTimerRef.current) clearTimeout(typingTimerRef.current);
    typingTimerRef.current = setTimeout(() => {
      realtimeClient.sendTyping(selectedId, false);
    }, 2000);
  };

  const handleSendText = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!activeConv || !draft.trim() || sending) return;
    const text = draft.trim();
    setDraft('');
    setPicker('none');
    realtimeClient.sendTyping(activeConv.id, false);
    setSending(true);
    try {
      if (editingMsg) {
        await editChatMessage(activeConv.id, editingMsg.id, text);
        setEditingMsg(null);
      } else {
        await sendChatMessage(activeConv, profile, {
          type: 'text',
          text,
          viewOnce,
          replyTo,
        });
        setReplyTo(null);
        setViewOnce(false);
      }
    } catch (err) {
      setDraft(text);
      showToast(getFriendlyError(err));
    } finally {
      setSending(false);
    }
  };

  const handleSendEmoji = (em: string) => {
    setDraft((d) => d + em);
    const updated = [em, ...recentEmojis.filter((x) => x !== em)].slice(0, 16);
    setRecentEmojis(updated);
    try {
      localStorage.setItem('nenowa_recent_emojis', JSON.stringify(updated));
    } catch {
      // ignore storage errors
    }
  };

  const handleSendSticker = async (sticker: { id: string; label: string; emoji: string; bg: string }) => {
    if (!activeConv) return;
    setPicker('none');
    try {
      await sendChatMessage(activeConv, profile, {
        type: 'sticker',
        text: sticker.emoji,
        stickerId: sticker.id,
        stickerLabel: sticker.label,
        stickerColor: sticker.bg,
        replyTo,
      });
      setReplyTo(null);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleAttachFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !activeConv) return;
    setSending(true);
    try {
      const up = await uploadMediaFile(file, file.name, 'chat');
      const mime = up.mime;
      const msgType = mime.startsWith('image/')
        ? 'image'
        : mime.startsWith('video/')
          ? 'video'
          : mime.startsWith('audio/')
            ? 'voice'
            : 'file';
      await sendChatMessage(activeConv, profile, {
        type: msgType,
        mediaUrl: up.url,
        mediaName: up.originalName,
        mediaMime: up.mime,
        mediaSize: up.size,
        replyTo,
      });
      setReplyTo(null);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSending(false);
    }
  };

  // Voice recording using browser MediaRecorder API
  const startRecording = async () => {
    if (!activeConv) return;
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      showToast('Voice recording is not supported in this browser.');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const preferred = MediaRecorder.isTypeSupported('audio/webm;codecs=opus')
        ? 'audio/webm;codecs=opus'
        : MediaRecorder.isTypeSupported('audio/webm')
          ? 'audio/webm'
          : '';
      const rec = new MediaRecorder(stream, preferred ? { mimeType: preferred } : undefined);
      chunksRef.current = [];
      setRecSeconds(0);
      rec.ondataavailable = (ev) => {
        if (ev.data.size > 0) chunksRef.current.push(ev.data);
      };
      rec.onstop = () => {
        stream.getTracks().forEach((t) => t.stop());
        if (chunksRef.current.length === 0) return;
        const mime = rec.mimeType || 'audio/webm';
        const blob = new Blob(chunksRef.current, { type: mime });
        setRecordedBlob({
          blob,
          url: URL.createObjectURL(blob),
          duration: Math.max(1, recSecondsRef.current),
          mime,
        });
      };
      recTimerRef.current = setInterval(() => {
        setRecSeconds((s) => {
          recSecondsRef.current = s + 1;
          return s + 1;
        });
      }, 1000);
      mediaRecorderRef.current = rec;
      recSecondsRef.current = 0;
      rec.start();
      setRecording(true);
    } catch {
      showToast('Microphone permission denied or unavailable.');
    }
  };

  const stopRecording = (cancel = false) => {
    if (recTimerRef.current) clearInterval(recTimerRef.current);
    const rec = mediaRecorderRef.current;
    if (cancel) {
      chunksRef.current = [];
      if (rec && rec.state !== 'inactive') rec.stop();
      setRecording(false);
      setRecSeconds(0);
      setRecordedBlob(null);
      return;
    }
    if (rec && rec.state !== 'inactive') rec.stop();
    setRecording(false);
  };

  const sendVoiceNote = async () => {
    if (!activeConv || !recordedBlob) return;
    setSending(true);
    try {
      if (viewOnce) {
        const up = await uploadViewOnceMedia(recordedBlob.blob, 'voice-once.webm');
        await sendChatMessage(activeConv, profile, {
          type: 'voice',
          mediaMime: up.mime,
          mediaDuration: recordedBlob.duration,
          viewOnce: true,
          viewOnceToken: up.token,
          replyTo,
        });
      } else {
        const up = await uploadMediaFile(recordedBlob.blob, 'voice-note.webm', 'chat');
        await sendChatMessage(activeConv, profile, {
          type: 'voice',
          mediaUrl: up.url,
          mediaName: 'Voice note',
          mediaMime: up.mime,
          mediaSize: up.size,
          mediaDuration: recordedBlob.duration,
          replyTo,
        });
      }
      URL.revokeObjectURL(recordedBlob.url);
      setRecordedBlob(null);
      setReplyTo(null);
      setViewOnce(false);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSending(false);
    }
  };

  const handleOpenViewOnce = async (msg: ChatMessage) => {
    if (!activeConv) return;
    setOpeningId(msg.id);
    try {
      const data = await openViewOnceMessage(activeConv.id, msg.id, profile.uid);
      setRevealed({ msgId: msg.id, data });
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setOpeningId(null);
    }
  };

  const handleStartDirect = async (target: UserProfile) => {
    setNewChatOpen(false);
    try {
      const convId = await getOrCreateDirectConversation(profile, target);
      setSelectedId(convId);
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const resetGroupModal = () => {
    setNewGroupOpen(false);
    setGroupTitle('');
    setGroupDesc('');
    setGroupVisibility('private');
    setGroupMembers(new Set());
    if (groupIconPreview) URL.revokeObjectURL(groupIconPreview);
    setGroupIconPreview('');
    setGroupIconFile(null);
  };

  const openDiscoverGroups = async () => {
    setDiscoverOpen(true);
    setLoadingGroups(true);
    try {
      const list = await listPublicGroups(40);
      setPublicGroups(list);
    } finally {
      setLoadingGroups(false);
    }
  };

  const handleJoinGroup = async (group: Conversation) => {
    if (!profile) return;
    setJoiningGroupId(group.id);
    try {
      await joinPublicGroup(group, profile);
      setPublicGroups((prev) =>
        prev.map((g) => (g.id === group.id ? { ...g, memberIds: Array.from(new Set([...g.memberIds, profile.uid])) } : g)),
      );
      setPreviewGroup(null);
      setDiscoverOpen(false);
      setSelectedId(group.id);
      onNavigate(`#messages/${group.id}`);
      showToast(`Joined ${group.title || 'group'}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setJoiningGroupId(null);
    }
  };

  const handleInboxGroupAdmin = async (group: Conversation) => {
    if (!profile) return;
    const adminId = group.adminIds[0] || group.createdBy;
    if (!adminId || adminId === profile.uid) return;
    const adminUser = users.find((u) => u.uid === adminId);
    if (!adminUser) {
      showToast('Group admin profile is unavailable right now.');
      return;
    }
    try {
      const convId = await getOrCreateDirectConversation(profile, adminUser);
      setDiscoverOpen(false);
      setPreviewGroup(null);
      setSelectedId(convId);
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleCreateGroup = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!groupTitle.trim()) return;
    setCreatingGroup(true);
    const chosen = users.filter((u) => groupMembers.has(u.uid));
    try {
      let photoURL = '';
      if (groupIconFile) {
        const up = await uploadMediaFile(groupIconFile, groupIconFile.name, 'group_icon');
        photoURL = up.url;
      }
      const convId = await createGroupConversation(
        profile,
        groupTitle,
        groupDesc,
        chosen,
        photoURL,
        groupVisibility,
      );
      resetGroupModal();
      setSelectedId(convId);
      onNavigate(`#messages/${convId}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setCreatingGroup(false);
    }
  };

  const otherUsers = users.filter((u) => u.uid !== profile.uid && !u.suspended);
  const typingNames = Object.values(typingUsers);
  const emojisToShow = emojiQuery.trim()
    ? Object.values(EMOJI_CATEGORIES).flat()
    : EMOJI_CATEGORIES[emojiCategory] || EMOJI_CATEGORIES.Smileys;

  return (
    <div
      className={`relative nenowa-surface rounded-3xl overflow-hidden grid grid-cols-1 h-[calc(100vh-116px)] min-h-[540px] ${
        activeConv && infoOpen ? 'lg:grid-cols-[310px_1fr] xl:grid-cols-[310px_1fr_320px]' : 'lg:grid-cols-[340px_1fr]'
      }`}
    >
      {/* LEFT PANEL: Conversations List */}
      <aside
        className={`flex flex-col border-r border-[var(--nenowa-line)] min-h-0 ${
          activeConv ? 'hidden lg:flex' : 'flex'
        }`}
      >
        <div className="p-4 border-b border-[var(--nenowa-line)] space-y-3">
          <div className="flex items-center justify-between">
            <h1 className="text-lg font-bold tracking-tight">Messages</h1>
            <div className="flex items-center gap-1">
              <button
                type="button"
                title="New message"
                onClick={() => setNewChatOpen(true)}
                className="p-2 rounded-full hover:bg-white/10 transition-colors"
              >
                <Plus className="w-4 h-4" />
              </button>
              <button
                type="button"
                title="Discover & join groups"
                onClick={openDiscoverGroups}
                className="p-2 rounded-full hover:bg-white/10 transition-colors"
              >
                <Compass className="w-4 h-4" />
              </button>
              <button
                type="button"
                title="New group"
                onClick={() => setNewGroupOpen(true)}
                className="p-2 rounded-full hover:bg-white/10 transition-colors"
              >
                <Users className="w-4 h-4" />
              </button>
              <button
                type="button"
                title={showArchived ? 'Back to inbox' : 'Archived chats'}
                onClick={() => setShowArchived((v) => !v)}
                className={`p-2 rounded-full transition-colors ${showArchived ? 'bg-[#7b22f5]/30 text-white' : 'hover:bg-white/10'}`}
              >
                <Archive className="w-4 h-4" />
              </button>
            </div>
          </div>
          <div className="relative">
            <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              value={convSearch}
              onChange={(e) => setConvSearch(e.target.value)}
              placeholder={showArchived ? 'Search archived...' : 'Search conversations'}
              className="w-full rounded-full bg-black/30 border border-[var(--nenowa-line)] pl-9 pr-4 py-2 text-xs"
            />
          </div>
        </div>

        <div className="flex-1 overflow-y-auto divide-y divide-[var(--nenowa-line)]/50">
          {filteredConvs.length === 0 ? (
            <div className="p-6 text-center space-y-3">
              <p className="text-xs text-[var(--nenowa-dim)]">
                {showArchived ? 'No archived conversations.' : 'No chats yet. Start a direct chat or group.'}
              </p>
              {!showArchived && (
                <button type="button" onClick={() => setNewChatOpen(true)} className="nenowa-btn px-4 py-2 rounded-full text-xs">
                  New chat
                </button>
              )}
            </div>
          ) : (
            filteredConvs.map((c) => {
              const active = c.id === selectedId;
              return (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => {
                    setSelectedId(c.id);
                    onNavigate(`#messages/${c.id}`);
                  }}
                  className={`w-full px-4 py-3 flex items-center gap-3 text-left transition-colors ${
                    active ? 'bg-[#7b22f5]/20' : 'hover:bg-white/5'
                  }`}
                >
                  <Avatar name={getConvTitle(c)} src={getConvPhoto(c)} size="md" online={isOtherOnline(c)} />
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-semibold text-sm truncate">{getConvTitle(c)}</span>
                      <span className="flex items-center gap-1 text-[10px] text-[var(--nenowa-dim)] shrink-0 tabular-nums">
                        {(c.mutedBy || []).includes(profile.uid) && <BellOff className="w-3 h-3" aria-label="Muted" />}
                        {formatClockTime(c.lastMessageAt)}
                      </span>
                    </div>
                    <div className="text-xs text-[var(--nenowa-dim)] truncate mt-0.5">
                      {c.lastMessageText || 'No messages yet'}
                    </div>
                  </div>
                </button>
              );
            })
          )}
        </div>
      </aside>

      {/* RIGHT PANEL: Active Chat */}
      <section className={`flex flex-col min-h-0 ${!activeConv && !previewGroup ? 'hidden lg:flex' : 'flex'}`}>
        {!activeConv && previewGroup ? (
          <div className="flex-1 flex flex-col items-center justify-center p-8 text-center space-y-4">
            <Avatar name={previewGroup.title || 'Group'} src={previewGroup.photoURL} size="xl" />
            <div className="space-y-1 max-w-sm">
              <div className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] bg-white/10 text-white/80 mb-1">
                <Globe className="w-3 h-3" /> Public group
              </div>
              <h2 className="text-xl font-bold">{previewGroup.title || 'Group chat'}</h2>
              <p className="text-xs text-[var(--nenowa-dim)]">
                {previewGroup.memberIds.length} {previewGroup.memberIds.length === 1 ? 'member' : 'members'}
              </p>
              {previewGroup.description && (
                <p className="text-sm text-white/80 pt-1">{previewGroup.description}</p>
              )}
            </div>
            <div className="flex flex-wrap items-center justify-center gap-2 pt-1">
              <button
                type="button"
                disabled={joiningGroupId === previewGroup.id}
                onClick={() => handleJoinGroup(previewGroup)}
                className="nenowa-btn px-6 py-2.5 rounded-full text-xs disabled:opacity-50"
              >
                {joiningGroupId === previewGroup.id ? 'Joining...' : 'Join & chat'}
              </button>
              <button
                type="button"
                onClick={() => handleInboxGroupAdmin(previewGroup)}
                className="px-5 py-2.5 rounded-full text-xs bg-white/10 hover:bg-white/15 flex items-center gap-1.5"
              >
                <MessageCircle className="w-3.5 h-3.5" /> Inbox admin
              </button>
            </div>
            <button
              type="button"
              onClick={() => {
                setPreviewGroup(null);
                setSelectedId('');
                onNavigate('#messages');
              }}
              className="text-xs text-[var(--nenowa-dim)] hover:text-white"
            >
              Back to inbox
            </button>
          </div>
        ) : !activeConv ? (
          <div className="flex-1 flex flex-col items-center justify-center p-8 text-center space-y-4">
            <div className="w-16 h-16 rounded-3xl nenowa-gradient flex items-center justify-center text-2xl font-extrabold text-white">
              N
            </div>
            <h2 className="text-xl font-bold">NENOWA Messaging</h2>
            <p className="text-sm text-[var(--nenowa-dim)] max-w-sm">
              Your private inbox only shows chats and groups you belong to. Browse public groups to join or inbox an admin directly.
            </p>
            <div className="flex flex-wrap items-center justify-center gap-2">
              <button type="button" onClick={() => setNewChatOpen(true)} className="nenowa-btn px-5 py-2.5 rounded-full text-xs">
                Start a chat
              </button>
              <button type="button" onClick={openDiscoverGroups} className="px-5 py-2.5 rounded-full text-xs bg-white/10 hover:bg-white/15 flex items-center gap-1.5">
                <Compass className="w-3.5 h-3.5" /> Discover groups
              </button>
              <button type="button" onClick={() => setNewGroupOpen(true)} className="px-5 py-2.5 rounded-full text-xs bg-white/10 hover:bg-white/15">
                Create group
              </button>
            </div>
          </div>
        ) : (
          <>
            {/* Chat Header */}
            <header className="px-4 py-3 border-b border-[var(--nenowa-line)] flex items-center justify-between gap-3 bg-black/20">
              <div className="flex items-center gap-3 min-w-0">
                <button
                  type="button"
                  onClick={() => {
                    setSelectedId('');
                    setInfoOpen(false);
                    onNavigate('#messages');
                  }}
                  aria-label="Back"
                  className="lg:hidden p-1.5 rounded-full hover:bg-white/10"
                >
                  <ArrowLeft className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={() => setInfoOpen((v) => !v)}
                  title={activeConv.type === 'group' ? 'Open group info' : 'Open contact info'}
                  className="flex items-center gap-3 min-w-0 text-left hover:opacity-90 transition-opacity"
                >
                  <Avatar name={getConvTitle(activeConv)} src={getConvPhoto(activeConv)} size="sm" online={isOtherOnline(activeConv)} />
                  <div className="min-w-0">
                    <div className="font-semibold text-sm truncate">{getConvTitle(activeConv)}</div>
                    <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                      {typingNames.length > 0
                        ? `${typingNames.join(', ')} typing...`
                        : activeConv.type === 'group'
                          ? `${activeConv.memberIds.length} members · tap for info`
                          : isOtherOnline(activeConv)
                            ? 'Online · tap for info'
                            : 'Offline · tap for info'}
                    </div>
                  </div>
                </button>
              </div>

              <div className="flex items-center gap-1 shrink-0">
                <button
                  type="button"
                  title="Start voice call"
                  aria-label="Start voice call"
                  onClick={() => {
                    if (!activeConv || !profile) return;
                    const roomName = `nenowa_conv_${activeConv.id.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 80)}`;
                    const targetUserIds = activeConv.memberIds.filter((uid) => uid !== profile.uid);
                    const callTitle = getConvTitle(activeConv);
                    realtimeClient.sendCallSignal({
                      type: 'call:invite',
                      roomName,
                      conversationId: activeConv.id,
                      mode: 'audio',
                      title: callTitle,
                      fromPhoto: profile.photoURL,
                      targetUserIds,
                    });
                    onStartCall?.({
                      roomName,
                      conversationId: activeConv.id,
                      mode: 'audio',
                      title: callTitle,
                      photoURL: getConvPhoto(activeConv),
                      targetUserIds,
                      participantName: profile.displayName || profile.username || 'Member',
                    });
                  }}
                  className="p-2 rounded-full hover:bg-white/10"
                >
                  <Phone className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  title="Start video call"
                  aria-label="Start video call"
                  onClick={() => {
                    if (!activeConv || !profile) return;
                    const roomName = `nenowa_conv_${activeConv.id.replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 80)}`;
                    const targetUserIds = activeConv.memberIds.filter((uid) => uid !== profile.uid);
                    const callTitle = getConvTitle(activeConv);
                    realtimeClient.sendCallSignal({
                      type: 'call:invite',
                      roomName,
                      conversationId: activeConv.id,
                      mode: 'video',
                      title: callTitle,
                      fromPhoto: profile.photoURL,
                      targetUserIds,
                    });
                    onStartCall?.({
                      roomName,
                      conversationId: activeConv.id,
                      mode: 'video',
                      title: callTitle,
                      photoURL: getConvPhoto(activeConv),
                      targetUserIds,
                      participantName: profile.displayName || profile.username || 'Member',
                    });
                  }}
                  className="p-2 rounded-full hover:bg-white/10"
                >
                  <Video className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  title="Search in conversation"
                  onClick={() => setMsgSearchOpen((v) => !v)}
                  className="p-2 rounded-full hover:bg-white/10"
                >
                  <Search className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  title="Archive chat"
                  onClick={() =>
                    toggleArchiveConversation(
                      activeConv.id,
                      profile.uid,
                      (activeConv.archivedBy || []).includes(profile.uid),
                    ).then(() => showToast('Conversation archive updated'))
                  }
                  className="hidden sm:inline-flex p-2 rounded-full hover:bg-white/10"
                >
                  <Archive className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  title={activeConv.type === 'group' ? 'Group info' : 'Contact info'}
                  aria-label="Chat info"
                  onClick={() => setInfoOpen((v) => !v)}
                  className={`p-2 rounded-full transition-colors ${infoOpen ? 'bg-[#7b22f5]/35 text-white' : 'hover:bg-white/10'}`}
                >
                  <Info className="w-4 h-4" />
                </button>
              </div>
            </header>

            {msgSearchOpen && (
              <div className="px-4 py-2 border-b border-[var(--nenowa-line)] bg-black/25 flex items-center gap-2">
                <input
                  value={msgSearch}
                  onChange={(e) => setMsgSearch(e.target.value)}
                  placeholder="Search messages in this chat..."
                  className="flex-1 rounded-full bg-black/40 border border-[var(--nenowa-line)] px-3.5 py-1.5 text-xs"
                />
                <button type="button" onClick={() => { setMsgSearch(''); setMsgSearchOpen(false); }}>
                  <X className="w-4 h-4" />
                </button>
              </div>
            )}

            {pinnedMessages.length > 0 && (
              <div className="px-4 py-2 border-b border-[var(--nenowa-line)] bg-[#7b22f5]/15 flex items-center gap-2 text-xs">
                <Pin className="w-3.5 h-3.5 text-[#e879f9] shrink-0" />
                <span className="truncate font-medium">
                  Pinned: {pinnedMessages[pinnedMessages.length - 1].text || pinnedMessages[pinnedMessages.length - 1].type}
                </span>
              </div>
            )}

            {/* Message History */}
            <div className="flex-1 overflow-y-auto px-4 py-4 space-y-3 bg-[#0a0815]">
              {visibleMessages.length === 0 ? (
                <div className="text-center py-12 text-xs text-[var(--nenowa-dim)]">
                  Say hello! Messages sync in real time across devices.
                </div>
              ) : (
                visibleMessages.map((m) => {
                  const mine = m.senderId === profile.uid;
                  const starred = (m.starredBy || []).includes(profile.uid);
                  return (
                    <div
                      key={m.id}
                      id={`msg-${m.id}`}
                      className={`group flex flex-col ${mine ? 'items-end' : 'items-start'}`}
                    >
                      <div className="relative max-w-[82%] sm:max-w-[68%]">
                        <div
                          onClick={() => setMenuMsgId((cur) => (cur === m.id ? null : m.id))}
                          className={`rounded-2xl px-3.5 py-2.5 cursor-pointer transition-colors ${
                            m.type === 'sticker' && !m.deleted
                              ? 'bg-transparent p-0'
                              : mine
                                ? 'nenowa-gradient text-white rounded-br-sm'
                                : 'bg-[#1a1630] border border-[var(--nenowa-line)] text-[var(--nenowa-text)] rounded-bl-sm'
                          }`}
                        >
                          {!mine && activeConv.type === 'group' && m.type !== 'sticker' && (
                            <div className="text-[11px] font-semibold text-[#e879f9] mb-0.5">{m.senderName}</div>
                          )}

                          {/* Quoted Reply Reference */}
                          {m.replyToId && !m.deleted && (
                            <button
                              type="button"
                              onClick={(e) => {
                                e.stopPropagation();
                                document.getElementById(`msg-${m.replyToId}`)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                              }}
                              className="w-full text-left mb-2 px-2.5 py-1.5 rounded-lg bg-black/25 text-[11px] block border border-white/10"
                            >
                              <div className="font-semibold opacity-90">{m.replyToSender || 'Message'}</div>
                              <div className="opacity-75 truncate">{m.replyToPreview || 'Unavailable'}</div>
                            </button>
                          )}

                          {/* Deleted */}
                          {m.deleted ? (
                            <span className="text-xs italic opacity-75">This message was deleted</span>
                          ) : m.viewOnce ? (
                            /* View-Once Text & Voice Card */
                            <div className="flex items-center gap-3 min-w-[190px]">
                              <div className={`w-8 h-8 rounded-full flex items-center justify-center font-bold text-xs border ${m.consumed ? 'border-white/25 opacity-60' : 'border-white text-white'}`}>
                                1
                              </div>
                              <div className="flex-1 min-w-0">
                                <div className="text-xs font-semibold">
                                  {m.consumed
                                    ? 'Opened · Expired'
                                    : m.type === 'voice'
                                      ? 'View-once voice message'
                                      : 'View-once text message'}
                                </div>
                                {!m.consumed && !mine && (
                                  <button
                                    type="button"
                                    disabled={openingId === m.id}
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      handleOpenViewOnce(m);
                                    }}
                                    className="text-[11px] underline mt-0.5 font-medium"
                                  >
                                    {openingId === m.id ? 'Opening...' : 'Tap to open once'}
                                  </button>
                                )}
                                {!m.consumed && mine && (
                                  <div className="text-[10px] opacity-80">Waiting for recipient to open</div>
                                )}
                              </div>
                            </div>
                          ) : m.type === 'sticker' ? (
                            <div
                              className="w-28 h-28 rounded-2xl flex flex-col items-center justify-center p-2 shadow-lg border border-white/15"
                              style={{ background: m.stickerColor || 'linear-gradient(135deg,#d61fd0,#7b22f5)' }}
                            >
                              <span className="text-5xl">{m.text}</span>
                              <span className="text-[10px] font-bold text-white mt-1">{m.stickerLabel}</span>
                            </div>
                          ) : m.type === 'voice' && m.mediaUrl ? (
                            <VoiceMessagePlayer src={safeHref(m.mediaUrl)} duration={m.mediaDuration} mine={mine} />
                          ) : m.type === 'image' && m.mediaUrl ? (
                            <img src={safeHref(m.mediaUrl)} alt={m.mediaName || 'Image'} referrerPolicy="no-referrer" className="rounded-xl max-h-64 object-cover" />
                          ) : m.type === 'video' && m.mediaUrl ? (
                            <video
                              src={normalizeVideoPlaybackUrl(m.mediaUrl)}
                              poster={getVideoThumbnailUrl(m.mediaUrl) || undefined}
                              controls
                              playsInline
                              preload="metadata"
                              className="rounded-xl max-h-64 bg-black"
                            />
                          ) : m.type === 'file' && m.mediaUrl ? (
                            <a href={safeHref(m.mediaUrl)} target="_blank" rel="noopener noreferrer" onClick={(e) => e.stopPropagation()} className="flex items-center gap-2 text-xs underline">
                              <Paperclip className="w-4 h-4 shrink-0" />
                              <span className="truncate">{m.mediaName || 'Download attachment'}</span>
                            </a>
                          ) : m.type === 'internal_ref' && m.internalRef ? (
                            <div className="space-y-1.5">
                              {m.text && <p className="text-sm">{m.text}</p>}
                              <button
                                type="button"
                                onClick={(e) => {
                                  e.stopPropagation();
                                  onNavigate(m.internalRef!.path);
                                }}
                                className="w-full text-left p-2.5 rounded-xl bg-black/30 border border-white/15 hover:bg-black/40 transition-colors"
                              >
                                <div className="text-[10px] uppercase tracking-wider opacity-75">{m.internalRef.kind} on NENOWA</div>
                                <div className="text-xs font-semibold truncate">{m.internalRef.title}</div>
                                <div className="text-[11px] opacity-75 truncate">{m.internalRef.subtitle}</div>
                              </button>
                            </div>
                          ) : (
                            <p className="text-sm leading-relaxed whitespace-pre-wrap break-words">{m.text}</p>
                          )}

                          {/* Server-generated Link Preview Card */}
                          {!m.deleted && !m.viewOnce && m.linkPreview && (
                            <a
                              href={safeHref(m.linkPreview.url)}
                              target="_blank"
                              rel="noopener noreferrer"
                              onClick={(e) => e.stopPropagation()}
                              className="block mt-2 rounded-xl overflow-hidden bg-black/35 border border-white/15 hover:bg-black/50 transition-colors"
                            >
                              {m.linkPreview.image && (
                                <img
                                  src={safeHref(m.linkPreview.image)}
                                  alt={m.linkPreview.title}
                                  referrerPolicy="no-referrer"
                                  className="w-full h-32 object-cover"
                                />
                              )}
                              <div className="p-2.5 space-y-0.5">
                                <div className="text-[10px] opacity-70 flex items-center gap-1">
                                  <span>{m.linkPreview.domain}</span>
                                  <ExternalLink className="w-2.5 h-2.5" />
                                </div>
                                <div className="text-xs font-semibold line-clamp-1">{m.linkPreview.title}</div>
                                {m.linkPreview.description && (
                                  <div className="text-[11px] opacity-75 line-clamp-2">{m.linkPreview.description}</div>
                                )}
                              </div>
                            </a>
                          )}

                          {/* Footer metadata */}
                          <div className="flex items-center justify-end gap-1.5 mt-1 text-[10px] opacity-75 tabular-nums">
                            {m.pinned && <Pin className="w-2.5 h-2.5" />}
                            {starred && <Star className="w-2.5 h-2.5 fill-current" />}
                            {m.edited && <span>edited</span>}
                            <span>{formatClockTime(m.createdAt)}</span>
                            {mine && (m.status === 'read' ? <CheckCheck className="w-3 h-3" /> : <Check className="w-3 h-3" />)}
                          </div>
                        </div>

                        {/* Emoji Reactions */}
                        {m.reactions && Object.keys(m.reactions).length > 0 && (
                          <div className={`flex flex-wrap gap-1 mt-1 ${mine ? 'justify-end' : 'justify-start'}`}>
                            {Object.entries(m.reactions).map(([emoji, uids]) => (
                              <button
                                key={emoji}
                                type="button"
                                onClick={() => toggleMessageReaction(activeConv.id, m, profile.uid, emoji)}
                                className="px-2 py-0.5 rounded-full text-xs bg-[var(--nenowa-card)] border border-[var(--nenowa-line)] flex items-center gap-1"
                              >
                                <span>{emoji}</span>
                                <span className="tabular-nums text-[10px]">{uids.length}</span>
                              </button>
                            ))}
                          </div>
                        )}

                        {/* Message Context Actions */}
                        {menuMsgId === m.id && !m.deleted && (
                          <div
                            className={`mt-1.5 p-2 rounded-2xl nenowa-surface shadow-xl space-y-2 z-20 ${
                              mine ? 'self-end' : 'self-start'
                            }`}
                          >
                            <div className="flex items-center gap-1">
                              {QUICK_REACTIONS.map((emoji) => (
                                <button
                                  key={emoji}
                                  type="button"
                                  onClick={() => {
                                    toggleMessageReaction(activeConv.id, m, profile.uid, emoji);
                                    setMenuMsgId(null);
                                  }}
                                  className="w-7 h-7 rounded-full hover:bg-white/10 text-sm"
                                >
                                  {emoji}
                                </button>
                              ))}
                            </div>
                            <div className="flex flex-wrap items-center gap-1 text-[11px]">
                              <button type="button" onClick={() => { setReplyTo(m); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-white/5 hover:bg-white/10 flex items-center gap-1"><Reply className="w-3 h-3" /> Reply</button>
                              <button type="button" onClick={() => { togglePinMessage(activeConv.id, m); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-white/5 hover:bg-white/10 flex items-center gap-1"><Pin className="w-3 h-3" /> {m.pinned ? 'Unpin' : 'Pin'}</button>
                              <button type="button" onClick={() => { toggleStarMessage(activeConv.id, m, profile.uid); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-white/5 hover:bg-white/10 flex items-center gap-1"><Star className="w-3 h-3" /> Star</button>
                              {!m.viewOnce && m.text && (
                                <button type="button" onClick={() => { navigator.clipboard.writeText(m.text || ''); showToast('Copied'); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-white/5 hover:bg-white/10 flex items-center gap-1"><Copy className="w-3 h-3" /> Copy</button>
                              )}
                              {mine && !m.viewOnce && m.type === 'text' && (
                                <button type="button" onClick={() => { setEditingMsg(m); setDraft(m.text || ''); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-white/5 hover:bg-white/10 flex items-center gap-1"><Edit3 className="w-3 h-3" /> Edit</button>
                              )}
                              {mine ? (
                                <button type="button" onClick={() => { deleteChatMessage(activeConv.id, m.id); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-rose-500/20 text-rose-300 flex items-center gap-1"><Trash2 className="w-3 h-3" /> Delete</button>
                              ) : (
                                <button type="button" onClick={() => { submitReport(profile.uid, 'message', m.id, `Reported message in ${activeConv.id}`).then(() => showToast('Message reported for safety review')); setMenuMsgId(null); }} className="px-2 py-1 rounded-lg bg-amber-500/20 text-amber-300 flex items-center gap-1"><Flag className="w-3 h-3" /> Report</button>
                              )}
                            </div>
                          </div>
                        )}
                      </div>
                    </div>
                  );
                })
              )}
              <div ref={bottomRef} />
            </div>

            {/* Emoji / Sticker Picker Drawer */}
            {picker !== 'none' && (
              <div className="border-t border-[var(--nenowa-line)] bg-[#110e20] p-3 h-56 flex flex-col">
                <div className="flex items-center justify-between gap-2 pb-2">
                  <div className="flex items-center gap-1">
                    <button type="button" onClick={() => setPicker('emoji')} className={`px-3 py-1 rounded-full text-xs font-medium ${picker === 'emoji' ? 'nenowa-gradient text-white' : 'bg-white/5'}`}>Emoji</button>
                    <button type="button" onClick={() => setPicker('sticker')} className={`px-3 py-1 rounded-full text-xs font-medium ${picker === 'sticker' ? 'nenowa-gradient text-white' : 'bg-white/5'}`}>Stickers</button>
                  </div>
                  {picker === 'emoji' && (
                    <input value={emojiQuery} onChange={(e) => setEmojiQuery(e.target.value)} placeholder="Search emoji..." className="w-36 rounded-full bg-black/30 border border-[var(--nenowa-line)] px-3 py-1 text-xs" />
                  )}
                  <button type="button" onClick={() => setPicker('none')}><X className="w-4 h-4" /></button>
                </div>

                {picker === 'emoji' ? (
                  <>
                    <div className="flex gap-1 overflow-x-auto pb-2 text-[11px]">
                      {Object.keys(EMOJI_CATEGORIES).map((cat) => (
                        <button key={cat} type="button" onClick={() => { setEmojiCategory(cat); setEmojiQuery(''); }} className={`px-2.5 py-1 rounded-lg whitespace-nowrap ${emojiCategory === cat ? 'bg-white/15 text-white' : 'text-[var(--nenowa-dim)] hover:bg-white/5'}`}>
                          {cat}
                        </button>
                      ))}
                    </div>
                    <div className="flex-1 overflow-y-auto flex flex-wrap gap-1 content-start">
                      {recentEmojis.length > 0 && !emojiQuery && recentEmojis.map((em) => (
                        <button key={`r-${em}`} type="button" onClick={() => handleSendEmoji(em)} className="w-9 h-9 rounded-lg hover:bg-white/10 text-xl">{em}</button>
                      ))}
                      {emojisToShow.map((em, i) => (
                        <button key={`${em}-${i}`} type="button" onClick={() => handleSendEmoji(em)} className="w-9 h-9 rounded-lg hover:bg-white/10 text-xl">{em}</button>
                      ))}
                    </div>
                  </>
                ) : (
                  <div className="flex-1 overflow-y-auto space-y-3">
                    {stickerPacks.map((pack) => (
                      <div key={pack.id} className="space-y-1.5">
                        <div className="text-[11px] font-semibold text-[var(--nenowa-dim)]">{pack.name}</div>
                        <div className="grid grid-cols-3 sm:grid-cols-6 gap-2">
                          {pack.stickers.map((s) => (
                            <button
                              key={s.id}
                              type="button"
                              onClick={() => handleSendSticker(s)}
                              className="rounded-xl p-2 flex flex-col items-center justify-center hover:scale-105 transition-transform border border-white/10"
                              style={{ background: s.bg }}
                            >
                              <span className="text-2xl">{s.emoji}</span>
                              <span className="text-[9px] font-semibold text-white mt-0.5 truncate max-w-full">{s.label}</span>
                            </button>
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            )}

            {/* Reply / Edit / View-Once Disclosure Bar */}
            {(replyTo || editingMsg || viewOnce) && (
              <div className="px-4 py-2 border-t border-[var(--nenowa-line)] bg-[#151229] flex items-center justify-between gap-3 text-xs">
                <div className="min-w-0 truncate">
                  {editingMsg ? (
                    <span>Editing message: <b>{editingMsg.text}</b></span>
                  ) : replyTo ? (
                    <span>Replying to <b>{replyTo.senderName}</b>: {replyTo.text || replyTo.type}</span>
                  ) : (
                    <span className="flex items-center gap-1.5 text-[#f59eff]">
                      <ShieldAlert className="w-3.5 h-3.5 shrink-0" />
                      View-once enabled: one open inside NENOWA only (cannot prevent external capture).
                    </span>
                  )}
                </div>
                <button
                  type="button"
                  onClick={() => {
                    if (editingMsg) { setEditingMsg(null); setDraft(''); }
                    else if (replyTo) setReplyTo(null);
                    else setViewOnce(false);
                  }}
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
            )}

            {/* Composer */}
            <div className="p-3 border-t border-[var(--nenowa-line)] bg-black/25">
              {recordedBlob ? (
                <div className="flex items-center justify-between gap-3 bg-[#17142b] rounded-full px-4 py-2">
                  <VoiceMessagePlayer src={recordedBlob.url} duration={recordedBlob.duration} />
                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      type="button"
                      title="Toggle view-once voice"
                      onClick={() => setViewOnce((v) => !v)}
                      className={`w-8 h-8 rounded-full text-xs font-bold border ${
                        viewOnce ? 'nenowa-gradient border-transparent text-white' : 'border-[var(--nenowa-line)] text-[var(--nenowa-dim)]'
                      }`}
                    >
                      1
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        URL.revokeObjectURL(recordedBlob.url);
                        setRecordedBlob(null);
                      }}
                      className="p-2 rounded-full bg-white/10"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      disabled={sending}
                      onClick={sendVoiceNote}
                      className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1"
                    >
                      <Send className="w-3.5 h-3.5" /> Send
                    </button>
                  </div>
                </div>
              ) : recording ? (
                <div className="flex items-center justify-between gap-3 bg-rose-500/15 border border-rose-500/40 rounded-full px-4 py-2">
                  <div className="flex items-center gap-2 text-sm text-rose-200 font-mono tabular-nums">
                    <Mic className="w-4 h-4" />
                    Recording {formatDuration(recSeconds)}
                  </div>
                  <div className="flex items-center gap-2">
                    <button type="button" onClick={() => stopRecording(true)} className="px-3 py-1.5 rounded-full text-xs bg-white/10">Cancel</button>
                    <button type="button" onClick={() => stopRecording(false)} className="nenowa-btn px-4 py-1.5 rounded-full text-xs">Stop & preview</button>
                  </div>
                </div>
              ) : (
                <form onSubmit={handleSendText} className="flex items-center gap-1.5">
                  <button
                    type="button"
                    aria-label="Emoji"
                    onClick={() => setPicker((p) => (p === 'emoji' ? 'none' : 'emoji'))}
                    className="p-2 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)]"
                  >
                    <Smile className="w-5 h-5" />
                  </button>
                  <button
                    type="button"
                    aria-label="Stickers"
                    onClick={() => setPicker((p) => (p === 'sticker' ? 'none' : 'sticker'))}
                    className="p-2 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)]"
                  >
                    <Sticker className="w-5 h-5" />
                  </button>
                  <label className="p-2 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)] cursor-pointer" title="Attach file">
                    <Paperclip className="w-5 h-5" />
                    <input type="file" onChange={handleAttachFile} className="hidden" />
                  </label>
                  <button
                    type="button"
                    title="Toggle view-once mode"
                    onClick={() => setViewOnce((v) => !v)}
                    className={`w-8 h-8 rounded-full text-xs font-bold border shrink-0 transition-colors ${
                      viewOnce
                        ? 'nenowa-gradient border-transparent text-white'
                        : 'border-[var(--nenowa-line)] text-[var(--nenowa-dim)] hover:text-white'
                    }`}
                  >
                    1
                  </button>
                  <input
                    value={draft}
                    onChange={(e) => emitTyping(e.target.value)}
                    placeholder={viewOnce ? 'Type a view-once message...' : 'Type a message or paste a link...'}
                    className="flex-1 min-w-0 rounded-full bg-black/40 border border-[var(--nenowa-line)] px-4 py-2.5 text-sm"
                  />
                  {draft.trim() ? (
                    <button
                      type="submit"
                      disabled={sending}
                      aria-label="Send message"
                      className="nenowa-btn p-2.5 rounded-full shrink-0"
                    >
                      <Send className="w-4 h-4" />
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={startRecording}
                      aria-label="Record voice message"
                      className="nenowa-btn p-2.5 rounded-full shrink-0"
                    >
                      <Mic className="w-4 h-4" />
                    </button>
                  )}
                </form>
              )}
            </div>
          </>
        )}
      </section>

      {/* RIGHT DRAWER: WhatsApp-style Contact / Group Info */}
      {activeConv && infoOpen && (
        <>
          <div className="hidden xl:flex min-h-0 flex-col border-l border-[var(--nenowa-line)]">
            <ChatInfoPanel
              key={activeConv.id}
              conversation={activeConv}
              messages={messages}
              allUsers={users}
              onClose={() => setInfoOpen(false)}
              onJumpToMessage={(msgId) => {
                document.getElementById(`msg-${msgId}`)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
              }}
              onOpenSearch={() => setMsgSearchOpen(true)}
              onLeftGroup={() => {
                setInfoOpen(false);
                setSelectedId('');
                onNavigate('#messages');
              }}
            />
          </div>
          <div className="xl:hidden absolute inset-0 z-30 flex justify-end bg-black/60" onClick={() => setInfoOpen(false)}>
            <div onClick={(e) => e.stopPropagation()} className="w-full max-w-sm h-full bg-[var(--nenowa-card)] border-l border-[var(--nenowa-line)] shadow-2xl">
              <ChatInfoPanel
                key={`${activeConv.id}-drawer`}
                conversation={activeConv}
                messages={messages}
                allUsers={users}
                onClose={() => setInfoOpen(false)}
                onJumpToMessage={(msgId) => {
                  setInfoOpen(false);
                  setTimeout(() => {
                    document.getElementById(`msg-${msgId}`)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
                  }, 60);
                }}
                onOpenSearch={() => {
                  setInfoOpen(false);
                  setMsgSearchOpen(true);
                }}
                onLeftGroup={() => {
                  setInfoOpen(false);
                  setSelectedId('');
                  onNavigate('#messages');
                }}
              />
            </div>
          </div>
        </>
      )}

      {/* New Direct Chat Modal */}
      {newChatOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" onClick={() => setNewChatOpen(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-md nenowa-surface rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">Start a conversation</h3>
              <button type="button" onClick={() => setNewChatOpen(false)}><X className="w-4 h-4" /></button>
            </div>
            <div className="max-h-72 overflow-y-auto space-y-1">
              {otherUsers.length === 0 ? (
                <div className="py-6 text-center text-xs text-[var(--nenowa-dim)]">
                  No other users have signed in yet. Open a second account to test live chat!
                </div>
              ) : (
                otherUsers.map((u) => (
                  <button
                    key={u.uid}
                    type="button"
                    onClick={() => handleStartDirect(u)}
                    className="w-full flex items-center gap-3 p-2.5 rounded-xl hover:bg-white/5 text-left"
                  >
                    <Avatar name={u.displayName} src={u.photoURL} size="sm" online={onlineUserIds.has(u.uid)} />
                    <div className="min-w-0">
                      <div className="text-sm font-medium truncate">{u.displayName}</div>
                      <div className="text-xs text-[var(--nenowa-dim)]">@{u.username}</div>
                    </div>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* New Group Modal */}
      {newGroupOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" onClick={resetGroupModal}>
          <form onSubmit={handleCreateGroup} onClick={(e) => e.stopPropagation()} className="w-full max-w-md nenowa-surface rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">Create group chat</h3>
              <button type="button" onClick={resetGroupModal}><X className="w-4 h-4" /></button>
            </div>
            <div className="flex items-center gap-3">
              <label className="relative w-16 h-16 rounded-full shrink-0 border border-dashed border-[var(--nenowa-line)] bg-black/30 hover:bg-white/5 cursor-pointer flex items-center justify-center overflow-hidden transition-colors" title="Upload group icon">
                {groupIconPreview ? (
                  <img src={groupIconPreview} alt="Group icon preview" className="w-full h-full object-cover" />
                ) : (
                  <Camera className="w-5 h-5 text-[var(--nenowa-dim)]" />
                )}
                <input
                  type="file"
                  accept="image/*"
                  className="hidden"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (!f) return;
                    if (groupIconPreview) URL.revokeObjectURL(groupIconPreview);
                    setGroupIconFile(f);
                    setGroupIconPreview(URL.createObjectURL(f));
                  }}
                />
              </label>
              <div className="flex-1 min-w-0 space-y-1">
                <input required maxLength={80} value={groupTitle} onChange={(e) => setGroupTitle(e.target.value)} placeholder="Group name" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm" />
                <div className="text-[11px] text-[var(--nenowa-dim)]">Tap icon to add a group photo (optional)</div>
              </div>
            </div>
            <textarea maxLength={300} rows={2} value={groupDesc} onChange={(e) => setGroupDesc(e.target.value)} placeholder="Group description (optional)" className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm resize-none" />
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => setGroupVisibility('private')}
                className={`px-3 py-2 rounded-xl text-xs font-medium border flex items-center justify-center gap-1.5 transition-colors ${
                  groupVisibility === 'private'
                    ? 'bg-[#7b22f5]/25 border-[#d61fd0] text-white'
                    : 'bg-black/20 border-[var(--nenowa-line)] text-[var(--nenowa-dim)] hover:bg-white/5'
                }`}
              >
                <Lock className="w-3.5 h-3.5" /> Private (invite only)
              </button>
              <button
                type="button"
                onClick={() => setGroupVisibility('public')}
                className={`px-3 py-2 rounded-xl text-xs font-medium border flex items-center justify-center gap-1.5 transition-colors ${
                  groupVisibility === 'public'
                    ? 'bg-[#7b22f5]/25 border-[#d61fd0] text-white'
                    : 'bg-black/20 border-[var(--nenowa-line)] text-[var(--nenowa-dim)] hover:bg-white/5'
                }`}
              >
                <Globe className="w-3.5 h-3.5" /> Public (joinable)
              </button>
            </div>
            <div className="space-y-1 max-h-48 overflow-y-auto">
              <div className="text-xs text-[var(--nenowa-dim)] pb-1">Select members ({groupMembers.size} selected)</div>
              {otherUsers.map((u) => {
                const checked = groupMembers.has(u.uid);
                return (
                  <label key={u.uid} className="flex items-center justify-between gap-3 p-2 rounded-xl hover:bg-white/5 cursor-pointer">
                    <div className="flex items-center gap-2.5">
                      <Avatar name={u.displayName} src={u.photoURL} size="xs" />
                      <span className="text-sm">{u.displayName}</span>
                    </div>
                    <input
                      type="checkbox"
                      checked={checked}
                      onChange={() => {
                        setGroupMembers((prev) => {
                          const next = new Set(prev);
                          if (next.has(u.uid)) next.delete(u.uid);
                          else next.add(u.uid);
                          return next;
                        });
                      }}
                      className="w-4 h-4 accent-[#d61fd0]"
                    />
                  </label>
                );
              })}
            </div>
            <button type="submit" disabled={creatingGroup} className="nenowa-btn w-full py-2.5 rounded-full text-sm disabled:opacity-50">
              {creatingGroup ? 'Creating group...' : 'Create group'}
            </button>
          </form>
        </div>
      )}

      {/* Discover Public Groups Modal */}
      {discoverOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4" onClick={() => setDiscoverOpen(false)}>
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-md nenowa-surface rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="font-semibold">Discover public groups</h3>
              <button type="button" onClick={() => setDiscoverOpen(false)} aria-label="Close"><X className="w-4 h-4" /></button>
            </div>
            <p className="text-xs text-[var(--nenowa-dim)]">
              Join a group to add it to your inbox, or message the admin directly first. Private groups only appear for invited members.
            </p>
            <div className="space-y-2 max-h-80 overflow-y-auto">
              {loadingGroups ? (
                <p className="text-xs text-[var(--nenowa-dim)] py-6 text-center">Loading public groups...</p>
              ) : publicGroups.filter((g) => !g.memberIds.includes(profile.uid)).length === 0 ? (
                <div className="text-center py-6 space-y-2">
                  <p className="text-xs text-[var(--nenowa-dim)]">No new public groups to join right now.</p>
                  <button
                    type="button"
                    onClick={() => {
                      setDiscoverOpen(false);
                      setNewGroupOpen(true);
                    }}
                    className="nenowa-btn px-4 py-1.5 rounded-full text-xs"
                  >
                    Create a group
                  </button>
                </div>
              ) : (
                publicGroups
                  .filter((g) => !g.memberIds.includes(profile.uid))
                  .map((g) => (
                    <div key={g.id} className="p-3 rounded-xl bg-black/25 border border-[var(--nenowa-line)] flex items-center gap-3">
                      <Avatar name={g.title || 'Group'} src={g.photoURL} size="md" />
                      <div className="flex-1 min-w-0">
                        <div className="font-semibold text-sm truncate">{g.title || 'Group chat'}</div>
                        <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                          {g.memberIds.length} {g.memberIds.length === 1 ? 'member' : 'members'}
                          {g.description ? ` · ${g.description}` : ''}
                        </div>
                      </div>
                      <div className="flex items-center gap-1.5 shrink-0">
                        <button
                          type="button"
                          disabled={joiningGroupId === g.id}
                          onClick={() => handleJoinGroup(g)}
                          className="nenowa-btn px-3 py-1.5 rounded-full text-[11px] disabled:opacity-50"
                        >
                          {joiningGroupId === g.id ? 'Joining...' : 'Join'}
                        </button>
                        <button
                          type="button"
                          title="Inbox group admin"
                          onClick={() => handleInboxGroupAdmin(g)}
                          className="p-1.5 rounded-full bg-white/10 hover:bg-white/15"
                        >
                          <MessageCircle className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    </div>
                  ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* View-Once Revealed Modal */}
      {revealed && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/90 p-4"
          onClick={() => {
            if (revealed.data.audioUrl) URL.revokeObjectURL(revealed.data.audioUrl);
            setRevealed(null);
          }}
        >
          <div onClick={(e) => e.stopPropagation()} className="w-full max-w-md nenowa-surface rounded-3xl p-6 space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2 text-sm font-semibold text-[#e879f9]">
                <Lock className="w-4 h-4" /> View-once message
              </div>
              <button
                type="button"
                onClick={() => {
                  if (revealed.data.audioUrl) URL.revokeObjectURL(revealed.data.audioUrl);
                  setRevealed(null);
                }}
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            {revealed.data.kind === 'text' ? (
              <div className="p-5 rounded-2xl bg-black/40 border border-[var(--nenowa-line)] text-base leading-relaxed whitespace-pre-wrap break-words">
                {revealed.data.text}
              </div>
            ) : revealed.data.audioUrl ? (
              <div className="p-4 rounded-2xl bg-black/40 border border-[var(--nenowa-line)] flex justify-center">
                <VoiceMessagePlayer
                  src={revealed.data.audioUrl}
                  duration={revealed.data.duration}
                  onEnded={() => showToast('Voice message finished and expired.')}
                />
              </div>
            ) : null}
            <p className="text-xs text-[var(--nenowa-dim)]">
              This message has been marked as opened and removed from storage. Once you close this window it cannot be reopened inside NENOWA. Note: external screenshots or audio recording cannot be technically prevented.
            </p>
            <button
              type="button"
              onClick={() => {
                if (revealed.data.audioUrl) URL.revokeObjectURL(revealed.data.audioUrl);
                setRevealed(null);
              }}
              className="nenowa-btn w-full py-2.5 rounded-full text-sm"
            >
              Close & expire
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
