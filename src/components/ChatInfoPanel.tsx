import { useEffect, useMemo, useState } from 'react';
import {
  Archive,
  Ban,
  Bell,
  BellOff,
  Camera,
  Check,
  Copy,
  Edit3,
  ExternalLink,
  FileText,
  Flag,
  Globe,
  Link2,
  Lock,
  LogOut,
  Pin,
  Search,
  Shield,
  Star,
  UserMinus,
  UserPlus,
  X,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { formatClockTime, safeHref } from '../lib/assets';
import { getFriendlyError } from '../lib/firebase';
import type { ChatMessage, Conversation, UserProfile } from '../lib/types';
import {
  isUserBlocked,
  leaveGroupConversation,
  submitReport,
  toggleArchiveConversation,
  toggleBlockUser,
  toggleMuteConversation,
  updateGroupInfo,
  updateGroupMembers,
  uploadMediaFile,
} from '../services/nenowaService';
import { getVideoThumbnailUrl, normalizeVideoPlaybackUrl } from '../services/mediaService';
import { Avatar } from './Avatar';

interface ChatInfoPanelProps {
  conversation: Conversation;
  messages: ChatMessage[];
  allUsers: UserProfile[];
  onClose: () => void;
  onJumpToMessage: (msgId: string) => void;
  onOpenSearch: () => void;
  onLeftGroup: () => void;
}

type MediaTab = 'media' | 'links' | 'docs' | 'starred';

export function ChatInfoPanel({
  conversation,
  messages,
  allUsers,
  onClose,
  onJumpToMessage,
  onOpenSearch,
  onLeftGroup,
}: ChatInfoPanelProps) {
  const { profile, onlineUserIds, showToast } = useApp();
  const [mediaTab, setMediaTab] = useState<MediaTab>('media');
  const [editing, setEditing] = useState(false);
  const [editTitle, setEditTitle] = useState(conversation.title || '');
  const [editDesc, setEditDesc] = useState(conversation.description || '');
  const [editVisibility, setEditVisibility] = useState<'private' | 'public'>(
    conversation.visibility === 'public' ? 'public' : 'private',
  );
  const [uploadingIcon, setUploadingIcon] = useState(false);
  const [savingInfo, setSavingInfo] = useState(false);
  const [addMemberOpen, setAddMemberOpen] = useState(false);
  const [blocked, setBlocked] = useState(false);

  const isGroup = conversation.type === 'group';
  const myUid = profile?.uid || '';
  const amAdmin = isGroup && conversation.adminIds.includes(myUid);
  const isMuted = (conversation.mutedBy || []).includes(myUid);
  const isArchived = (conversation.archivedBy || []).includes(myUid);

  const otherId = !isGroup ? conversation.memberIds.find((id) => id !== myUid) || '' : '';
  const otherMeta = !isGroup ? conversation.memberMeta?.[otherId] : undefined;
  const otherProfile = !isGroup ? allUsers.find((u) => u.uid === otherId) : undefined;

  const displayTitle = isGroup
    ? conversation.title || 'Group chat'
    : otherMeta?.displayName || otherProfile?.displayName || 'Direct message';
  const displayPhoto = isGroup
    ? conversation.photoURL
    : otherMeta?.photoURL || otherProfile?.photoURL;

  useEffect(() => {
    setEditTitle(conversation.title || '');
    setEditDesc(conversation.description || '');
    setEditVisibility(conversation.visibility === 'public' ? 'public' : 'private');
  }, [conversation.id, conversation.title, conversation.description, conversation.visibility]);

  useEffect(() => {
    if (!isGroup && myUid && otherId) {
      isUserBlocked(myUid, otherId).then(setBlocked).catch(() => {});
    }
  }, [isGroup, myUid, otherId]);

  const sharedMedia = useMemo(
    () => messages.filter((m) => !m.deleted && !m.viewOnce && (m.type === 'image' || m.type === 'video') && m.mediaUrl),
    [messages],
  );
  const sharedLinks = useMemo(
    () => messages.filter((m) => !m.deleted && !m.viewOnce && Boolean(m.linkPreview)),
    [messages],
  );
  const sharedDocs = useMemo(
    () => messages.filter((m) => !m.deleted && !m.viewOnce && (m.type === 'file' || m.type === 'voice') && m.mediaUrl),
    [messages],
  );
  const starredMessages = useMemo(
    () => messages.filter((m) => !m.deleted && (m.starredBy || []).includes(myUid)),
    [messages, myUid],
  );
  const pinnedMessages = useMemo(
    () => messages.filter((m) => !m.deleted && m.pinned),
    [messages],
  );

  const nonMembers = useMemo(
    () => allUsers.filter((u) => !u.suspended && !conversation.memberIds.includes(u.uid)),
    [allUsers, conversation.memberIds],
  );

  if (!profile) return null;

  const handleSaveGroup = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editTitle.trim()) return;
    setSavingInfo(true);
    try {
      await updateGroupInfo(conversation.id, {
        title: editTitle.trim(),
        description: editDesc.trim(),
        visibility: editVisibility,
      });
      setEditing(false);
      showToast('Group info updated');
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSavingInfo(false);
    }
  };

  const handleUploadGroupIcon = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      showToast('Please select an image file for the group icon.');
      return;
    }
    setUploadingIcon(true);
    try {
      const up = await uploadMediaFile(file);
      await updateGroupInfo(conversation.id, { photoURL: up.url });
      showToast('Group icon updated');
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setUploadingIcon(false);
    }
  };

  const handleAddMember = async (user: UserProfile) => {
    try {
      const nextIds = Array.from(new Set([...conversation.memberIds, user.uid]));
      const nextMeta = {
        ...(conversation.memberMeta || {}),
        [user.uid]: {
          displayName: user.displayName,
          username: user.username,
          photoURL: user.photoURL || '',
          verified: Boolean(user.verified),
        },
      };
      await updateGroupMembers(conversation.id, nextIds, conversation.adminIds, nextMeta);
      showToast(`Added ${user.displayName}`);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleRemoveMember = async (memberUid: string) => {
    const nextIds = conversation.memberIds.filter((id) => id !== memberUid);
    if (nextIds.length === 0) return;
    let nextAdmins = conversation.adminIds.filter((id) => id !== memberUid);
    if (nextAdmins.length === 0) nextAdmins = [nextIds[0]];
    try {
      await updateGroupMembers(conversation.id, nextIds, nextAdmins, conversation.memberMeta);
      showToast('Member removed');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleToggleAdmin = async (memberUid: string) => {
    const isTargetAdmin = conversation.adminIds.includes(memberUid);
    const nextAdmins = isTargetAdmin
      ? conversation.adminIds.filter((id) => id !== memberUid)
      : Array.from(new Set([...conversation.adminIds, memberUid]));
    if (nextAdmins.length === 0) {
      showToast('A group must have at least one admin.');
      return;
    }
    try {
      await updateGroupMembers(conversation.id, conversation.memberIds, nextAdmins, conversation.memberMeta);
      showToast(isTargetAdmin ? 'Admin role removed' : 'Promoted to group admin');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleLeaveGroup = async () => {
    try {
      await leaveGroupConversation(conversation, myUid);
      showToast('Left group');
      onLeftGroup();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleToggleBlock = async () => {
    if (!otherId) return;
    try {
      await toggleBlockUser(myUid, otherId, blocked);
      setBlocked((v) => !v);
      showToast(blocked ? 'Contact unblocked' : 'Contact blocked');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  return (
    <aside className="flex flex-col border-l border-[var(--nenowa-line)] bg-[#0f0c1d] min-h-0 h-full overflow-hidden">
      {/* Header */}
      <div className="px-4 py-3 border-b border-[var(--nenowa-line)] flex items-center justify-between gap-2 bg-black/20 shrink-0">
        <h2 className="font-semibold text-sm">{isGroup ? 'Group info' : 'Contact info'}</h2>
        <button
          type="button"
          aria-label="Close info panel"
          onClick={onClose}
          className="p-1.5 rounded-full hover:bg-white/10"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto divide-y divide-[var(--nenowa-line)]/70">
        {/* Identity Header */}
        <div className="p-5 flex flex-col items-center text-center gap-3">
          <div className="relative">
            <Avatar
              name={displayTitle}
              src={displayPhoto}
              size="xl"
              online={!isGroup && onlineUserIds.has(otherId)}
            />
            {isGroup && amAdmin && (
              <label
                title="Change group icon"
                className="absolute bottom-0 right-0 w-7 h-7 rounded-full nenowa-gradient flex items-center justify-center cursor-pointer border-2 border-[#0f0c1d] hover:opacity-90"
              >
                <Camera className="w-3.5 h-3.5 text-white" />
                <input
                  type="file"
                  accept="image/*"
                  disabled={uploadingIcon}
                  onChange={handleUploadGroupIcon}
                  className="hidden"
                />
              </label>
            )}
          </div>

          {!editing ? (
            <div className="space-y-1 max-w-full">
              <div className="flex items-center justify-center gap-1.5">
                <h3 className="text-base font-bold truncate">{displayTitle}</h3>
                {isGroup && amAdmin && (
                  <button
                    type="button"
                    aria-label="Edit group info"
                    onClick={() => setEditing(true)}
                    className="p-1 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)]"
                  >
                    <Edit3 className="w-3.5 h-3.5" />
                  </button>
                )}
              </div>
              <div className="text-xs text-[var(--nenowa-dim)] flex items-center justify-center gap-1.5 flex-wrap">
                <span>
                  {isGroup
                    ? `Group · ${conversation.memberIds.length} ${conversation.memberIds.length === 1 ? 'member' : 'members'}`
                    : otherMeta?.username
                      ? `@${otherMeta.username} · ${onlineUserIds.has(otherId) ? 'Online' : 'Offline'}`
                      : onlineUserIds.has(otherId)
                        ? 'Online'
                        : 'Offline'}
                </span>
                {isGroup && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-medium bg-white/10 text-white/80">
                    {conversation.visibility === 'public' ? (
                      <><Globe className="w-2.5 h-2.5" /> Public</>
                    ) : (
                      <><Lock className="w-2.5 h-2.5" /> Invite only</>
                    )}
                  </span>
                )}
              </div>
              {isGroup && conversation.description && (
                <p className="text-xs text-[var(--nenowa-text)]/80 pt-1 leading-relaxed break-words">
                  {conversation.description}
                </p>
              )}
              {isGroup && conversation.visibility === 'public' && (
                <button
                  type="button"
                  onClick={() => {
                    const link = `${window.location.origin}/#messages/${conversation.id}`;
                    navigator.clipboard?.writeText(link).then(
                      () => showToast('Group invite link copied'),
                      () => showToast(link),
                    );
                  }}
                  className="mt-1 inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-[11px] font-medium bg-white/10 hover:bg-white/15 transition-colors"
                >
                  <Copy className="w-3 h-3" /> Copy invite link
                </button>
              )}
              {!isGroup && otherProfile?.bio && (
                <p className="text-xs text-[var(--nenowa-text)]/80 pt-1 leading-relaxed break-words">
                  {otherProfile.bio}
                </p>
              )}
            </div>
          ) : (
            <form onSubmit={handleSaveGroup} className="w-full space-y-2.5 text-left pt-1">
              <input
                value={editTitle}
                onChange={(e) => setEditTitle(e.target.value)}
                required
                maxLength={80}
                placeholder="Group name"
                className="w-full rounded-xl bg-black/40 border border-[var(--nenowa-line)] px-3 py-2 text-xs"
              />
              <textarea
                value={editDesc}
                onChange={(e) => setEditDesc(e.target.value)}
                rows={3}
                maxLength={300}
                placeholder="Group description"
                className="w-full rounded-xl bg-black/40 border border-[var(--nenowa-line)] px-3 py-2 text-xs resize-none"
              />
              <label className="block space-y-1 text-[11px] text-[var(--nenowa-dim)]">
                <span>Who can join</span>
                <select
                  value={editVisibility}
                  onChange={(e) => setEditVisibility(e.target.value as 'private' | 'public')}
                  className="w-full rounded-xl bg-black/40 border border-[var(--nenowa-line)] px-3 py-2 text-xs text-white"
                >
                  <option value="private">Private (invite only)</option>
                  <option value="public">Public (users can discover &amp; join)</option>
                </select>
              </label>
              <div className="flex items-center gap-2">
                <button
                  type="submit"
                  disabled={savingInfo}
                  className="nenowa-btn flex-1 py-1.5 rounded-full text-xs flex items-center justify-center gap-1"
                >
                  <Check className="w-3.5 h-3.5" /> {savingInfo ? 'Saving' : 'Save'}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setEditing(false);
                    setEditTitle(conversation.title || '');
                    setEditDesc(conversation.description || '');
                    setEditVisibility(conversation.visibility === 'public' ? 'public' : 'private');
                  }}
                  className="px-3.5 py-1.5 rounded-full text-xs bg-white/10"
                >
                  Cancel
                </button>
              </div>
            </form>
          )}

          {/* Quick action bar */}
          <div className="grid grid-cols-3 gap-2 w-full pt-2">
            <button
              type="button"
              onClick={onOpenSearch}
              className="flex flex-col items-center gap-1 p-2.5 rounded-xl bg-white/5 hover:bg-white/10 text-[11px] transition-colors"
            >
              <Search className="w-4 h-4 text-[#e879f9]" />
              <span>Search</span>
            </button>
            <button
              type="button"
              onClick={() =>
                toggleMuteConversation(conversation.id, myUid, isMuted)
                  .then(() => showToast(isMuted ? 'Notifications unmuted' : 'Chat muted'))
                  .catch((err) => showToast(getFriendlyError(err)))
              }
              className="flex flex-col items-center gap-1 p-2.5 rounded-xl bg-white/5 hover:bg-white/10 text-[11px] transition-colors"
            >
              {isMuted ? (
                <BellOff className="w-4 h-4 text-amber-300" />
              ) : (
                <Bell className="w-4 h-4 text-[#e879f9]" />
              )}
              <span>{isMuted ? 'Muted' : 'Mute'}</span>
            </button>
            <button
              type="button"
              onClick={() =>
                toggleArchiveConversation(conversation.id, myUid, isArchived)
                  .then(() => showToast(isArchived ? 'Unarchived chat' : 'Chat archived'))
                  .catch((err) => showToast(getFriendlyError(err)))
              }
              className="flex flex-col items-center gap-1 p-2.5 rounded-xl bg-white/5 hover:bg-white/10 text-[11px] transition-colors"
            >
              <Archive className="w-4 h-4 text-[#e879f9]" />
              <span>{isArchived ? 'Unarchive' : 'Archive'}</span>
            </button>
          </div>
        </div>

        {/* Media, Links, Docs & Starred */}
        <div className="p-4 space-y-3">
          <div className="flex items-center gap-1 overflow-x-auto text-[11px]">
            {(
              [
                ['media', `Media (${sharedMedia.length})`],
                ['links', `Links (${sharedLinks.length})`],
                ['docs', `Docs (${sharedDocs.length})`],
                ['starred', `Starred (${starredMessages.length})`],
              ] as const
            ).map(([k, label]) => (
              <button
                key={k}
                type="button"
                onClick={() => setMediaTab(k)}
                className={`px-2.5 py-1 rounded-full whitespace-nowrap transition-colors ${
                  mediaTab === k ? 'nenowa-gradient text-white' : 'bg-white/5 text-[var(--nenowa-dim)] hover:bg-white/10'
                }`}
              >
                {label}
              </button>
            ))}
          </div>

          {mediaTab === 'media' && (
            sharedMedia.length === 0 ? (
              <p className="text-xs text-[var(--nenowa-dim)] py-2">No shared photos or videos yet.</p>
            ) : (
              <div className="grid grid-cols-3 gap-1.5">
                {sharedMedia.slice(-9).reverse().map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => onJumpToMessage(m.id)}
                    className="aspect-square rounded-lg overflow-hidden bg-black/40 border border-[var(--nenowa-line)]"
                  >
                    {m.type === 'video' ? (
                      <video
                        src={normalizeVideoPlaybackUrl(m.mediaUrl)}
                        poster={getVideoThumbnailUrl(m.mediaUrl, 320, 320) || undefined}
                        muted
                        playsInline
                        preload="metadata"
                        className="w-full h-full object-cover"
                      />
                    ) : (
                      <img src={safeHref(m.mediaUrl)} alt={m.mediaName || 'Shared media'} referrerPolicy="no-referrer" className="w-full h-full object-cover" />
                    )}
                  </button>
                ))}
              </div>
            )
          )}

          {mediaTab === 'links' && (
            sharedLinks.length === 0 ? (
              <p className="text-xs text-[var(--nenowa-dim)] py-2">No shared links yet.</p>
            ) : (
              <div className="space-y-2 max-h-48 overflow-y-auto">
                {sharedLinks.slice(-10).reverse().map((m) => (
                  <a
                    key={m.id}
                    href={safeHref(m.linkPreview?.url)}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="flex items-start gap-2.5 p-2 rounded-xl bg-black/25 hover:bg-white/5 text-xs"
                  >
                    <Link2 className="w-3.5 h-3.5 text-[#e879f9] shrink-0 mt-0.5" />
                    <div className="min-w-0 flex-1">
                      <div className="font-medium truncate">{m.linkPreview?.title || m.linkPreview?.domain}</div>
                      <div className="text-[11px] text-[var(--nenowa-dim)] truncate">{m.linkPreview?.domain}</div>
                    </div>
                    <ExternalLink className="w-3 h-3 opacity-60 shrink-0 mt-0.5" />
                  </a>
                ))}
              </div>
            )
          )}

          {mediaTab === 'docs' && (
            sharedDocs.length === 0 ? (
              <p className="text-xs text-[var(--nenowa-dim)] py-2">No documents or voice notes yet.</p>
            ) : (
              <div className="space-y-2 max-h-48 overflow-y-auto">
                {sharedDocs.slice(-10).reverse().map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => onJumpToMessage(m.id)}
                    className="w-full flex items-center gap-2.5 p-2 rounded-xl bg-black/25 hover:bg-white/5 text-left text-xs"
                  >
                    <FileText className="w-3.5 h-3.5 text-[#e879f9] shrink-0" />
                    <div className="min-w-0 flex-1">
                      <div className="font-medium truncate">{m.mediaName || (m.type === 'voice' ? 'Voice note' : 'Document')}</div>
                      <div className="text-[10px] text-[var(--nenowa-dim)]">{m.senderName} · {formatClockTime(m.createdAt)}</div>
                    </div>
                  </button>
                ))}
              </div>
            )
          )}

          {mediaTab === 'starred' && (
            starredMessages.length === 0 ? (
              <p className="text-xs text-[var(--nenowa-dim)] py-2">No starred messages yet.</p>
            ) : (
              <div className="space-y-2 max-h-48 overflow-y-auto">
                {starredMessages.map((m) => (
                  <button
                    key={m.id}
                    type="button"
                    onClick={() => onJumpToMessage(m.id)}
                    className="w-full text-left p-2 rounded-xl bg-black/25 hover:bg-white/5 text-xs space-y-0.5"
                  >
                    <div className="flex items-center gap-1 text-[10px] text-[var(--nenowa-dim)]">
                      <Star className="w-2.5 h-2.5 fill-current text-amber-300" />
                      <span>{m.senderName}</span>
                    </div>
                    <div className="truncate">{m.text || m.mediaName || m.type}</div>
                  </button>
                ))}
              </div>
            )
          )}
        </div>

        {/* Pinned Messages Summary */}
        {pinnedMessages.length > 0 && (
          <div className="p-4 space-y-2">
            <div className="text-xs font-semibold text-[var(--nenowa-dim)] flex items-center gap-1.5">
              <Pin className="w-3.5 h-3.5" /> Pinned messages ({pinnedMessages.length})
            </div>
            <div className="space-y-1.5">
              {pinnedMessages.map((m) => (
                <button
                  key={m.id}
                  type="button"
                  onClick={() => onJumpToMessage(m.id)}
                  className="w-full text-left text-xs p-2 rounded-xl bg-black/25 hover:bg-white/5 truncate"
                >
                  <span className="font-semibold">{m.senderName}: </span>
                  <span className="text-[var(--nenowa-dim)]">{m.text || m.type}</span>
                </button>
              ))}
            </div>
          </div>
        )}

        {/* Group Members List & Controls */}
        {isGroup && (
          <div className="p-4 space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-[var(--nenowa-dim)]">
                {conversation.memberIds.length} members
              </span>
              {amAdmin && (
                <button
                  type="button"
                  onClick={() => setAddMemberOpen((v) => !v)}
                  className="text-xs text-[#e879f9] hover:underline flex items-center gap-1"
                >
                  <UserPlus className="w-3.5 h-3.5" /> Add
                </button>
              )}
            </div>

            {addMemberOpen && amAdmin && (
              <div className="p-2.5 rounded-xl bg-black/35 border border-[var(--nenowa-line)] space-y-1.5 max-h-40 overflow-y-auto">
                {nonMembers.length === 0 ? (
                  <div className="text-[11px] text-[var(--nenowa-dim)] py-1">All available users are already in this group.</div>
                ) : (
                  nonMembers.map((u) => (
                    <button
                      key={u.uid}
                      type="button"
                      onClick={() => handleAddMember(u)}
                      className="w-full flex items-center justify-between gap-2 p-1.5 rounded-lg hover:bg-white/10 text-xs"
                    >
                      <span className="truncate">{u.displayName}</span>
                      <UserPlus className="w-3.5 h-3.5 text-[#e879f9] shrink-0" />
                    </button>
                  ))
                )}
              </div>
            )}

            <div className="space-y-1.5">
              {conversation.memberIds.map((uid) => {
                const meta = conversation.memberMeta?.[uid];
                const uProfile = allUsers.find((u) => u.uid === uid);
                const name = uid === myUid ? 'You' : meta?.displayName || uProfile?.displayName || 'Member';
                const photo = meta?.photoURL || uProfile?.photoURL;
                const isMemberAdmin = conversation.adminIds.includes(uid);
                return (
                  <div key={uid} className="flex items-center justify-between gap-2 py-1.5">
                    <div className="flex items-center gap-2.5 min-w-0">
                      <Avatar name={name} src={photo} size="xs" online={uid !== myUid && onlineUserIds.has(uid)} />
                      <div className="min-w-0">
                        <div className="text-xs font-medium truncate">{name}</div>
                        <div className="text-[10px] text-[var(--nenowa-dim)]">
                          {isMemberAdmin ? 'Group admin' : 'Member'}
                        </div>
                      </div>
                    </div>
                    {amAdmin && uid !== myUid && (
                      <div className="flex items-center gap-1 shrink-0">
                        <button
                          type="button"
                          title={isMemberAdmin ? 'Dismiss admin' : 'Make group admin'}
                          onClick={() => handleToggleAdmin(uid)}
                          className="p-1.5 rounded-lg hover:bg-white/10 text-[var(--nenowa-dim)] hover:text-[#e879f9]"
                        >
                          <Shield className="w-3.5 h-3.5" />
                        </button>
                        <button
                          type="button"
                          title="Remove member"
                          onClick={() => handleRemoveMember(uid)}
                          className="p-1.5 rounded-lg hover:bg-white/10 text-[var(--nenowa-dim)] hover:text-rose-400"
                        >
                          <UserMinus className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        )}

        {/* Privacy & Safety Actions */}
        <div className="p-4 space-y-1.5">
          {!isGroup && otherId && (
            <button
              type="button"
              onClick={handleToggleBlock}
              className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-rose-300 hover:bg-rose-500/10 transition-colors"
            >
              <Ban className="w-4 h-4 shrink-0" />
              {blocked ? `Unblock ${displayTitle}` : `Block ${displayTitle}`}
            </button>
          )}
          <button
            type="button"
            onClick={() =>
              submitReport(myUid, isGroup ? 'message' : 'user', isGroup ? conversation.id : otherId, `Reported from ${isGroup ? 'group' : 'contact'} info`)
                .then(() => showToast('Submitted for safety review'))
                .catch((err) => showToast(getFriendlyError(err)))
            }
            className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-amber-300 hover:bg-amber-500/10 transition-colors"
          >
            <Flag className="w-4 h-4 shrink-0" />
            Report {isGroup ? 'group' : 'contact'}
          </button>
          {isGroup && (
            <button
              type="button"
              onClick={handleLeaveGroup}
              className="w-full flex items-center gap-2.5 px-3 py-2 rounded-xl text-xs font-medium text-rose-300 hover:bg-rose-500/10 transition-colors"
            >
              <LogOut className="w-4 h-4 shrink-0" />
              Exit group
            </button>
          )}
          <p className="text-[11px] text-[var(--nenowa-dim)] px-3 pt-2 leading-relaxed">
            Privacy notice: Protected by TLS in transit and Firestore membership rules. View-once messages limit replay inside NENOWA, though external capture cannot be prevented.
          </p>
        </div>
      </div>
    </aside>
  );
}
