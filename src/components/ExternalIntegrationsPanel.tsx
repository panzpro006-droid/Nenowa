import { useEffect, useState } from 'react';
import { BookOpen, CheckCircle2, Cloud, ExternalLink, Radio, ShieldCheck, Wallet } from 'lucide-react';
import { safeHref } from '../lib/assets';

export interface IntegrationInfo {
  id: string;
  name: string;
  category: string;
  configured: boolean;
  url: string;
  docsUrl: string;
  envVars: string[];
  purpose: string;
}

const FALLBACK_INTEGRATIONS: IntegrationInfo[] = [
  {
    id: 'cloudinary',
    name: 'Cloudinary Media Cloud',
    category: 'Storage & CDN',
    configured: false,
    url: 'https://console.cloudinary.com/pm',
    docsUrl: 'https://cloudinary.com/documentation',
    envVars: ['CLOUDINARY_CLOUD_NAME', 'CLOUDINARY_API_KEY', 'CLOUDINARY_API_SECRET'],
    purpose: 'Primary image storage, automatic f_auto/q_auto optimization, thumbnails, and video delivery',
  },
  {
    id: 'backblaze_b2',
    name: 'Backblaze B2 Storage',
    category: 'Storage & CDN',
    configured: false,
    url: 'https://secure.backblaze.com/b2_buckets.htm',
    docsUrl: 'https://www.backblaze.com/docs/cloud-storage-s3-compatible-api',
    envVars: ['BACKBLAZE_B2_KEY_ID', 'BACKBLAZE_B2_APPLICATION_KEY', 'BACKBLAZE_B2_BUCKET', 'BACKBLAZE_B2_ENDPOINT'],
    purpose: 'Private storage slot for large original videos, music libraries, voice notes, and documents',
  },
  {
    id: 'mux',
    name: 'Mux Video',
    category: 'Live Stream & Video',
    configured: false,
    url: 'https://dashboard.mux.com',
    docsUrl: 'https://docs.mux.com',
    envVars: ['MUX_TOKEN_ID', 'MUX_TOKEN_SECRET'],
    purpose: 'Optional dedicated adaptive bitrate video streaming provider',
  },
  {
    id: 'livekit',
    name: 'LiveKit',
    category: 'Live Stream & Calling',
    configured: false,
    url: 'https://cloud.livekit.io',
    docsUrl: 'https://docs.livekit.io',
    envVars: ['LIVEKIT_URL', 'LIVEKIT_API_KEY', 'LIVEKIT_API_SECRET'],
    purpose: 'Real-time voice calls, video calls, and interactive stage rooms',
  },
  {
    id: 'cloudflare_stream',
    name: 'Cloudflare Stream',
    category: 'Live Stream & Video',
    configured: false,
    url: 'https://dash.cloudflare.com/?to=/:account/stream',
    docsUrl: 'https://developers.cloudflare.com/stream/',
    envVars: ['CLOUDFLARE_STREAM_ACCOUNT_ID', 'CLOUDFLARE_STREAM_API_TOKEN'],
    purpose: 'Low-latency live broadcasting, adaptive HLS playback, and VOD transcoding',
  },
  {
    id: 'cloudflare_r2',
    name: 'Cloudflare R2 Storage',
    category: 'Storage & CDN',
    configured: false,
    url: 'https://dash.cloudflare.com/?to=/:account/r2',
    docsUrl: 'https://developers.cloudflare.com/r2/',
    envVars: [
      'CLOUDFLARE_R2_ACCOUNT_ID',
      'CLOUDFLARE_R2_BUCKET',
      'CLOUDFLARE_R2_PUBLIC_URL',
      'CLOUDFLARE_R2_ACCESS_KEY_ID',
      'CLOUDFLARE_R2_SECRET_ACCESS_KEY',
    ],
    purpose: 'Zero-egress object storage for videos, music tracks, images, and chat attachments',
  },
  {
    id: 'firebase_console',
    name: 'Firebase Firestore & Auth',
    category: 'Database & Auth',
    configured: true,
    url: 'https://console.firebase.google.com/project/gen-lang-client-0141057803/overview',
    docsUrl: 'https://firebase.google.com/docs/firestore',
    envVars: [],
    purpose: 'Unified accounts, social feeds, messaging records, notifications, and audit logs',
  },
  {
    id: 'stripe',
    name: 'Stripe',
    category: 'Payments',
    configured: false,
    url: 'https://dashboard.stripe.com',
    docsUrl: 'https://docs.stripe.com',
    envVars: ['STRIPE_SECRET_KEY'],
    purpose: 'Card payments, creator subscriptions, and international marketplace checkout',
  },
  {
    id: 'mobile_money',
    name: 'Mobile Money / Flutterwave',
    category: 'Payments',
    configured: false,
    url: 'https://dashboard.flutterwave.com',
    docsUrl: 'https://developer.flutterwave.com/docs',
    envVars: ['MOBILE_MONEY_API_KEY'],
    purpose: 'UGX Mobile Money collections, creator tips, and verified payouts',
  },
];

