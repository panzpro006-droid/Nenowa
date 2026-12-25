import { useEffect, useState } from 'react';
import { Activity, Bell, CheckCircle2, RefreshCw, Save, Send, ShieldCheck } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getFriendlyError, testConnection } from '../lib/firebase';
import type { AuditLogRecord, EcosystemItem, OrderRecord, Post, ReportRecord, UserProfile } from '../lib/types';
import {
  savePlatformSettingsBatch,
  sendAdminBroadcastNotifications,
  updateOrderStatus,
} from '../services/nenowaService';

export type ControlSectionSlug =
  | 'live-streams'
  | 'payments'
  | 'wallet'
  | 'withdrawals'
  | 'subscriptions'
  | 'monetization'
  | 'advertisements'
  | 'notifications'
  | 'ai-management'
  | 'security'
  | 'system-health';

interface ControlFieldBase {
  key: string;
  label: string;
  description?: string;
}

interface ToggleField extends ControlFieldBase {
  type: 'toggle';
  defaultValue: 'on' | 'off';
}

interface NumberField extends ControlFieldBase {
  type: 'number';
  defaultValue: string;
  min?: number;
  max?: number;
  suffix?: string;
}

interface SelectField extends ControlFieldBase {
  type: 'select';
  defaultValue: string;
  options: { label: string; value: string }[];
}

interface TextField extends ControlFieldBase {
  type: 'text' | 'textarea';
  defaultValue: string;
  placeholder?: string;
  maxLength?: number;
}

type ControlField = ToggleField | NumberField | SelectField | TextField;

interface ControlSchema {
  title: string;
  description: string;
  fields: ControlField[];
}

