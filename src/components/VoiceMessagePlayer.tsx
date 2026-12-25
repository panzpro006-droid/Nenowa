import { useEffect, useRef, useState } from 'react';
import { Pause, Play } from 'lucide-react';
import { formatDuration } from '../lib/assets';

interface VoiceMessagePlayerProps {
  src: string;
  duration?: number;
  mine?: boolean;
  onEnded?: () => void;
}

const BARS = [28, 45, 72, 54, 88, 60, 38, 76, 92, 65, 42, 80, 56, 48, 70, 34, 62, 78, 50, 40];

export function VoiceMessagePlayer({ src, duration = 0, mine, onEnded }: VoiceMessagePlayerProps) {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const [playing, setPlaying] = useState(false);
  const [progress, setProgress] = useState(0);
  const [currentTime, setCurrentTime] = useState(0);
  const [total, setTotal] = useState(duration);
  const [speed, setSpeed] = useState<1 | 1.5 | 2>(1);

  useEffect(() => {
    const a = audioRef.current;
    if (!a) return;
    a.playbackRate = speed;
  }, [speed]);

  const togglePlay = () => {
    const a = audioRef.current;
    if (!a) return;
    if (playing) {
      a.pause();
    } else {
      a.play().catch(() => {});
    }
  };

  const cycleSpeed = () => {
    setSpeed((s) => (s === 1 ? 1.5 : s === 1.5 ? 2 : 1));
  };

  return (
    <div className="flex items-center gap-2.5 min-w-[210px] max-w-[270px] py-0.5">
      <audio
        ref={audioRef}
        src={src}
        preload="metadata"
        onPlay={() => setPlaying(true)}
        onPause={() => setPlaying(false)}
        onLoadedMetadata={(e) => {
          const d = e.currentTarget.duration;
          if (Number.isFinite(d) && d > 0) setTotal(d);
        }}
        onTimeUpdate={(e) => {
          const a = e.currentTarget;
          setCurrentTime(a.currentTime);
          if (a.duration > 0) setProgress(a.currentTime / a.duration);
        }}
        onEnded={() => {
          setPlaying(false);
          setProgress(0);
          setCurrentTime(0);
          onEnded?.();
        }}
      />
      <button
        type="button"
        onClick={togglePlay}
        aria-label={playing ? 'Pause voice message' : 'Play voice message'}
        className={`w-9 h-9 rounded-full flex items-center justify-center shrink-0 transition-transform active:scale-95 ${
          mine ? 'bg-white text-[#3522ee]' : 'nenowa-gradient text-white'
        }`}
      >
        {playing ? <Pause className="w-4 h-4 fill-current" /> : <Play className="w-4 h-4 fill-current ml-0.5" />}
      </button>

      <div className="flex-1 min-w-0 space-y-1">
        <div
          className="flex items-center gap-[2px] h-7 cursor-pointer"
          onClick={(e) => {
            const a = audioRef.current;
            if (!a || !a.duration) return;
            const rect = e.currentTarget.getBoundingClientRect();
            const pct = Math.min(1, Math.max(0, (e.clientX - rect.left) / rect.width));
            a.currentTime = pct * a.duration;
          }}
        >
          {BARS.map((h, i) => {
            const active = i / BARS.length <= progress;
            return (
              <span
                key={i}
                className="flex-1 rounded-full transition-colors"
                style={{
                  height: `${Math.max(20, h)}%`,
                  backgroundColor: active
                    ? mine
                      ? '#ffffff'
                      : '#e879f9'
                    : mine
                      ? 'rgba(255,255,255,0.35)'
                      : 'rgba(162,157,192,0.4)',
                }}
              />
            );
          })}
        </div>
        <div className="flex items-center justify-between text-[10px] font-mono opacity-80 tabular-nums">
          <span>{formatDuration(playing ? currentTime : total)}</span>
          <button type="button" onClick={cycleSpeed} className="hover:underline">
            {speed}x
          </button>
        </div>
      </div>
    </div>
  );
}
