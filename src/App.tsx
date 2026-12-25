import { useCallback, useEffect, useState } from 'react';
import {
  Bell,
  Compass,
  Home,
  Mail,
  Menu,
  PanelRightClose,
  PanelRightOpen,
  PlaySquare,
  Plus,
  Search,
  User,
  X,
} from 'lucide-react';
import { AppProvider, useApp } from './context/AppContext';
import { ADMIN_SECTIONS, safeHref, toSlug } from './lib/assets';
import { realtimeClient, type CallSignalPayload } from './lib/realtime';
import type { EcosystemItem, InternalRefData, Post, Story, UserProfile } from './lib/types';
import {
  listEcosystemItems,
  listMyFollowingIds,
  listMyMemberships,
  listPublicPosts,
  listSavedPostIds,
  listStories,
  listUsers,
} from './services/nenowaService';
import { AdminCenterView } from './components/AdminCenterView';
import { Avatar } from './components/Avatar';
import { CallModal, IncomingCallBanner, type ActiveCallSession } from './components/CallModal';
import { CreatorStudioView } from './components/CreatorStudioView';
import { ErrorBoundary } from './components/ErrorBoundary';
import { LeftSidebar } from './components/LeftSidebar';
import { MessagingView } from './components/MessagingView';
import { RightUpdatesDrawer } from './components/RightUpdatesDrawer';
import { ShareToChatModal } from './components/ShareToChatModal';
import {
  CreateView,
  EcosystemView,
  ExploreView,
  HomeView,
  LiveView,
  NotificationsView,
  PeopleGrid,
  ProfileView,
  SettingsView,
  WalletView,
} from './components/SocialViews';
import { PostCard } from './components/PostCard';

const PUBLIC_MENU = [
  'Home',
  'Explore',
  'Watch',
  'Media',
  'Music',
  'Live',
  'Discover',
  'Communities',
  'Opportunities',
  'Learning',
  'Events',
  'Marketplace',
  'Messages',
  'Notifications',
  'Saved',
  'Wallet',
  'Profile',
] as const;