const SECTION_SCHEMAS: Record<ControlSectionSlug, ControlSchema> = {
  'live-streams': {
    title: 'Live Broadcast Controls',
    description: 'Control who can go live, stream limits, chat rules, and replay behavior across the platform.',
    fields: [
      { key: 'live_enabled', type: 'toggle', label: 'Enable live streaming', description: 'Turn live broadcasting on or off globally.', defaultValue: 'on' },
      { key: 'live_require_verified', type: 'toggle', label: 'Verified accounts only', description: 'Require verified status before a creator can start a stream.', defaultValue: 'off' },
      { key: 'live_allow_guests', type: 'toggle', label: 'Allow guest viewing', description: 'Let signed-out visitors watch public streams.', defaultValue: 'on' },
      { key: 'live_chat_enabled', type: 'toggle', label: 'Enable live chat', description: 'Allow viewers to send live messages during broadcasts.', defaultValue: 'on' },
      { key: 'live_replays_enabled', type: 'toggle', label: 'Save stream replays', description: 'Allow creators to keep ended broadcasts on their profiles.', defaultValue: 'on' },
      { key: 'live_max_concurrent', type: 'number', label: 'Max concurrent live streams', defaultValue: '25', min: 1, max: 1000 },
      { key: 'live_max_duration_min', type: 'number', label: 'Max stream duration', defaultValue: '180', min: 10, max: 720, suffix: 'min' },
      { key: 'live_guidelines', type: 'textarea', label: 'Broadcast guidelines notice', defaultValue: '', placeholder: 'Optional reminder displayed before creators go live', maxLength: 320 },
    ],
  },
  payments: {
    title: 'Payment System Controls',
    description: 'Manage global checkout availability, accepted payment methods, fees, and transaction limits.',
    fields: [
      { key: 'payments_enabled', type: 'toggle', label: 'Enable payments', description: 'Allow checkout and order payments across NENOWA.', defaultValue: 'on' },
      { key: 'payments_method_card', type: 'toggle', label: 'Allow card payments', defaultValue: 'on' },
      { key: 'payments_method_momo', type: 'toggle', label: 'Allow mobile money payments', defaultValue: 'on' },
      { key: 'payments_method_bank', type: 'toggle', label: 'Allow bank transfers', defaultValue: 'off' },
      { key: 'payments_method_wallet', type: 'toggle', label: 'Allow wallet balance payments', defaultValue: 'on' },
      {
        key: 'payments_currency',
        type: 'select',
        label: 'Default platform currency',
        defaultValue: 'UGX',
        options: [
          { label: 'UGX — Ugandan Shilling', value: 'UGX' },
          { label: 'KES — Kenyan Shilling', value: 'KES' },
          { label: 'TZS — Tanzanian Shilling', value: 'TZS' },
          { label: 'NGN — Nigerian Naira', value: 'NGN' },
          { label: 'USD — US Dollar', value: 'USD' },
          { label: 'EUR — Euro', value: 'EUR' },
        ],
      },
      { key: 'payments_fee_pct', type: 'number', label: 'Platform transaction fee', defaultValue: '2.5', min: 0, max: 50, suffix: '%' },
      { key: 'payments_tax_pct', type: 'number', label: 'Tax / VAT rate', defaultValue: '0', min: 0, max: 50, suffix: '%' },
      { key: 'payments_min_amount', type: 'number', label: 'Minimum transaction amount', defaultValue: '1000', min: 0 },
      { key: 'payments_max_amount', type: 'number', label: 'Maximum transaction amount', defaultValue: '10000000', min: 1000 },
    ],
  },
  wallet: {
    title: 'Wallet Controls',
    description: 'Configure user wallet features, peer transfers, top-up availability, and balance limits.',
    fields: [
      { key: 'wallet_enabled', type: 'toggle', label: 'Enable user wallets', description: 'Turn wallet features on or off for all accounts.', defaultValue: 'on' },
      { key: 'wallet_topups_enabled', type: 'toggle', label: 'Allow wallet top-ups', defaultValue: 'on' },
      { key: 'wallet_transfers_enabled', type: 'toggle', label: 'Allow peer-to-peer transfers', description: 'Let users send funds to other members.', defaultValue: 'on' },
      { key: 'wallet_require_verified_transfers', type: 'toggle', label: 'Require verification for transfers', defaultValue: 'off' },
      { key: 'wallet_daily_limit', type: 'number', label: 'Daily transfer limit', defaultValue: '2000000', min: 0 },
      { key: 'wallet_min_reserve', type: 'number', label: 'Minimum balance reserve', defaultValue: '0', min: 0 },
      { key: 'wallet_notice', type: 'text', label: 'Wallet status banner message', defaultValue: '', placeholder: 'Optional maintenance or policy note shown in Wallet', maxLength: 200 },
    ],
  },
  withdrawals: {
    title: 'Withdrawal & Payout Controls',
    description: 'Control creator withdrawal requests, review policy, fees, thresholds, and payout schedules.',
    fields: [
      { key: 'withdrawals_enabled', type: 'toggle', label: 'Enable withdrawals', description: 'Allow creators to submit new payout requests.', defaultValue: 'on' },
      { key: 'withdrawals_require_verified', type: 'toggle', label: 'Require verified account', description: 'Only verified creators can request withdrawals.', defaultValue: 'on' },
      {
        key: 'withdrawals_review_mode',
        type: 'select',
        label: 'Approval workflow',
        defaultValue: 'manual',
        options: [
          { label: 'Manual admin approval required', value: 'manual' },
          { label: 'Auto-approve verified creators below threshold', value: 'auto_verified' },
          { label: 'Paused (queue requests only)', value: 'paused' },
        ],
      },
      {
        key: 'withdrawals_schedule',
        type: 'select',
        label: 'Payout schedule',
        defaultValue: 'weekly',
        options: [
          { label: 'Daily', value: 'daily' },
          { label: 'Weekly', value: 'weekly' },
          { label: 'Bi-weekly', value: 'biweekly' },
          { label: 'Monthly', value: 'monthly' },
        ],
      },
      { key: 'withdrawals_min_amount', type: 'number', label: 'Minimum withdrawal amount', defaultValue: '50000', min: 0 },
      { key: 'withdrawals_max_amount', type: 'number', label: 'Maximum single withdrawal', defaultValue: '5000000', min: 0 },
      { key: 'withdrawals_fee_pct', type: 'number', label: 'Withdrawal fee', defaultValue: '1.5', min: 0, max: 30, suffix: '%' },
      { key: 'withdrawals_turnaround_days', type: 'number', label: 'Expected processing time', defaultValue: '3', min: 0, max: 30, suffix: 'days' },
    ],
  },
  subscriptions: {
    title: 'Subscription Controls',
    description: 'Manage creator membership tiers, free trials, revenue share, and renewal rules.',
    fields: [
      { key: 'subs_enabled', type: 'toggle', label: 'Enable subscriptions', description: 'Allow users to subscribe to creators and platform tiers.', defaultValue: 'on' },
      { key: 'subs_trials_enabled', type: 'toggle', label: 'Allow free trial period', defaultValue: 'on' },
      { key: 'subs_annual_enabled', type: 'toggle', label: 'Offer annual billing discount', defaultValue: 'on' },
      { key: 'subs_trial_days', type: 'number', label: 'Free trial duration', defaultValue: '7', min: 1, max: 90, suffix: 'days' },
      { key: 'subs_annual_discount_pct', type: 'number', label: 'Annual discount rate', defaultValue: '15', min: 0, max: 70, suffix: '%' },
      { key: 'subs_basic_price', type: 'number', label: 'Default monthly tier price (UGX)', defaultValue: '15000', min: 0 },
      { key: 'subs_vip_price', type: 'number', label: 'VIP supporter tier price (UGX)', defaultValue: '45000', min: 0 },
      { key: 'subs_platform_share_pct', type: 'number', label: 'Platform revenue share', defaultValue: '10', min: 0, max: 80, suffix: '%' },
      { key: 'subs_grace_days', type: 'number', label: 'Payment retry grace period', defaultValue: '3', min: 0, max: 30, suffix: 'days' },
    ],
  },
  monetization: {
    title: 'Monetization Controls',
    description: 'Configure creator earning channels, eligibility thresholds, and revenue split defaults.',
    fields: [
      { key: 'monetization_enabled', type: 'toggle', label: 'Enable creator monetization', description: 'Master switch for all earning features.', defaultValue: 'on' },
      { key: 'monetization_tips_enabled', type: 'toggle', label: 'Allow tips & gifts', defaultValue: 'on' },
      { key: 'monetization_paid_posts', type: 'toggle', label: 'Allow paid / exclusive posts', defaultValue: 'on' },
      { key: 'monetization_marketplace_commissions', type: 'toggle', label: 'Charge marketplace commission', defaultValue: 'on' },
      { key: 'monetization_verified_only', type: 'toggle', label: 'Verified creators only', description: 'Require account verification before unlocking earnings.', defaultValue: 'off' },
      { key: 'monetization_min_followers', type: 'number', label: 'Minimum followers to qualify', defaultValue: '100', min: 0 },
      { key: 'monetization_creator_split_pct', type: 'number', label: 'Creator revenue share', defaultValue: '85', min: 0, max: 100, suffix: '%' },
      { key: 'monetization_marketplace_fee_pct', type: 'number', label: 'Marketplace commission rate', defaultValue: '5', min: 0, max: 50, suffix: '%' },
    ],
  },
  advertisements: {
    title: 'Advertisement Controls',
    description: 'Control ad placements, feed frequency, advertiser submissions, and campaign approval rules.',
    fields: [
      { key: 'ads_enabled', type: 'toggle', label: 'Enable advertisements', description: 'Master switch for sponsored content across the app.', defaultValue: 'off' },
      { key: 'ads_feed_enabled', type: 'toggle', label: 'Allow sponsored feed posts', defaultValue: 'on' },
      { key: 'ads_banners_enabled', type: 'toggle', label: 'Allow banner placements', defaultValue: 'on' },
      { key: 'ads_video_preroll', type: 'toggle', label: 'Allow video pre-roll ads', defaultValue: 'off' },
      { key: 'ads_self_serve', type: 'toggle', label: 'Allow self-serve ad submissions', defaultValue: 'off' },
      { key: 'ads_require_approval', type: 'toggle', label: 'Require admin approval before live', defaultValue: 'on' },
      { key: 'ads_feed_frequency', type: 'number', label: 'Sponsored post interval', defaultValue: '8', min: 2, max: 50, suffix: 'posts' },
      { key: 'ads_max_slots', type: 'number', label: 'Max active campaign slots', defaultValue: '12', min: 1, max: 200 },
      { key: 'ads_promo_label', type: 'text', label: 'Sponsored label text', defaultValue: 'Sponsored', placeholder: 'Sponsored', maxLength: 40 },
    ],
  },
  notifications: {
    title: 'Notification Delivery Controls',
    description: 'Manage platform alert channels, quiet hours, and send announcements directly to users.',
    fields: [
      { key: 'notif_enabled', type: 'toggle', label: 'Enable notifications globally', defaultValue: 'on' },
      { key: 'notif_messages_enabled', type: 'toggle', label: 'Message alerts', defaultValue: 'on' },
      { key: 'notif_social_enabled', type: 'toggle', label: 'Likes, comments & follow alerts', defaultValue: 'on' },
      { key: 'notif_marketing_enabled', type: 'toggle', label: 'Allow promo & broadcast alerts', defaultValue: 'on' },
      { key: 'notif_quiet_hours', type: 'toggle', label: 'Respect quiet hours (22:00–07:00)', defaultValue: 'off' },
      {
        key: 'notif_digest_mode',
        type: 'select',
        label: 'Default digest frequency',
        defaultValue: 'instant',
        options: [
          { label: 'Instant delivery', value: 'instant' },
          { label: 'Hourly summary', value: 'hourly' },
          { label: 'Daily summary', value: 'daily' },
        ],
      },
    ],
  },
  'ai-management': {
    title: 'AI Feature Controls',
    description: 'Turn AI-assisted features on or off, set safety strictness, quotas, and content guidelines.',
    fields: [
      { key: 'ai_enabled', type: 'toggle', label: 'Enable AI features', description: 'Master switch for all AI assistance tools.', defaultValue: 'on' },
      { key: 'ai_caption_assist', type: 'toggle', label: 'Caption writing assistant', defaultValue: 'on' },
      { key: 'ai_hashtag_assist', type: 'toggle', label: 'Hashtag suggestions', defaultValue: 'on' },
      { key: 'ai_moderation_screening', type: 'toggle', label: 'Automated safety screening', defaultValue: 'on' },
      { key: 'ai_translation_enabled', type: 'toggle', label: 'Post & message translation', defaultValue: 'off' },
      {
        key: 'ai_safety_level',
        type: 'select',
        label: 'Safety filter strictness',
        defaultValue: 'standard',
        options: [
          { label: 'Relaxed', value: 'relaxed' },
          { label: 'Standard', value: 'standard' },
          { label: 'Strict', value: 'strict' },
        ],
      },
      { key: 'ai_daily_quota', type: 'number', label: 'Daily requests per user', defaultValue: '20', min: 1, max: 1000 },
      { key: 'ai_budget_alert_usd', type: 'number', label: 'Monthly budget alert', defaultValue: '100', min: 5, suffix: 'USD' },
      { key: 'ai_guidelines', type: 'textarea', label: 'Assistant behavior guidelines', defaultValue: '', placeholder: 'Tone, language, and safety boundaries', maxLength: 500 },
    ],
  },
  security: {
    title: 'Security Policy Controls',
    description: 'Enforce verification requirements, registration rules, rate limits, and automated safety thresholds.',
    fields: [
      { key: 'sec_require_verified_email', type: 'toggle', label: 'Require verified email to post & message', defaultValue: 'on' },
      { key: 'sec_allow_signups', type: 'toggle', label: 'Allow new account registrations', defaultValue: 'on' },
      { key: 'sec_strict_link_scan', type: 'toggle', label: 'Strict link preview validation', defaultValue: 'on' },
      { key: 'sec_auto_hide_reported', type: 'toggle', label: 'Auto-flag heavily reported posts', defaultValue: 'on' },
      { key: 'sec_report_threshold', type: 'number', label: 'Reports needed to auto-flag', defaultValue: '5', min: 1, max: 100 },
      { key: 'sec_posts_per_hour', type: 'number', label: 'Post rate limit per user', defaultValue: '20', min: 1, max: 200, suffix: '/hr' },
      { key: 'sec_session_timeout_hrs', type: 'number', label: 'Session timeout warning', defaultValue: '24', min: 1, max: 720, suffix: 'hrs' },
      { key: 'sec_blocked_notice', type: 'text', label: 'Suspended account notice', defaultValue: 'Your account is currently suspended pending review.', maxLength: 200 },
    ],
  },
  'system-health': {
    title: 'System Controls & Operations',
    description: 'Run live connectivity checks, inspect real dataset counts, and manage maintenance mode.',
    fields: [
      { key: 'maintenance_mode', type: 'toggle', label: 'Maintenance mode', description: 'Put the platform into maintenance notice mode.', defaultValue: 'off' },
      { key: 'sys_readonly_mode', type: 'toggle', label: 'Read-only mode', description: 'Temporarily pause new posts and edits during upgrades.', defaultValue: 'off' },
      { key: 'announcement', type: 'text', label: 'Global announcement banner', defaultValue: '', placeholder: 'Optional notice shown across the top of Home', maxLength: 240 },
      { key: 'sys_maintenance_msg', type: 'textarea', label: 'Maintenance message', defaultValue: 'NENOWA is undergoing scheduled maintenance. Please check back shortly.', maxLength: 300 },
    ],
  },
};

