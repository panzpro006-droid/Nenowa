import { useState } from 'react';

interface AvatarProps {
  name: string;
  src?: string;
  size?: 'xs' | 'sm' | 'md' | 'lg' | 'xl';
  online?: boolean;
}

const SIZE_CLS = {
  xs: 'w-7 h-7 text-[11px]',
  sm: 'w-9 h-9 text-xs',
  md: 'w-10 h-10 text-sm',
  lg: 'w-12 h-12 text-base',
  xl: 'w-20 h-20 text-2xl',
};

export function Avatar({ name, src, size = 'md', online }: AvatarProps) {
  const [failed, setFailed] = useState(false);
  const initials = (name || 'N')
    .split(/\s+/)
    .slice(0, 2)
    .map((p) => p[0]?.toUpperCase() || '')
    .join('');

  return (
    <div className={`relative shrink-0 ${SIZE_CLS[size]}`}>
      {src && !failed ? (
        <img
          src={src}
          alt={name}
          referrerPolicy="no-referrer"
          onError={() => setFailed(true)}
          className="w-full h-full rounded-full object-cover border border-[var(--nenowa-line)]"
        />
      ) : (
        <div
          aria-label={name}
          className="w-full h-full rounded-full flex items-center justify-center font-display font-bold text-white border border-white/10"
          style={{ background: 'linear-gradient(135deg,#d61fd0 0%,#7b22f5 55%,#3522ee 100%)' }}
        >
          {initials || 'N'}
        </div>
      )}
      {online && (
        <span
          title="Online"
          className="absolute bottom-0 right-0 w-2.5 h-2.5 rounded-full bg-emerald-400 ring-2 ring-[var(--nenowa-card)]"
        />
      )}
    </div>
  );
}
