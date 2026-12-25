import { useEffect, useRef, useState } from 'react';
import {
  Disc3,
  Loader2,
  Music,
  Pause,
  Play,
  Search,
  Sparkles,
  Upload,
  X,
} from 'lucide-react';
import { safeHref } from '../lib/assets';
import type { Post } from '../lib/types';

export interface OnlineSound {
  id: string;
  title: string;
  artist: string;
  album?: string;
  artworkUrl?: string;
  previewUrl: string;
  durationMs?: number;
  genre?: string;
  source: 'itunes' | 'deezer' | 'app' | 'upload';
}

export interface AttachedSound {
  url: string;
  title: string;
  artist?: string;
  artworkUrl?: string;
  durationMs?: number;
  source: 'online' | 'app' | 'upload';
  file?: File;
}

export function formatSoundLabel(sound: AttachedSound): string {
  const baseTitle = (sound.title || '').trim();
  const baseArtist = (sound.artist || '').trim();
  if (!baseTitle) return baseArtist.slice(0, 120);
  if (!baseArtist || baseTitle.toLowerCase().includes(baseArtist.toLowerCase())) {
    return baseTitle.slice(0, 120);
  }
  return `${baseTitle} — ${baseArtist}`.slice(0, 120);
}

function formatDuration(ms?: number): string {
  if (!ms || !Number.isFinite(ms) || ms <= 0) return '0:30';
  const totalSec = Math.round(ms / 1000);
  const mins = Math.floor(totalSec / 60);
  const secs = totalSec % 60;
  return `${mins}:${secs.toString().padStart(2, '0')}`;
}

export function SoundDiscButton({
  sound,
  onClick,
  onRemove,
  compact = false,
}: {
  sound: AttachedSound | null;
  onClick: () => void;
  onRemove?: () => void;
  compact?: boolean;
}) {
  if (!sound) {
    return (
      <button
        type="button"
        onClick={onClick}
        className={`inline-flex items-center gap-2 rounded-full border border-white/15 bg-white/[0.07] hover:bg-white/[0.12] transition-colors text-white font-semibold ${
          compact ? 'px-3 py-1.5 text-xs' : 'px-4 py-2 text-xs sm:text-sm'
        }`}
      >
        <Disc3 className={`${compact ? 'w-3.5 h-3.5' : 'w-4 h-4'} text-[#e879f9] shrink-0`} />
        <span>Add sound</span>
      </button>
    );
  }

  return (
    <div
      className={`inline-flex items-center gap-2 rounded-full border border-[#d61fd0]/45 bg-[#d61fd0]/15 max-w-full ${
        compact ? 'pl-1.5 pr-2 py-1' : 'pl-2 pr-2.5 py-1.5'
      }`}
    >
      <button
        type="button"
        onClick={onClick}
        className="flex items-center gap-2 min-w-0 flex-1 text-left"
        title="Change sound"
      >
        <div className="relative w-6 h-6 rounded-full overflow-hidden shrink-0 bg-gradient-to-br from-[#d61fd0] to-[#3522ee] flex items-center justify-center ring-1 ring-white/25">
          {sound.artworkUrl ? (
            <img
              src={safeHref(sound.artworkUrl)}
              alt=""
              referrerPolicy="no-referrer"
              className="w-full h-full object-cover"
            />
          ) : (
            <Music className="w-3 h-3 text-white" />
          )}
        </div>
        <span className="text-xs font-semibold text-white truncate max-w-[200px] sm:max-w-[260px]">
          {formatSoundLabel(sound)}
        </span>
      </button>
      {onRemove && (
        <button
          type="button"
          onClick={onRemove}
          aria-label="Remove sound"
          className="p-0.5 rounded-full hover:bg-white/15 text-white/80 hover:text-white shrink-0"
        >
          <X className="w-3.5 h-3.5" />
        </button>
      )}
    </div>
  );
}

interface SoundPickerModalProps {
  open: boolean;
  onClose: () => void;
  onSelect: (sound: AttachedSound) => void;
  musicTracks?: Post[];
  currentUrl?: string;
}

const QUICK_MOODS = ['Afrobeats', 'Amapiano', 'Uganda', 'Hip-Hop', 'Gospel', 'Pop', 'Chill'];