export function isControlSectionSlug(slug: string): slug is ControlSectionSlug {
  return slug in SECTION_SCHEMAS;
}

interface AdminControlsPanelProps {
  sectionSlug: ControlSectionSlug;
  settings: Record<string, string>;
  users: UserProfile[];
  posts: Post[];
  ecosystemItems: EcosystemItem[];
  reports: ReportRecord[];
  orders: OrderRecord[];
  auditLogs: AuditLogRecord[];
  onReload: () => void;
}

export function AdminControlsPanel({
  sectionSlug,
  settings,
  users,
  posts,
  ecosystemItems,
  reports,
  orders,
  auditLogs,
  onReload,
}: AdminControlsPanelProps) {
  const { profile, showToast } = useApp();
  const schema = SECTION_SCHEMAS[sectionSlug];

  const [values, setValues] = useState<Record<string, string>>({});
  const [dirty, setDirty] = useState(false);
  const [saving, setSaving] = useState(false);

  // Notification broadcast composer state
  const [notifTarget, setNotifTarget] = useState<'all' | string>('all');
  const [notifTitle, setNotifTitle] = useState('');
  const [notifBody, setNotifBody] = useState('');
  const [notifHref, setNotifHref] = useState('#home');
  const [sendingNotif, setSendingNotif] = useState(false);

  // Live health diagnostics state
  const [checkingHealth, setCheckingHealth] = useState(false);
  const [firestoreOk, setFirestoreOk] = useState<boolean | null>(null);
  const [apiHealth, setApiHealth] = useState<{ ok: boolean; latencyMs: number; provider: string } | null>(null);

  // Orders filter for withdrawals/payments
  const [orderFilter, setOrderFilter] = useState<'all' | OrderRecord['status']>('all');

  useEffect(() => {
    const initial: Record<string, string> = {};
    for (const f of schema.fields) {
      const saved = settings[f.key];
      initial[f.key] = saved !== undefined && saved !== '' ? saved : f.defaultValue;
    }
    setValues(initial);
    setDirty(false);
  }, [sectionSlug, settings, schema]);

  const runHealthCheck = async () => {
    setCheckingHealth(true);
    try {
      const [dbRes, apiRes] = await Promise.all([
        testConnection(),
        (async () => {
          const started = performance.now();
          try {
            const resp = await fetch('/api/media/config');
            const latencyMs = Math.round(performance.now() - started);
            if (!resp.ok) return { ok: false, latencyMs, provider: 'unreachable' };
            const data = (await resp.json()) as { activeProvider?: string };
            return { ok: true, latencyMs, provider: data.activeProvider || 'local' };
          } catch {
            return { ok: false, latencyMs: Math.round(performance.now() - started), provider: 'error' };
          }
        })(),
      ]);
      setFirestoreOk(dbRes);
      setApiHealth(apiRes);
    } finally {
      setCheckingHealth(false);
    }
  };

  useEffect(() => {
    if (sectionSlug === 'system-health') {
      runHealthCheck();
    }
  }, [sectionSlug]);

  const updateField = (key: string, val: string) => {
    setValues((prev) => ({ ...prev, [key]: val }));
    setDirty(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile) return;
    setSaving(true);
    try {
      await savePlatformSettingsBatch(
        values,
        profile,
        `Updated ${schema.title}`,
        sectionSlug,
      );
      setDirty(false);
      showToast(`${schema.title} saved`);
      onReload();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSaving(false);
    }
  };

  const handleOrderStatusChange = async (orderId: string, status: OrderRecord['status']) => {
    if (!profile) return;
    try {
      await updateOrderStatus(orderId, status, profile);
      showToast(`Order marked ${status.replace('_', ' ')}`);
      onReload();
    } catch (err) {
      showToast(getFriendlyError(err));
    }
  };

  const handleSendBroadcast = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile || !notifTitle.trim() || !notifBody.trim()) return;
    const recipientIds =
      notifTarget === 'all'
        ? users.filter((u) => !u.suspended).map((u) => u.uid)
        : [notifTarget];
    if (recipientIds.length === 0) {
      showToast('No active recipients found.');
      return;
    }
    setSendingNotif(true);
    try {
      const sent = await sendAdminBroadcastNotifications(
        profile,
        recipientIds,
        notifTitle,
        notifBody,
        notifHref,
      );
      setNotifTitle('');
      setNotifBody('');
      showToast(`Sent to ${sent} ${sent === 1 ? 'user' : 'users'}`);
      onReload();
    } catch (err) {
      showToast(getFriendlyError(err));
    } finally {
      setSendingNotif(false);
    }
  };

  const filteredOrders = orders.filter((o) => orderFilter === 'all' || o.status === orderFilter);
  const creatorCount = users.filter((u) => ['creator', 'artist', 'business', 'employer'].includes(u.role)).length;
  const adminCount = users.filter((u) => u.role === 'admin' || u.role === 'super_admin').length;
  const verifiedCount = users.filter((u) => u.verified).length;
  const suspendedCount = users.filter((u) => u.suspended).length;
  const pendingReportsCount = reports.filter((r) => r.status === 'pending').length;

  return (
    <div className="space-y-6">
      {/* Section-specific live summary KPIs */}
      {sectionSlug === 'security' && (
        <div className="space-y-4">
          <div className="nenowa-surface rounded-2xl p-5 flex items-center gap-3 text-xs text-[var(--nenowa-dim)]">
            <ShieldCheck className="w-5 h-5 text-[#528bff] shrink-0" />
            <div>
              Primary administrator account:{' '}
              <span className="text-white font-mono">panzpro006@gmail.com</span> (verified email and Firestore security rules required).
            </div>
          </div>
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
            <div className="nenowa-surface rounded-2xl p-4">
              <div className="text-xs text-[var(--nenowa-dim)]">Admins</div>
              <div className="text-2xl font-bold font-mono tabular-nums mt-1">{adminCount}</div>
            </div>
            <div className="nenowa-surface rounded-2xl p-4">
              <div className="text-xs text-[var(--nenowa-dim)]">Verified users</div>
              <div className="text-2xl font-bold font-mono tabular-nums mt-1 text-emerald-400">{verifiedCount}</div>
            </div>
            <div className="nenowa-surface rounded-2xl p-4">
              <div className="text-xs text-[var(--nenowa-dim)]">Suspended accounts</div>
              <div className="text-2xl font-bold font-mono tabular-nums mt-1 text-rose-400">{suspendedCount}</div>
            </div>
            <div className="nenowa-surface rounded-2xl p-4">
              <div className="text-xs text-[var(--nenowa-dim)]">Pending reports</div>
              <div className="text-2xl font-bold font-mono tabular-nums mt-1 text-amber-400">{pendingReportsCount}</div>
            </div>
          </div>
        </div>
      )}

      {sectionSlug === 'system-health' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
            <div className="nenowa-surface rounded-2xl p-5 space-y-1">
              <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
                <Activity className="w-3.5 h-3.5" /> Database connection
              </div>
              <div className={`text-lg font-bold ${firestoreOk === false ? 'text-rose-400' : firestoreOk ? 'text-emerald-400' : 'text-white'}`}>
                {firestoreOk === null ? 'Checking...' : firestoreOk ? 'Healthy' : 'Error'}
              </div>
            </div>
            <div className="nenowa-surface rounded-2xl p-5 space-y-1">
              <div className="text-xs text-[var(--nenowa-dim)]">Backend API</div>
              <div className={`text-lg font-bold ${apiHealth?.ok ? 'text-emerald-400' : apiHealth ? 'text-rose-400' : 'text-white'}`}>
                {!apiHealth ? 'Checking...' : apiHealth.ok ? `OK · ${apiHealth.latencyMs}ms` : 'Unavailable'}
              </div>
            </div>
            <div className="nenowa-surface rounded-2xl p-5 space-y-1">
              <div className="text-xs text-[var(--nenowa-dim)]">Active media engine</div>
              <div className="text-lg font-bold capitalize">{apiHealth?.provider || '—'}</div>
            </div>
          </div>

          <div className="nenowa-surface rounded-2xl p-5 flex flex-wrap items-center justify-between gap-4">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-x-8 gap-y-2 text-xs">
              <div><span className="text-[var(--nenowa-dim)]">Users:</span> <b className="font-mono tabular-nums">{users.length}</b></div>
              <div><span className="text-[var(--nenowa-dim)]">Posts:</span> <b className="font-mono tabular-nums">{posts.length}</b></div>
              <div><span className="text-[var(--nenowa-dim)]">Listings:</span> <b className="font-mono tabular-nums">{ecosystemItems.length}</b></div>
              <div><span className="text-[var(--nenowa-dim)]">Audit logs:</span> <b className="font-mono tabular-nums">{auditLogs.length}</b></div>
            </div>
            <button
              type="button"
              onClick={runHealthCheck}
              disabled={checkingHealth}
              className="px-4 py-2 rounded-full text-xs font-semibold bg-white/10 hover:bg-white/15 flex items-center gap-1.5 disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${checkingHealth ? 'animate-spin' : ''}`} />
              Re-check status
            </button>
          </div>
        </div>
      )}

      {(sectionSlug === 'live-streams' || sectionSlug === 'monetization' || sectionSlug === 'subscriptions') && (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
          <div className="nenowa-surface rounded-2xl p-4">
            <div className="text-xs text-[var(--nenowa-dim)]">Total users</div>
            <div className="text-2xl font-bold font-mono tabular-nums mt-1">{users.length}</div>
          </div>
          <div className="nenowa-surface rounded-2xl p-4">
            <div className="text-xs text-[var(--nenowa-dim)]">Eligible creators</div>
            <div className="text-2xl font-bold font-mono tabular-nums mt-1">{creatorCount}</div>
          </div>
          <div className="nenowa-surface rounded-2xl p-4">
            <div className="text-xs text-[var(--nenowa-dim)]">Verified accounts</div>
            <div className="text-2xl font-bold font-mono tabular-nums mt-1">{verifiedCount}</div>
          </div>
          <div className="nenowa-surface rounded-2xl p-4">
            <div className="text-xs text-[var(--nenowa-dim)]">Active listings</div>
            <div className="text-2xl font-bold font-mono tabular-nums mt-1">{ecosystemItems.length}</div>
          </div>
        </div>
      )}

      {/* Control Settings Form */}
      <form onSubmit={handleSave} className="nenowa-surface rounded-2xl p-6 space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--nenowa-line)]/70 pb-4">
          <div>
            <h2 className="font-semibold text-base">{schema.title}</h2>
            <p className="text-xs text-[var(--nenowa-dim)] mt-0.5">{schema.description}</p>
          </div>
          {dirty && (
            <span className="text-xs font-medium text-amber-300">Unsaved changes</span>
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {schema.fields.map((field) => {
            const val = values[field.key] ?? field.defaultValue;

            if (field.type === 'toggle') {
              const checked = val === 'on';
              return (
                <div
                  key={field.key}
                  className="md:col-span-2 flex items-center justify-between gap-4 py-2 border-b border-[var(--nenowa-line)]/40 last:border-b-0"
                >
                  <div className="min-w-0">
                    <div className="text-sm font-medium">{field.label}</div>
                    {field.description && (
                      <div className="text-xs text-[var(--nenowa-dim)]">{field.description}</div>
                    )}
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={checked}
                    aria-label={field.label}
                    onClick={() => updateField(field.key, checked ? 'off' : 'on')}
                    className={`relative w-11 h-6 rounded-full shrink-0 transition-colors ${
                      checked ? 'bg-emerald-500 hover:bg-emerald-400' : 'bg-white/15 hover:bg-white/25'
                    }`}
                  >
                    <span
                      className={`block w-5 h-5 rounded-full bg-white shadow transform transition-transform absolute top-0.5 left-0.5 ${
                        checked ? 'translate-x-5' : 'translate-x-0'
                      }`}
                    />
                  </button>
                </div>
              );
            }

            if (field.type === 'select') {
              return (
                <label key={field.key} className="block space-y-1.5 text-sm">
                  <span className="font-medium text-xs text-[var(--nenowa-dim)]">{field.label}</span>
                  <select
                    value={val}
                    onChange={(e) => updateField(field.key, e.target.value)}
                    className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
                  >
                    {field.options.map((opt) => (
                      <option key={opt.value} value={opt.value}>{opt.label}</option>
                    ))}
                  </select>
                </label>
              );
            }

            if (field.type === 'number') {
              return (
                <label key={field.key} className="block space-y-1.5 text-sm">
                  <span className="font-medium text-xs text-[var(--nenowa-dim)]">
                    {field.label}
                    {field.suffix ? ` (${field.suffix})` : ''}
                  </span>
                  <input
                    type="number"
                    step="any"
                    min={field.min}
                    max={field.max}
                    value={val}
                    onChange={(e) => updateField(field.key, e.target.value)}
                    className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm font-mono tabular-nums"
                  />
                </label>
              );
            }

            if (field.type === 'textarea') {
              return (
                <label key={field.key} className="md:col-span-2 block space-y-1.5 text-sm">
                  <span className="font-medium text-xs text-[var(--nenowa-dim)]">{field.label}</span>
                  <textarea
                    rows={3}
                    maxLength={field.maxLength}
                    value={val}
                    placeholder={field.placeholder}
                    onChange={(e) => updateField(field.key, e.target.value)}
                    className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
                  />
                </label>
              );
            }

            return (
              <label key={field.key} className="md:col-span-2 block space-y-1.5 text-sm">
                <span className="font-medium text-xs text-[var(--nenowa-dim)]">{field.label}</span>
                <input
                  value={val}
                  maxLength={field.maxLength}
                  placeholder={field.placeholder}
                  onChange={(e) => updateField(field.key, e.target.value)}
                  className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
                />
              </label>
            );
          })}
        </div>

        <div className="pt-2 flex flex-wrap items-center gap-3">
          <button
            type="submit"
            disabled={saving}
            className="nenowa-btn px-6 py-2.5 rounded-full text-sm flex items-center gap-2 disabled:opacity-50"
          >
            <Save className="w-4 h-4" />
            {saving ? 'Saving...' : 'Save controls'}
          </button>
          {!dirty && (
            <span className="inline-flex items-center gap-1 text-xs text-emerald-400">
              <CheckCircle2 className="w-3.5 h-3.5" /> Synced to database
            </span>
          )}
        </div>
      </form>

      {/* Orders & Payout Queue for Payments / Withdrawals */}
      {(sectionSlug === 'payments' || sectionSlug === 'withdrawals') && (
        <section className="nenowa-surface rounded-2xl p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="font-semibold text-sm">
                {sectionSlug === 'withdrawals' ? 'Order & Payout Review Queue' : 'Orders & Payment Status'}
              </h3>
              <p className="text-xs text-[var(--nenowa-dim)]">
                Review and update live Firestore order records directly.
              </p>
            </div>
            <select
              value={orderFilter}
              onChange={(e) => setOrderFilter(e.target.value as 'all' | OrderRecord['status'])}
              className="rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3 py-1.5 text-xs"
            >
              <option value="all">All statuses ({orders.length})</option>
              <option value="pending_provider">Pending</option>
              <option value="paid">Paid</option>
              <option value="fulfilled">Fulfilled</option>
              <option value="cancelled">Cancelled</option>
            </select>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="text-xs text-[var(--nenowa-dim)] border-b border-[var(--nenowa-line)]">
                <tr>
                  <th className="py-2.5 pr-3 font-medium">Order</th>
                  <th className="py-2.5 pr-3 font-medium">Item</th>
                  <th className="py-2.5 pr-3 font-medium text-right">Amount</th>
                  <th className="py-2.5 font-medium text-right">Status control</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--nenowa-line)]/50">
                {filteredOrders.map((o) => (
                  <tr key={o.id}>
                    <td className="py-2.5 pr-3 font-mono text-xs">{o.id}</td>
                    <td className="py-2.5 pr-3 text-xs">{o.itemTitle}</td>
                    <td className="py-2.5 pr-3 text-right font-mono text-xs tabular-nums">
                      UGX {o.amountUGX.toLocaleString()}
                    </td>
                    <td className="py-2.5 text-right">
                      <select
                        value={o.status}
                        onChange={(e) =>
                          handleOrderStatusChange(o.id, e.target.value as OrderRecord['status'])
                        }
                        className="rounded-lg bg-black/30 border border-[var(--nenowa-line)] px-2 py-1 text-xs"
                      >
                        <option value="pending_provider">Pending</option>
                        <option value="paid">Paid</option>
                        <option value="fulfilled">Fulfilled</option>
                        <option value="cancelled">Cancelled</option>
                      </select>
                    </td>
                  </tr>
                ))}
                {filteredOrders.length === 0 && (
                  <tr>
                    <td colSpan={4} className="py-8 text-center text-xs text-[var(--nenowa-dim)]">
                      No matching orders found.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* Broadcast Sender for Notifications */}
      {sectionSlug === 'notifications' && (
        <form onSubmit={handleSendBroadcast} className="nenowa-surface rounded-2xl p-6 space-y-4">
          <div className="flex items-center gap-2">
            <Bell className="w-4 h-4 text-[#528bff]" />
            <h3 className="font-semibold text-base">Send Notification Broadcast</h3>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <label className="block space-y-1.5 text-sm">
              <span className="text-xs text-[var(--nenowa-dim)]">Recipients</span>
              <select
                value={notifTarget}
                onChange={(e) => setNotifTarget(e.target.value)}
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
              >
                <option value="all">All active users ({users.filter((u) => !u.suspended).length})</option>
                {users.map((u) => (
                  <option key={u.uid} value={u.uid}>
                    {u.displayName} (@{u.username})
                  </option>
                ))}
              </select>
            </label>
            <label className="block space-y-1.5 text-sm">
              <span className="text-xs text-[var(--nenowa-dim)]">Destination route</span>
              <input
                value={notifHref}
                onChange={(e) => setNotifHref(e.target.value)}
                placeholder="#home"
                className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm font-mono"
              />
            </label>
          </div>
          <input
            required
            maxLength={120}
            value={notifTitle}
            onChange={(e) => setNotifTitle(e.target.value)}
            placeholder="Notification title"
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
          />
          <textarea
            required
            rows={2}
            maxLength={300}
            value={notifBody}
            onChange={(e) => setNotifBody(e.target.value)}
            placeholder="Notification message body"
            className="w-full rounded-xl bg-black/30 border border-[var(--nenowa-line)] px-3.5 py-2.5 text-sm"
          />
          <button
            type="submit"
            disabled={sendingNotif}
            className="nenowa-btn px-6 py-2.5 rounded-full text-sm flex items-center gap-2 disabled:opacity-50"
          >
            <Send className="w-4 h-4" />
            {sendingNotif ? 'Sending...' : 'Send notification'}
          </button>
        </form>
      )}
    </div>
  );
}