function NenowaShell() {
  const {
    profile,
    isAdmin,
    onlineUserIds,
    platformSettings,
    unreadNotifications,
    toastMessage,
    playingTrack,
    isPageEnabled,
    setPlayingTrack,
    signInWithGoogle,
  } = useApp();

  const [hash, setHash] = useState<string>(() => window.location.hash || '#home');
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [updatesOpen, setUpdatesOpen] = useState<boolean>(() => {
    try {
      const saved = localStorage.getItem('nenowa_updates_open');
      if (saved === '1') return true;
      if (saved === '0') return false;
      return typeof window !== 'undefined' && window.innerWidth >= 1280;
    } catch {
      return false;
    }
  });
  const toggleUpdatesPanel = useCallback(() => {
    setUpdatesOpen((prev) => {
      const next = !prev;
      try {
        localStorage.setItem('nenowa_updates_open', next ? '1' : '0');
      } catch {
        // Ignore storage quota errors
      }
      return next;
    });
  }, []);
  const hasAnnouncement = Boolean((platformSettings.announcement || '').trim());
  const [searchInput, setSearchInput] = useState('');

  const [posts, setPosts] = useState<Post[]>([]);
  const [users, setUsers] = useState<UserProfile[]>([]);
  const [stories, setStories] = useState<Story[]>([]);
  const [ecosystemItems, setEcosystemItems] = useState<EcosystemItem[]>([]);
  const [savedIds, setSavedIds] = useState<Set<string>>(new Set());
  const [followingIds, setFollowingIds] = useState<Set<string>>(new Set());
  const [membershipIds, setMembershipIds] = useState<Set<string>>(new Set());
  const [shareItem, setShareItem] = useState<InternalRefData | null>(null);
  const [activeCall, setActiveCall] = useState<ActiveCallSession | null>(null);
  const [incomingCall, setIncomingCall] = useState<CallSignalPayload | null>(null);

  useEffect(() => {
    if (!profile) {
      setIncomingCall(null);
      return;
    }
    return realtimeClient.subscribe((ev) => {
      if (ev.type === 'call:invite' && ev.fromUserId !== profile.uid) {
        if (!activeCall) {
          setIncomingCall(ev);
        }
      } else if (ev.type === 'call:end' || ev.type === 'call:decline') {
        setIncomingCall((cur) => (cur && cur.roomName === ev.roomName ? null : cur));
      }
    });
  }, [profile, activeCall]);

  const navigate = useCallback((nextHash: string) => {
    const clean = nextHash.startsWith('#') ? nextHash : `#${nextHash}`;
    window.location.hash = clean;
    setHash(clean);
    setSidebarOpen(false);
    if (typeof window !== 'undefined' && window.innerWidth < 1280) {
      setUpdatesOpen(false);
    }
  }, []);

  useEffect(() => {
    const onHash = () => {
      setHash(window.location.hash || '#home');
      setSidebarOpen(false);
      if (window.innerWidth < 1280) {
        setUpdatesOpen(false);
      }
    };
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  const refreshData = useCallback(async () => {
    try {
      const [p, u, s, e] = await Promise.all([
        listPublicPosts(40).catch(() => []),
        listUsers(60).catch(() => []),
        listStories(20).catch(() => []),
        listEcosystemItems(undefined, 80).catch(() => []),
      ]);
      setPosts(p);
      setUsers(u);
      setStories(s);
      setEcosystemItems(e);
    } catch (err) {
      console.error('Data refresh error:', err);
    }
  }, []);

  useEffect(() => {
    refreshData();
  }, [refreshData]);

  useEffect(() => {
    if (!profile) {
      setSavedIds(new Set());
      setFollowingIds(new Set());
      setMembershipIds(new Set());
      return;
    }
    Promise.all([
      listSavedPostIds(profile.uid).catch(() => new Set<string>()),
      listMyFollowingIds(profile.uid).catch(() => new Set<string>()),
      listMyMemberships(profile.uid).catch(() => new Set<string>()),
    ]).then(([sv, fl, mb]) => {
      setSavedIds(sv);
      setFollowingIds(fl);
      setMembershipIds(mb);
    });
  }, [profile]);

  // Parse hash route
  const raw = hash.replace(/^#\/?/, '');
  const [routeName = 'home', routeArg = ''] = raw.split('/');
  const route = routeName.toLowerCase() || 'home';
  const arg = decodeURIComponent(routeArg || '');
  const isAdminRoute = route === 'admin';

  // Toggle admin theme on body (dedicated single admin sidebar)
  useEffect(() => {
    document.body.classList.toggle('admin-mode', isAdminRoute);
    return () => {
      document.body.classList.remove('admin-mode');
    };
  }, [isAdminRoute]);

  const sharedProps = {
    posts,
    users,
    stories,
    ecosystemItems,
    savedIds,
    followingIds,
    membershipIds,
    onRefresh: refreshData,
    onNavigate: navigate,
    onShareToChat: (item: InternalRefData) => setShareItem(item),
    onToggleSaveLocal: (postId: string, next: boolean) => {
      setSavedIds((prev) => {
        const copy = new Set(prev);
        if (next) copy.add(postId);
        else copy.delete(postId);
        return copy;
      });
    },
    onToggleFollowLocal: (uid: string, next: boolean) => {
      setFollowingIds((prev) => {
        const copy = new Set(prev);
        if (next) copy.add(uid);
        else copy.delete(uid);
        return copy;
      });
    },
    onToggleMembershipLocal: (itemId: string, next: boolean) => {
      setMembershipIds((prev) => {
        const copy = new Set(prev);
        if (next) copy.add(itemId);
        else copy.delete(itemId);
        return copy;
      });
    },
  };

  const renderMain = () => {
    if (isAdminRoute) {
      return (
        <AdminCenterView
          sectionSlug={arg || 'overview'}
          users={users}
          posts={posts}
          ecosystemItems={ecosystemItems}
          onRefresh={refreshData}
        />
      );
    }

    const isKnownRoute =
      PUBLIC_MENU.some((label) => label.toLowerCase() === route) ||
      route === 'create' ||
      route === 'studio' ||
      route === 'settings';
    if (isKnownRoute && !isPageEnabled(route)) {
      return (
        <div className="max-w-lg mx-auto nenowa-surface rounded-3xl p-10 text-center space-y-4">
          <h1 className="text-2xl font-bold">Page unavailable</h1>
          <p className="text-sm text-[var(--nenowa-dim)]">
            This section has been temporarily turned off by the platform administrator.
          </p>
          <div className="flex flex-wrap items-center justify-center gap-3 pt-1">
            <button
              type="button"
              onClick={() => navigate('#home')}
              className="nenowa-btn px-6 py-2.5 rounded-full text-sm"
            >
              Back to Home
            </button>
            {isAdmin && (
              <button
                type="button"
                onClick={() => navigate('#admin/pages-visibility')}
                className="px-5 py-2.5 rounded-full text-sm font-medium bg-white/10 hover:bg-white/15 border border-white/15"
              >
                Manage pages
              </button>
            )}
          </div>
        </div>
      );
    }

    switch (route) {
      case 'home':
        return <HomeView {...sharedProps} />;
      case 'explore':
        return <ExploreView {...sharedProps} queryText={arg} />;
      case 'discover':
        return (
          <div className="space-y-5">
            <h1 className="text-2xl font-bold">Discover creators</h1>
            <PeopleGrid
              users={users.filter((u) => !u.suspended)}
              followingIds={followingIds}
              onToggleFollowLocal={sharedProps.onToggleFollowLocal}
              onNavigate={navigate}
              onShareToChat={sharedProps.onShareToChat}
            />
          </div>
        );
      case 'watch': {
        const videoPosts = posts.filter((p) => p.type === 'video');
        return (
          <div className="space-y-5">
            <h1 className="text-2xl font-bold">Watch</h1>
            {videoPosts.length > 0 ? (
              <div className="columns-1 md:columns-2 gap-4">
                {videoPosts.map((p) => (
                  <PostCard key={p.id} post={p} isSaved={savedIds.has(p.id)} onChanged={refreshData} onShareToChat={sharedProps.onShareToChat} onToggleSaveLocal={sharedProps.onToggleSaveLocal} />
                ))}
              </div>
            ) : (
              <div className="nenowa-surface rounded-2xl p-8 text-sm text-[var(--nenowa-dim)]">No videos uploaded yet.</div>
            )}
          </div>
        );
      }
      case 'media':
        return (
          <div className="space-y-5">
            <h1 className="text-2xl font-bold">Media</h1>
            <div className="columns-1 md:columns-2 gap-4">
              {posts.filter((p) => p.type !== 'text').map((p) => (
                <PostCard key={p.id} post={p} isSaved={savedIds.has(p.id)} onChanged={refreshData} onShareToChat={sharedProps.onShareToChat} onToggleSaveLocal={sharedProps.onToggleSaveLocal} />
              ))}
            </div>
          </div>
        );
      case 'music': {
        const musicPosts = posts.filter((p) => p.type === 'music');
        return (
          <div className="space-y-5">
            <h1 className="text-2xl font-bold">Music</h1>
            {musicPosts.length > 0 ? (
              <div className="columns-1 md:columns-2 gap-4">
                {musicPosts.map((p) => (
                  <PostCard key={p.id} post={p} isSaved={savedIds.has(p.id)} onChanged={refreshData} onShareToChat={sharedProps.onShareToChat} onToggleSaveLocal={sharedProps.onToggleSaveLocal} />
                ))}
              </div>
            ) : (
              <div className="nenowa-surface rounded-2xl p-8 text-sm text-[var(--nenowa-dim)]">No music tracks uploaded yet.</div>
            )}
          </div>
        );
      }
      case 'live':
        return (
          <LiveView
            onStartLiveRoom={(roomName, mode, title) => {
              if (!profile) return;
              setActiveCall({
                roomName,
                conversationId: '',
                mode,
                title,
                participantName: profile.displayName || profile.username || 'Member',
              });
            }}
          />
        );
      case 'communities':
        return <EcosystemView category="communities" title="Communities" actionLabel="Join" items={ecosystemItems} membershipIds={membershipIds} users={users} onNavigate={navigate} onToggleMembershipLocal={sharedProps.onToggleMembershipLocal} onRefresh={refreshData} onShareToChat={sharedProps.onShareToChat} />;
      case 'opportunities':
        return <EcosystemView category="opportunities" title="Opportunities" actionLabel="Shortlist" items={ecosystemItems} membershipIds={membershipIds} onToggleMembershipLocal={sharedProps.onToggleMembershipLocal} onRefresh={refreshData} onShareToChat={sharedProps.onShareToChat} />;
      case 'learning':
        return <EcosystemView category="learning" title="Learning" actionLabel="Enroll" items={ecosystemItems} membershipIds={membershipIds} onToggleMembershipLocal={sharedProps.onToggleMembershipLocal} onRefresh={refreshData} onShareToChat={sharedProps.onShareToChat} />;
      case 'events':
        return <EcosystemView category="events" title="Events" actionLabel="RSVP" items={ecosystemItems} membershipIds={membershipIds} onToggleMembershipLocal={sharedProps.onToggleMembershipLocal} onRefresh={refreshData} onShareToChat={sharedProps.onShareToChat} />;
      case 'marketplace':
        return <EcosystemView category="marketplace" title="Marketplace" actionLabel="Order" items={ecosystemItems} membershipIds={membershipIds} onToggleMembershipLocal={sharedProps.onToggleMembershipLocal} onRefresh={refreshData} onShareToChat={sharedProps.onShareToChat} />;
      case 'saved': {
        const savedPosts = posts.filter((p) => savedIds.has(p.id));
        return (
          <div className="space-y-5">
            <h1 className="text-2xl font-bold">Saved</h1>
            {savedPosts.length > 0 ? (
              <div className="columns-1 md:columns-2 gap-4">
                {savedPosts.map((p) => (
                  <PostCard key={p.id} post={p} isSaved onChanged={refreshData} onShareToChat={sharedProps.onShareToChat} onToggleSaveLocal={sharedProps.onToggleSaveLocal} />
                ))}
              </div>
            ) : (
              <div className="nenowa-surface rounded-2xl p-8 text-sm text-[var(--nenowa-dim)]">No saved posts yet.</div>
            )}
          </div>
        );
      }
      case 'create':
        return (
          <CreateView
            musicTracks={posts.filter((p) => p.type === 'music' && Boolean(p.mediaUrl))}
            onCreated={() => {
              refreshData();
              navigate('#home');
            }}
          />
        );
      case 'messages':
        return (
          <MessagingView
            initialConversationId={arg}
            users={users}
            onNavigate={navigate}
            onStartCall={(session) => setActiveCall(session)}
          />
        );
      case 'notifications':
        return <NotificationsView onNavigate={navigate} />;
      case 'wallet':
        return <WalletView />;
      case 'studio':
        return <CreatorStudioView posts={posts} onNavigate={navigate} onRefresh={refreshData} />;
      case 'profile':
      case 'login':
        return <ProfileView {...sharedProps} />;
      case 'settings':
        return <SettingsView />;
      default:
        return <HomeView {...sharedProps} />;
    }
  };

  return (
    <div className="min-h-screen bg-[var(--nenowa-bg)] text-[var(--nenowa-text)] flex flex-col">
      {/* Top Header */}
      <header className="sticky top-0 z-30 h-16 px-4 md:px-6 border-b border-[var(--nenowa-line)] bg-[var(--nenowa-bg)]/95 backdrop-blur-md flex items-center gap-4">
        <button
          type="button"
          aria-label="Toggle menu"
          onClick={() => setSidebarOpen((v) => !v)}
          className="lg:hidden p-2 rounded-lg hover:bg-white/10"
        >
          {sidebarOpen ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
        </button>

        <button
          type="button"
          onClick={() => navigate('#home')}
          className="font-display font-extrabold text-xl tracking-tight flex items-center whitespace-nowrap shrink-0 lg:w-48"
        >
          <span className="text-[#b45cff] text-2xl leading-none mr-0.5">N</span>
          <span>ENOWA</span>
        </button>

        {!isAdminRoute ? (
          <form
            onSubmit={(e) => {
              e.preventDefault();
              navigate(`#explore/${encodeURIComponent(searchInput.trim())}`);
            }}
            className="hidden sm:flex flex-1 max-w-xl relative"
          >
            <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              placeholder="Search NENOWA"
              aria-label="Search NENOWA"
              className="w-full rounded-full bg-[var(--nenowa-card)] border border-[var(--nenowa-line)] pl-10 pr-4 py-2 text-sm"
            />
          </form>
        ) : (
          <div className="flex-1 text-sm font-semibold text-[#95a7c8] truncate">
            Admin Control Center
          </div>
        )}

        <div className="ml-auto flex items-center gap-2 shrink-0">
          {!isAdminRoute && (
            <>
              {isPageEnabled('create') && (
                <button
                  type="button"
                  onClick={() => navigate('#create')}
                  className="hidden md:flex items-center gap-1 nenowa-btn px-4 py-2 rounded-full text-xs whitespace-nowrap"
                >
                  <Plus className="w-3.5 h-3.5" /> Create
                </button>
              )}
              {isPageEnabled('messages') && (
                <button
                  type="button"
                  aria-label="Messages"
                  onClick={() => navigate('#messages')}
                  className="p-2 rounded-full hover:bg-white/10"
                >
                  <Mail className="w-5 h-5" />
                </button>
              )}
              {isPageEnabled('notifications') && (
                <button
                  type="button"
                  aria-label="Notifications"
                  onClick={() => navigate('#notifications')}
                  className="relative p-2 rounded-full hover:bg-white/10"
                >
                  <Bell className="w-5 h-5" />
                  {unreadNotifications > 0 && (
                    <span className="absolute top-1 right-1 min-w-[16px] h-4 px-1 rounded-full bg-[#d61fd0] text-[10px] font-bold flex items-center justify-center tabular-nums">
                      {unreadNotifications}
                    </span>
                  )}
                </button>
              )}
            </>
          )}
          {profile ? (
            <button
              type="button"
              onClick={() => navigate('#profile')}
              className="rounded-full focus-visible:ring-2 focus-visible:ring-[#e879f9]"
              aria-label="Profile"
            >
              <Avatar name={profile.displayName} src={profile.photoURL} size="sm" />
            </button>
          ) : (
            <button
              type="button"
              onClick={signInWithGoogle}
              className="nenowa-btn px-4 py-2 rounded-full text-xs whitespace-nowrap"
            >
              Sign in
            </button>
          )}
          {!isAdminRoute && (
            <button
              type="button"
              aria-label="Toggle updates, announcements, and trending"
              title="Updates, announcements & trending"
              onClick={toggleUpdatesPanel}
              className={`relative p-2 rounded-lg transition-colors ${
                updatesOpen ? 'bg-white/12 text-white' : 'hover:bg-white/10 text-[var(--nenowa-dim)] hover:text-white'
              }`}
            >
              {updatesOpen ? (
                <PanelRightClose className="w-5 h-5" />
              ) : (
                <PanelRightOpen className="w-5 h-5" />
              )}
              {!updatesOpen && hasAnnouncement && (
                <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-[#d61fd0]" />
              )}
            </button>
          )}
        </div>
      </header>

      {/* Main Workspace: Left Navigation Sidebar + Main Content + Toggleable Right Updates Panel */}
      <div className="flex flex-1 min-h-0">
        {sidebarOpen && (
          <div
            className="fixed inset-0 z-30 bg-black/60 lg:hidden"
            onClick={() => setSidebarOpen(false)}
          />
        )}

        <LeftSidebar
          isAdminRoute={isAdminRoute}
          adminSections={ADMIN_SECTIONS}
          adminActiveSlug={arg || 'overview'}
          toSlug={toSlug}
          publicMenu={PUBLIC_MENU}
          activeRoute={route}
          isPageEnabled={isPageEnabled}
          sidebarOpen={sidebarOpen}
          onNavigate={navigate}
          unreadNotifications={unreadNotifications}
        />

        <main className="flex-1 min-w-0 px-3 sm:px-4 md:px-6 lg:px-7 py-4 sm:py-6 pb-28 lg:pb-12 max-w-[1440px] mx-auto">
          {renderMain()}
        </main>

        {!isAdminRoute && (
          <RightUpdatesDrawer
            open={updatesOpen}
            onClose={() => {
              setUpdatesOpen(false);
              try {
                localStorage.setItem('nenowa_updates_open', '0');
              } catch {
                // Ignore storage quota errors
              }
            }}
            onNavigate={navigate}
            posts={posts}
            stories={stories}
            onlineCount={onlineUserIds.size}
            isPageEnabled={isPageEnabled}
            onPlayTrack={(track) => setPlayingTrack(track)}
          />
        )}
      </div>

      {/* Mobile Bottom Navigation */}
      {!isAdminRoute && (
        <nav className="lg:hidden fixed bottom-0 left-0 right-0 z-30 h-15 bg-[var(--nenowa-card)]/95 backdrop-blur-md border-t border-[var(--nenowa-line)] flex items-stretch justify-around">
          {[
            { id: 'home', label: 'Home', icon: Home },
            { id: 'watch', label: 'Watch', icon: PlaySquare },
            { id: 'create', label: 'Create', icon: Plus },
            { id: 'messages', label: 'Chat', icon: Mail },
            { id: 'profile', label: 'Me', icon: User },
          ]
            .filter((item) => isPageEnabled(item.id))
            .map((item) => {
              const Icon = item.icon;
              const active = route === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(`#${item.id}`)}
                  className={`flex-1 flex flex-col items-center justify-center gap-0.5 text-[10px] font-medium ${
                    active ? 'text-[#e879f9]' : 'text-[var(--nenowa-dim)]'
                  }`}
                >
                  <Icon className="w-5 h-5" />
                  <span>{item.label}</span>
                </button>
              );
            })}
        </nav>
      )}

      {/* Persistent Audio Player Bar */}
      {playingTrack && (
        <footer className="fixed bottom-15 lg:bottom-0 left-0 right-0 z-40 px-4 py-2.5 bg-[#121022] border-t border-[var(--nenowa-line)] flex items-center gap-4">
          <Compass className="w-5 h-5 text-[#e879f9] shrink-0 hidden sm:block" />
          <div className="min-w-0 shrink-0 max-w-[200px]">
            <div className="text-xs font-semibold truncate">{playingTrack.title}</div>
            <div className="text-[11px] text-[var(--nenowa-dim)] truncate">{playingTrack.artist}</div>
          </div>
          <audio src={safeHref(playingTrack.url)} controls autoPlay className="flex-1 h-8 min-w-0" />
          <button
            type="button"
            onClick={() => setPlayingTrack(null)}
            aria-label="Close player"
            className="p-1.5 rounded-full hover:bg-white/10"
          >
            <X className="w-4 h-4" />
          </button>
        </footer>
      )}

      {/* Share-to-Chat Internal Reference Modal */}
      <ShareToChatModal item={shareItem} onClose={() => setShareItem(null)} />

      {/* Incoming LiveKit Call Banner */}
      <IncomingCallBanner
        call={incomingCall}
        onDecline={(call) => {
          realtimeClient.sendCallSignal({
            type: 'call:decline',
            roomName: call.roomName,
            conversationId: call.conversationId,
            mode: call.mode,
            title: call.title,
            targetUserIds: [call.fromUserId],
          });
          setIncomingCall(null);
        }}
        onAccept={(call) => {
          if (!profile) return;
          realtimeClient.sendCallSignal({
            type: 'call:accept',
            roomName: call.roomName,
            conversationId: call.conversationId,
            mode: call.mode,
            title: call.title,
            targetUserIds: [call.fromUserId],
          });
          setIncomingCall(null);
          setActiveCall({
            roomName: call.roomName,
            conversationId: call.conversationId,
            mode: call.mode,
            title: call.title || call.fromName,
            photoURL: call.fromPhoto,
            targetUserIds: [call.fromUserId],
            participantName: profile.displayName || profile.username || 'Member',
          });
        }}
      />

      {/* Active LiveKit Voice / Video Call Modal */}
      <CallModal session={activeCall} onClose={() => setActiveCall(null)} />

      {/* Toast Notification */}
      {toastMessage && (
        <div
          role="status"
          className="fixed right-4 bottom-20 lg:bottom-6 z-50 nenowa-gradient text-white text-xs font-semibold px-4 py-2.5 rounded-xl shadow-xl"
        >
          {toastMessage}
        </div>
      )}
    </div>
  );
}

export default function App() {
  return (
    <ErrorBoundary>
      <AppProvider>
        <NenowaShell />
      </AppProvider>
    </ErrorBoundary>
  );
}
