import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { onAuthStateChanged, signInWithPopup, signOut, type User } from 'firebase/auth';
import { collection, limit, onSnapshot, query, where } from 'firebase/firestore';
import { LOCKED_PAGE_IDS, parseDisabledPages, parseHeroBanner } from '../lib/assets';
import { auth, db, getFriendlyError, googleProvider, testConnection } from '../lib/firebase';
import { realtimeClient } from '../lib/realtime';
import type { AppNotification, HeroBannerConfig, UserPrivate, UserProfile } from '../lib/types';
import { syncUserOnSignIn } from '../services/nenowaService';

interface PlayingTrack {
  id: string;
  title: string;
  artist: string;
  url: string;
}

interface AppContextValue {
  authReady: boolean;
  firebaseUser: User | null;
  profile: UserProfile | null;
  priv: UserPrivate | null;
  isAdmin: boolean;
  toastMessage: string;
  onlineUserIds: Set<string>;
  notifications: AppNotification[];
  unreadNotifications: number;
  playingTrack: PlayingTrack | null;
  platformSettings: Record<string, string>;
  disabledPages: Set<string>;
  heroBanner: HeroBannerConfig;
  isPageEnabled: (pageId: string) => boolean;
  setPlayingTrack: (track: PlayingTrack | null) => void;
  showToast: (msg: string) => void;
  signInWithGoogle: () => Promise<void>;
  logOut: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AppContext = createContext<AppContextValue | null>(null);

export function AppProvider({ children }: { children: React.ReactNode }) {
  const [authReady, setAuthReady] = useState(false);
  const [firebaseUser, setFirebaseUser] = useState<User | null>(null);
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [priv, setPriv] = useState<UserPrivate | null>(null);
  const [isAdmin, setIsAdmin] = useState(false);
  const [toastMessage, setToastMessage] = useState('');
  const [onlineUserIds, setOnlineUserIds] = useState<Set<string>>(new Set());
  const [notifications, setNotifications] = useState<AppNotification[]>([]);
  const [playingTrack, setPlayingTrack] = useState<PlayingTrack | null>(null);
  const [platformSettings, setPlatformSettings] = useState<Record<string, string>>({});

  const showToast = useCallback((msg: string) => {
    setToastMessage(msg);
  }, []);

  useEffect(() => {
    if (!toastMessage) return;
    const t = setTimeout(() => setToastMessage(''), 3200);
    return () => clearTimeout(t);
  }, [toastMessage]);

  useEffect(() => {
    testConnection();
  }, []);

  // Real-time public platform settings (page visibility, hero banner, announcement)
  useEffect(() => {
    const q = query(collection(db, 'platformSettings'), limit(100));
    const unsub = onSnapshot(
      q,
      (snap) => {
        const next: Record<string, string> = {};
        snap.docs.forEach((d) => {
          next[d.id] = String((d.data() as { value?: string }).value ?? '');
        });
        setPlatformSettings(next);
      },
      (err) => {
        console.error('Platform settings listener error:', err);
      },
    );
    return unsub;
  }, []);

  const refreshProfile = useCallback(async () => {
    const user = auth.currentUser;
    if (!user) return;
    try {
      const synced = await syncUserOnSignIn(user);
      setProfile(synced.profile);
      setPriv(synced.priv);
      setIsAdmin(synced.isAdmin);
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  }, [showToast]);

  useEffect(() => {
    const unsub = onAuthStateChanged(auth, async (user) => {
      setFirebaseUser(user);
      if (user) {
        try {
          const synced = await syncUserOnSignIn(user);
          setProfile(synced.profile);
          setPriv(synced.priv);
          setIsAdmin(synced.isAdmin);
          realtimeClient.connect(user.uid, synced.profile.displayName);
        } catch (err) {
          console.error('Auth sync error:', err);
          showToast(getFriendlyError(err));
        }
      } else {
        setProfile(null);
        setPriv(null);
        setIsAdmin(false);
        setNotifications([]);
        realtimeClient.disconnect();
      }
      setAuthReady(true);
    });
    return () => unsub();
  }, [showToast]);

  // Listen to WebSocket online presence updates
  useEffect(() => {
    return realtimeClient.subscribe((ev) => {
      if (ev.type === 'presence:sync') {
        setOnlineUserIds(new Set(ev.onlineUserIds));
      }
    });
  }, []);

  // Real-time notifications inbox when signed in
  const uid = firebaseUser?.uid;
  useEffect(() => {
    if (!authReady || !uid) return;
    const q = query(collection(db, 'notifications'), where('recipientId', '==', uid), limit(30));
    const unsub = onSnapshot(
      q,
      (snap) => {
        const list = snap.docs
          .map((d) => ({ ...(d.data() as AppNotification), id: d.id }))
          .sort((a, b) => {
            const ta = (a.createdAt as { seconds?: number } | null)?.seconds || 0;
            const tb = (b.createdAt as { seconds?: number } | null)?.seconds || 0;
            return tb - ta;
          });
        setNotifications(list);
      },
      (err) => {
        console.error('Notification listener error:', err);
      },
    );
    return unsub;
  }, [authReady, uid]);

  const signInWithGoogle = useCallback(async () => {
    try {
      await signInWithPopup(auth, googleProvider);
      showToast('Signed in to NENOWA');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  }, [showToast]);

  const logOut = useCallback(async () => {
    try {
      await signOut(auth);
      realtimeClient.disconnect();
      showToast('Signed out');
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  }, [showToast]);

  const disabledPages = useMemo(
    () => parseDisabledPages(platformSettings),
    [platformSettings],
  );

  const heroBanner = useMemo(
    () => parseHeroBanner(platformSettings),
    [platformSettings],
  );

  const isPageEnabled = useCallback(
    (pageId: string) => {
      const normalized = pageId.toLowerCase().trim();
      if (LOCKED_PAGE_IDS.has(normalized) || normalized === 'admin' || normalized === 'login') {
        return true;
      }
      return !disabledPages.has(normalized);
    },
    [disabledPages],
  );

  const unreadNotifications = notifications.filter((n) => !n.read).length;

  return (
    <AppContext.Provider
      value={{
        authReady,
        firebaseUser,
        profile,
        priv,
        isAdmin,
        toastMessage,
        onlineUserIds,
        notifications,
        unreadNotifications,
        playingTrack,
        platformSettings,
        disabledPages,
        heroBanner,
        isPageEnabled,
        setPlayingTrack,
        showToast,
        signInWithGoogle,
        logOut,
        refreshProfile,
      }}
    >
      {children}
    </AppContext.Provider>
  );
}

export function useApp() {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
