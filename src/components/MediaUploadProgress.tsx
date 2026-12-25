import { AlertCircle, CheckCircle2, RotateCcw } from 'lucide-react';

interface MediaUploadProgressProps {
  label?: string;
  progress: number;
  error?: string;
  active: boolean;
  onRetry?: () => void;
}

export function MediaUploadProgress({
  label = 'Uploading media',
  progress,
  error,
  active,
  onRetry,
}: MediaUploadProgressProps) {
  if (!active && !error && progress === 0) return null;

  if (error) {
    return (
      <div className="rounded-xl px-3.5 py-2.5 bg-rose-500/15 border border-rose-500/35 flex items-center justify-between gap-3 text-xs text-rose-100">
        <div className="flex items-center gap-2 min-w-0">
          <AlertCircle className="w-4 h-4 text-rose-300 shrink-0" />
          <span className="truncate">{error}</span>
        </div>
        {onRetry && (
          <button
            type="button"
            onClick={onRetry}
            className="px-3 py-1 rounded-full bg-rose-500/25 hover:bg-rose-500/40 font-semibold flex items-center gap-1 shrink-0"
          >
            <RotateCcw className="w-3 h-3" /> Retry
          </button>
        )}
      </div>
    );
  }

  return (
    <div className="rounded-xl px-3.5 py-2.5 bg-black/30 border border-[var(--nenowa-line)] space-y-1.5">
      <div className="flex items-center justify-between text-[11px]">
        <span className="flex items-center gap-1.5 text-[var(--nenowa-dim)] truncate">
          {progress >= 100 && <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400 shrink-0" />}
          {label}
        </span>
        <span className="font-mono tabular-nums text-white">{Math.min(100, Math.round(progress))}%</span>
      </div>
      <div className="h-1.5 w-full rounded-full bg-white/10 overflow-hidden">
        <div
          className="h-full nenowa-gradient transition-all duration-150"
          style={{ width: `${Math.min(100, Math.max(2, progress))}%` }}
        />
      </div>
    </div>
  );
}
