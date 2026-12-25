import {
  ArrowLeft,
  Bell,
  Bookmark,
  Briefcase,
  Calendar,
  Compass,
  GraduationCap,
  Home,
  Image as ImageIcon,
  Mail,
  Music,
  PlaySquare,
  Radio,
  ShoppingBag,
  User,
  Users,
  Wallet,
} from 'lucide-react';

export interface LeftSidebarProps {
  isAdminRoute: boolean;
  adminSections: readonly string[];
  adminActiveSlug: string;
  toSlug: (label: string) => string;
  publicMenu: readonly string[];
  activeRoute: string;
  isPageEnabled: (pageId: string) => boolean;
  sidebarOpen: boolean;
  onNavigate: (hash: string) => void;
  unreadNotifications: number;
}

const MENU_ICON: Record<string, React.ComponentType<{ className?: string }>> = {
  home: Home,
  explore: Compass,
  watch: PlaySquare,
  media: ImageIcon,
  music: Music,
  live: Radio,
  discover: Users,
  communities: Users,
  opportunities: Briefcase,
  learning: GraduationCap,
  events: Calendar,
  marketplace: ShoppingBag,
  messages: Mail,
  notifications: Bell,
  saved: Bookmark,
  wallet: Wallet,
  profile: User,
};

export function LeftSidebar({
  isAdminRoute,
  adminSections,
  adminActiveSlug,
  toSlug,
  publicMenu,
  activeRoute,
  isPageEnabled,
  sidebarOpen,
  onNavigate,
  unreadNotifications,
}: LeftSidebarProps) {
  return (
    <aside
      className={`fixed lg:sticky top-16 left-0 z-40 w-56 h-[calc(100vh-4rem)] overflow-y-auto px-3 py-4 border-r border-[var(--nenowa-line)] bg-[var(--nenowa-bg)] transition-transform lg:translate-x-0 shrink-0 ${
        sidebarOpen ? 'translate-x-0' : '-translate-x-full'
      }`}
    >
      <nav className="space-y-0.5" aria-label={isAdminRoute ? 'Admin navigation' : 'Primary navigation'}>
        {isAdminRoute ? (
          <>
            <button
              type="button"
              onClick={() => onNavigate('#home')}
              className="w-full flex items-center gap-2 px-3 py-2 rounded-xl text-xs font-semibold text-[#95a7c8] hover:bg-white/5 hover:text-white mb-2"
            >
              <ArrowLeft className="w-3.5 h-3.5" /> Back to site
            </button>
            {adminSections.map((label) => {
              const s = toSlug(label);
              const active = adminActiveSlug === s;
              return (
                <button
                  key={s}
                  type="button"
                  onClick={() => onNavigate(`#admin/${s}`)}
                  className={`w-full text-left px-3 py-2 rounded-xl text-xs font-medium transition-colors truncate ${
                    active ? 'bg-[#2f5fe0] text-white' : 'text-[var(--nenowa-dim)] hover:bg-white/5 hover:text-white'
                  }`}
                >
                  {label}
                </button>
              );
            })}
          </>
        ) : (
          publicMenu
            .filter((label) => isPageEnabled(label.toLowerCase()))
            .map((label) => {
              const target = label.toLowerCase();
              const active = activeRoute === target;
              const Icon = MENU_ICON[target] || Compass;
              const showBadge = target === 'notifications' && unreadNotifications > 0;
              return (
                <button
                  key={target}
                  type="button"
                  onClick={() => onNavigate(`#${target}`)}
                  className={`w-full flex items-center gap-3 px-3 py-2 rounded-xl text-sm font-medium transition-colors ${
                    active
                      ? 'nenowa-gradient text-white shadow-sm'
                      : 'text-[var(--nenowa-dim)] hover:bg-white/[0.06] hover:text-white'
                  }`}
                >
                  <Icon className="w-[18px] h-[18px] shrink-0" />
                  <span className="truncate flex-1 text-left">{label}</span>
                  {showBadge && (
                    <span className="min-w-[18px] h-[18px] px-1 rounded-full bg-[#d61fd0] text-white text-[10px] font-bold flex items-center justify-center tabular-nums">
                      {unreadNotifications > 99 ? '99+' : unreadNotifications}
                    </span>
                  )}
                </button>
              );
            })
        )}
      </nav>
    </aside>
  );
}