function getIcon(id: string) {
  if (id === 'livekit' || id === 'cloudflare_stream' || id === 'mux') return Radio;
  if (id === 'cloudflare_r2' || id === 'cloudinary' || id === 'backblaze_b2') return Cloud;
  if (id === 'firebase_console') return ShieldCheck;
  return Wallet;
}

export function ExternalIntegrationsPanel({
  filterIds,
  showEnvNames = true,
}: {
  filterIds?: string[];
  showEnvNames?: boolean;
}) {
  const [items, setItems] = useState<IntegrationInfo[]>(FALLBACK_INTEGRATIONS);

  useEffect(() => {
    let active = true;
    fetch('/api/integrations/status')
      .then((res) => (res.ok ? res.json() : null))
      .then((data) => {
        if (active && Array.isArray(data?.integrations)) {
          setItems(data.integrations);
        }
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const visible = filterIds ? items.filter((i) => filterIds.includes(i.id)) : items;

  return (
    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
      {visible.map((item) => {
        const Icon = getIcon(item.id);
        return (
          <div key={item.id} className="nenowa-surface rounded-2xl p-5 flex flex-col gap-3">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3 min-w-0">
                <div className="w-10 h-10 rounded-xl bg-white/5 border border-[var(--nenowa-line)] flex items-center justify-center shrink-0">
                  <Icon className="w-5 h-5 text-[#e879f9]" />
                </div>
                <div className="min-w-0">
                  <h3 className="text-sm font-semibold truncate">{item.name}</h3>
                  <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
                    <span>{item.category}</span>
                    <span aria-hidden="true">·</span>
                    <span className={item.configured ? 'text-emerald-400' : 'text-amber-300'}>
                      {item.configured ? 'Connected' : 'Setup required'}
                    </span>
                  </div>
                </div>
              </div>
              {item.configured && <CheckCircle2 className="w-4 h-4 text-emerald-400 shrink-0" />}
            </div>

            <p className="text-xs text-[var(--nenowa-dim)] leading-relaxed">{item.purpose}</p>

            {showEnvNames && item.envVars.length > 0 && (
              <div className="text-[11px] font-mono text-[var(--nenowa-dim)] bg-black/25 border border-[var(--nenowa-line)] rounded-xl px-3 py-2 break-words">
                Env: {item.envVars.join(', ')}
              </div>
            )}

            <div className="mt-auto pt-2 flex flex-wrap items-center gap-2">
              <a
                href={safeHref(item.url)}
                target="_blank"
                rel="noopener noreferrer"
                className="nenowa-btn px-4 py-2 rounded-full text-xs flex items-center gap-1.5 whitespace-nowrap"
              >
                Open dashboard <ExternalLink className="w-3.5 h-3.5" />
              </a>
              <a
                href={safeHref(item.docsUrl)}
                target="_blank"
                rel="noopener noreferrer"
                className="px-4 py-2 rounded-full text-xs bg-white/5 hover:bg-white/10 border border-[var(--nenowa-line)] flex items-center gap-1.5 whitespace-nowrap"
              >
                <BookOpen className="w-3.5 h-3.5" /> Docs
              </a>
            </div>
          </div>
        );
      })}
    </div>
  );
}
