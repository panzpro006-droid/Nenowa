import { useEffect, useState } from 'react';
import { collection, getDocs, limit, query, where } from 'firebase/firestore';
import { Send, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { db, getFriendlyError } from '../lib/firebase';
import type { Conversation, InternalRefData } from '../lib/types';
import { sendChatMessage } from '../services/nenowaService';
import { Avatar } from './Avatar';

interface ShareToChatModalProps {
  item: InternalRefData | null;
  onClose: () => void;
}

export function ShareToChatModal({ item, onClose }: ShareToChatModalProps) {
  const { profile, showToast } = useApp();
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [note, setNote] = useState('');
  const [loading, setLoading] = useState(true);
  const [sendingId, setSendingId] = useState<string | null>(null);

  useEffect(() => {
    if (!item || !profile) return;
    let active = true;
    setLoading(true);
    getDocs(
      query(collection(db, 'conversations'), where('memberIds', 'array-contains', profile.uid), limit(30)),
    )
      .then((snap) => {
        if (!active) return;
        setConversations(snap.docs.map((d) => ({ ...(d.data() as Conversation), id: d.id })));
      })
      .catch((err) => showToast(getFriendlyError(err)))
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [item, profile, showToast]);

  if (!item) return null;

  const getConvLabel = (c: Conversation) => {
    if (c.type === 'group') return c.title || 'Group chat';
    const otherId = c.memberIds.find((id) => id !== profile?.uid) || '';
    return c.memberMeta?.[otherId]?.displayName || 'Direct message';
  };

  const getConvPhoto = (c: Conversation) => {
    if (c.type === 'group') return c.photoURL;
    const otherId = c.memberIds.find((id) => id !== profile?.uid) || '';
    return c.memberMeta?.[otherId]?.photoURL;
  };

  const handleSend = async (conv: Conversation) => {
    if (!profile) return;
    setSendingId(conv.id);
    try {
      await sendChatMessage(conv, profile, {
        type: 'internal_ref',
        text: note.trim() || `Shared ${item.kind}: ${item.title}`,
        internalRef: item,
      });
      showToast(`Sent to ${getConvLabel(conv)}`);
      onClose();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSendingId(null);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 backdrop-blur-sm p-4"
      onClick={onClose}
    >
      <div
        className="w-full max-w-md nenowa-surface rounded-2xl p-5 space-y-4"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold">Share to chat</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="p-2 rounded-full hover:bg-white/10 transition-colors"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="p-3 rounded-xl bg-black/30 border border-[var(--nenowa-line)] space-y-1">
          <div className="text-xs text-[var(--nenowa-dim)] capitalize">{item.kind}</div>
          <div className="text-sm font-semibold truncate">{item.title}</div>
          {item.subtitle && <div className="text-xs text-[var(--nenowa-dim)] truncate">{item.subtitle}</div>}
        </div>

        <input
          value={note}
          onChange={(e) => setNote(e.target.value)}
          placeholder="Add an optional note..."
          className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
        />

        <div className="max-h-60 overflow-y-auto space-y-1">
          {loading ? (
            <div className="py-6 text-center text-sm text-[var(--nenowa-dim)]">Loading conversations...</div>
          ) : conversations.length === 0 ? (
            <div className="py-6 text-center text-sm text-[var(--nenowa-dim)]">
              No conversations yet. Start a chat in Messages first.
            </div>
          ) : (
            conversations.map((conv) => (
              <div
                key={conv.id}
                className="flex items-center justify-between gap-3 p-2.5 rounded-xl hover:bg-white/5 transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <Avatar name={getConvLabel(conv)} src={getConvPhoto(conv)} size="sm" />
                  <div className="min-w-0">
                    <div className="text-sm font-medium truncate">{getConvLabel(conv)}</div>
                    <div className="text-xs text-[var(--nenowa-dim)]">
                      {conv.type === 'group' ? `${conv.memberIds.length} members` : 'Direct message'}
                    </div>
                  </div>
                </div>
                <button
                  type="button"
                  disabled={sendingId === conv.id}
                  onClick={() => handleSend(conv)}
                  className="nenowa-btn px-3.5 py-1.5 rounded-full text-xs flex items-center gap-1.5 shrink-0 whitespace-nowrap"
                >
                  <Send className="w-3.5 h-3.5" />
                  {sendingId === conv.id ? 'Sending' : 'Send'}
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