export function SoundPickerModal({
  open,
  onClose,
  onSelect,
  musicTracks = [],
  currentUrl = '',
}: SoundPickerModalProps) {
  const [tab, setTab] = useState<'trending' | 'app' | 'upload'>('trending');
  const [query, setQuery] = useState('');
  const [sounds, setSounds] = useState<OnlineSound[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [retryNonce, setRetryNonce] = useState(0);
  const [previewId, setPreviewId] = useState<string | null>(null);
  const audioRef = useRef<HTMLAudioElement | null>(null);

  const stopPreview = () => {
    if (audioRef.current) {
      audioRef.current.pause();
      audioRef.current.removeAttribute('src');
      audioRef.current.load();
    }
    setPreviewId(null);
  };

  useEffect(() => {
    if (!open) {
      stopPreview();
      return;
    }
    return () => stopPreview();
  }, [open]);

  useEffect(() => {
    if (!open || tab !== 'trending') return;
    let cancelled = false;
    const trimmed = query.trim();
    const delay = trimmed ? 320 : 0;

    const timer = setTimeout(async () => {
      setLoading(true);
      setError('');
      try {
        const endpoint = trimmed
          ? `/api/sounds/search?q=${encodeURIComponent(trimmed)}&limit=24`
          : '/api/sounds/trending?limit=24';
        const res = await fetch(endpoint);
        const data = (await res.json().catch(() => ({}))) as {
          sounds?: OnlineSound[];
          error?: string;
        };
        if (cancelled) return;
        if (!res.ok) {
          setError(data.error || 'Could not load online sounds.');
          setSounds([]);
        } else {
          setSounds(Array.isArray(data.sounds) ? data.sounds : []);
        }
      } catch {
        if (!cancelled) {
          setError('Network error while loading online sounds.');
          setSounds([]);
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }, delay);

    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [open, tab, query, retryNonce]);

  if (!open) return null;

  const togglePreview = (id: string, url: string) => {
    const cleanUrl = safeHref(url);
    if (!cleanUrl) return;
    if (previewId === id) {
      stopPreview();
      return;
    }
    if (!audioRef.current) {
      audioRef.current = new Audio();
      audioRef.current.addEventListener('ended', () => setPreviewId(null));
      audioRef.current.addEventListener('error', () => setPreviewId(null));
    }
    audioRef.current.src = cleanUrl;
    audioRef.current
      .play()
      .then(() => setPreviewId(id))
      .catch(() => setPreviewId(null));
  };

  const handleUseOnline = (item: OnlineSound) => {
    stopPreview();
    onSelect({
      url: item.previewUrl,
      title: item.title,
      artist: item.artist,
      artworkUrl: item.artworkUrl,
      durationMs: item.durationMs,
      source: 'online',
    });
    onClose();
  };

  const handleUseAppTrack = (track: Post) => {
    if (!track.mediaUrl) return;
    stopPreview();
    onSelect({
      url: track.mediaUrl,
      title: track.mediaTitle || 'Untitled track',
      artist: track.authorName,
      source: 'app',
    });
    onClose();
  };

  const handleUploadFile = (file: File) => {
    stopPreview();
    const label = file.name.replace(/\.[^.]+$/, '').slice(0, 80);
    onSelect({
      url: '',
      title: label,
      source: 'upload',
      file,
    });
    onClose();
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-black/80 backdrop-blur-sm p-0 sm:p-4"
      onClick={() => {
        stopPreview();
        onClose();
      }}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full sm:max-w-lg max-h-[86vh] rounded-t-3xl sm:rounded-3xl nenowa-surface border border-[var(--nenowa-line)] flex flex-col overflow-hidden shadow-2xl"
      >
        {/* Header */}
        <div className="px-5 pt-4 pb-3 flex items-center justify-between gap-3 border-b border-[var(--nenowa-line)]">
          <div className="flex items-center gap-2">
            <div className="w-7 h-7 rounded-full nenowa-gradient flex items-center justify-center">
              <Disc3 className="w-4 h-4 text-white" />
            </div>
            <div>
              <h2 className="text-base font-bold leading-tight">Add sound</h2>
              <p className="text-[11px] text-[var(--nenowa-dim)]">
                Browse trending previews or upload your own audio
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => {
              stopPreview();
              onClose();
            }}
            aria-label="Close sound picker"
            className="p-2 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)] hover:text-white"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Search Input (when browsing online) */}
        {tab === 'trending' && (
          <div className="px-4 pt-3 space-y-2.5">
            <div className="relative">
              <Search className="w-4 h-4 text-[var(--nenowa-dim)] absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Search songs, artists, or sounds..."
                className="w-full rounded-full bg-black/35 border border-[var(--nenowa-line)] pl-10 pr-9 py-2.5 text-sm focus:outline-none focus:border-[#d61fd0]/60"
              />
              {query && (
                <button
                  type="button"
                  onClick={() => setQuery('')}
                  aria-label="Clear search"
                  className="absolute right-3 top-1/2 -translate-y-1/2 p-1 rounded-full hover:bg-white/10 text-[var(--nenowa-dim)]"
                >
                  <X className="w-3.5 h-3.5" />
                </button>
              )}
            </div>
            <div className="flex gap-1.5 overflow-x-auto pb-1">
              {QUICK_MOODS.map((mood) => {
                const active = query.trim().toLowerCase() === mood.toLowerCase();
                return (
                  <button
                    key={mood}
                    type="button"
                    onClick={() => setQuery(active ? '' : mood)}
                    className={`shrink-0 px-3 py-1 rounded-full text-[11px] font-semibold transition-colors ${
                      active
                        ? 'nenowa-gradient text-white'
                        : 'bg-white/[0.06] hover:bg-white/[0.12] text-[var(--nenowa-dim)] hover:text-white'
                    }`}
                  >
                    {mood}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        {/* Mode Tabs */}
        <div className="px-4 pt-3 pb-2 flex items-center gap-1 border-b border-[var(--nenowa-line)]">
          {(
            [
              { id: 'trending', label: 'Online', icon: Sparkles },
              { id: 'app', label: `NENOWA (${musicTracks.length})`, icon: Music },
              { id: 'upload', label: 'Upload', icon: Upload },
            ] as const
          ).map(({ id, label, icon: Icon }) => (
            <button
              key={id}
              type="button"
              onClick={() => {
                stopPreview();
                setTab(id);
              }}
              className={`flex-1 flex items-center justify-center gap-1.5 py-2 px-3 rounded-xl text-xs font-semibold transition-colors ${
                tab === id
                  ? 'bg-white/12 text-white'
                  : 'text-[var(--nenowa-dim)] hover:bg-white/[0.06] hover:text-white'
              }`}
            >
              <Icon className="w-3.5 h-3.5 shrink-0" />
              <span className="truncate">{label}</span>
            </button>
          ))}
        </div>

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-3 py-2.5 space-y-1.5 min-h-[260px]">
          {tab === 'trending' && (
            <>
              {loading ? (
                <div className="flex flex-col items-center justify-center py-14 gap-2 text-xs text-[var(--nenowa-dim)]">
                  <Loader2 className="w-5 h-5 animate-spin text-[#e879f9]" />
                  <span>{query.trim() ? 'Searching online sounds...' : 'Loading trending sounds...'}</span>
                </div>
              ) : error ? (
                <div className="p-6 text-center space-y-2 text-xs text-rose-300">
                  <p>{error}</p>
                  <button
                    type="button"
                    onClick={() => setRetryNonce((n) => n + 1)}
                    className="px-4 py-1.5 rounded-full bg-white/10 hover:bg-white/15 text-white"
                  >
                    Try again
                  </button>
                </div>
              ) : sounds.length === 0 ? (
                <div className="p-8 text-center text-xs text-[var(--nenowa-dim)]">
                  No online previews matched &ldquo;{query.trim()}&rdquo;. Try another artist or song title.
                </div>
              ) : (
                sounds.map((item) => {
                  const isPlaying = previewId === item.id;
                  const isSelected = Boolean(currentUrl && currentUrl === item.previewUrl);
                  return (
                    <div
                      key={item.id}
                      className={`flex items-center gap-3 p-2 rounded-2xl transition-colors ${
                        isSelected ? 'bg-[#d61fd0]/15 ring-1 ring-[#d61fd0]/40' : 'hover:bg-white/[0.06]'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => togglePreview(item.id, item.previewUrl)}
                        className="relative w-12 h-12 rounded-xl overflow-hidden shrink-0 bg-gradient-to-br from-[#2a1433] to-[#121218] flex items-center justify-center group"
                        aria-label={isPlaying ? `Pause ${item.title}` : `Preview ${item.title}`}
                      >
                        {item.artworkUrl ? (
                          <img
                            src={safeHref(item.artworkUrl)}
                            alt={item.title}
                            referrerPolicy="no-referrer"
                            className="w-full h-full object-cover"
                          />
                        ) : (
                          <Music className="w-5 h-5 text-white/80" />
                        )}
                        <div
                          className={`absolute inset-0 flex items-center justify-center bg-black/45 transition-opacity ${
                            isPlaying ? 'opacity-100' : 'opacity-0 group-hover:opacity-100'
                          }`}
                        >
                          {isPlaying ? (
                            <Pause className="w-4 h-4 text-white fill-white" />
                          ) : (
                            <Play className="w-4 h-4 text-white fill-white ml-0.5" />
                          )}
                        </div>
                      </button>

                      <button
                        type="button"
                        onClick={() => togglePreview(item.id, item.previewUrl)}
                        className="min-w-0 flex-1 text-left"
                      >
                        <div className="text-sm font-semibold text-white truncate">{item.title}</div>
                        <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                          {item.artist}
                          {item.genre ? ` · ${item.genre}` : ''}
                        </div>
                        <div className="text-[10px] text-white/50 tabular-nums mt-0.5">
                          {formatDuration(item.durationMs)} preview · {item.source === 'deezer' ? 'Deezer' : 'iTunes'}
                        </div>
                      </button>

                      <button
                        type="button"
                        onClick={() => handleUseOnline(item)}
                        className={`shrink-0 px-3.5 py-1.5 rounded-full text-xs font-semibold transition-colors ${
                          isSelected
                            ? 'bg-white text-black'
                            : 'nenowa-gradient text-white hover:opacity-90'
                        }`}
                      >
                        {isSelected ? 'Selected' : 'Use'}
                      </button>
                    </div>
                  );
                })
              )}
            </>
          )}

          {tab === 'app' && (
            <>
              {musicTracks.length === 0 ? (
                <div className="p-8 text-center text-xs text-[var(--nenowa-dim)]">
                  No original tracks uploaded on NENOWA yet. Pick an online sound or upload your own audio file.
                </div>
              ) : (
                musicTracks.map((track) => {
                  const isPlaying = previewId === track.id;
                  const isSelected = Boolean(currentUrl && currentUrl === track.mediaUrl);
                  return (
                    <div
                      key={track.id}
                      className={`flex items-center gap-3 p-2 rounded-2xl transition-colors ${
                        isSelected ? 'bg-[#d61fd0]/15 ring-1 ring-[#d61fd0]/40' : 'hover:bg-white/[0.06]'
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => togglePreview(track.id, track.mediaUrl || '')}
                        className="w-11 h-11 rounded-xl shrink-0 nenowa-gradient flex items-center justify-center"
                        aria-label={isPlaying ? 'Pause track' : 'Preview track'}
                      >
                        {isPlaying ? (
                          <Pause className="w-4 h-4 text-white fill-white" />
                        ) : (
                          <Play className="w-4 h-4 text-white fill-white ml-0.5" />
                        )}
                      </button>
                      <div className="min-w-0 flex-1">
                        <div className="text-sm font-semibold text-white truncate">
                          {track.mediaTitle || 'Untitled track'}
                        </div>
                        <div className="text-[11px] text-[var(--nenowa-dim)] truncate">
                          Original sound · {track.authorName}
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => handleUseAppTrack(track)}
                        className="shrink-0 px-3.5 py-1.5 rounded-full text-xs font-semibold nenowa-gradient text-white hover:opacity-90"
                      >
                        {isSelected ? 'Selected' : 'Use'}
                      </button>
                    </div>
                  );
                })
              )}
            </>
          )}

          {tab === 'upload' && (
            <div className="p-4">
              <label className="flex flex-col items-center justify-center gap-3 p-8 rounded-2xl border border-dashed border-[var(--nenowa-line)] bg-black/25 hover:bg-white/[0.05] cursor-pointer text-center transition-colors">
                <div className="w-12 h-12 rounded-full nenowa-gradient flex items-center justify-center">
                  <Upload className="w-5 h-5 text-white" />
                </div>
                <div className="space-y-1">
                  <div className="text-sm font-semibold text-white">Upload your own sound</div>
                  <div className="text-xs text-[var(--nenowa-dim)]">
                    MP3, M4A, WAV, OGG, AAC, FLAC, or OPUS
                  </div>
                </div>
                <input
                  type="file"
                  accept="audio/*,.mp3,.m4a,.wav,.ogg,.aac,.flac,.opus"
                  className="hidden"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) handleUploadFile(f);
                  }}
                />
              </label>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
