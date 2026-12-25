import { useEffect, useRef, useState } from 'react';
import {
  ConnectionState,
  Room,
  RoomEvent,
  Track,
  type LocalTrackPublication,
  type Participant,
  type RemoteParticipant,
  type RemoteTrack,
  type RemoteTrackPublication,
} from 'livekit-client';
import {
  Camera,
  CameraOff,
  Loader2,
  Mic,
  MicOff,
  MonitorUp,
  Phone,
  PhoneOff,
  Users,
  Video,
  X,
} from 'lucide-react';
import { auth } from '../lib/firebase';
import { realtimeClient, type CallSignalPayload } from '../lib/realtime';
import { Avatar } from './Avatar';

export interface ActiveCallSession {
  roomName: string;
  conversationId: string;
  mode: 'audio' | 'video';
  title: string;
  subtitle?: string;
  photoURL?: string;
  targetUserIds?: string[];
  participantName: string;
}

interface CallParticipantView {
  identity: string;
  name: string;
  isLocal: boolean;
  isSpeaking: boolean;
  micMuted: boolean;
  videoTrack: Track | null;
}

function VideoTile({ participant }: { participant: CallParticipantView }) {
  const videoRef = useRef<HTMLVideoElement | null>(null);

  useEffect(() => {
    const el = videoRef.current;
    const track = participant.videoTrack;
    if (!el || !track) return;
    track.attach(el);
    return () => {
      track.detach(el);
    };
  }, [participant.videoTrack]);

  return (
    <div
      className={`relative rounded-2xl overflow-hidden bg-[#151226] border flex items-center justify-center aspect-video ${
        participant.isSpeaking ? 'border-[#e879f9] shadow-[0_0_0_2px_rgba(232,121,249,0.45)]' : 'border-white/10'
      }`}
    >
      {participant.videoTrack ? (
        <video
          ref={videoRef}
          autoPlay
          playsInline
          muted={participant.isLocal}
          className={`w-full h-full object-cover ${participant.isLocal ? 'scale-x-[-1]' : ''}`}
        />
      ) : (
        <div className="flex flex-col items-center gap-2 p-4">
          <Avatar name={participant.name} size="lg" />
          <span className="text-xs text-white/75 truncate max-w-[160px]">{participant.name}</span>
        </div>
      )}

      <div className="absolute bottom-2.5 left-2.5 right-2.5 flex items-center justify-between gap-2">
        <span className="px-2.5 py-1 rounded-full bg-black/65 backdrop-blur-sm text-[11px] font-medium text-white truncate max-w-[78%]">
          {participant.name}
          {participant.isLocal ? ' (You)' : ''}
        </span>
        {participant.micMuted && (
          <span className="p-1.5 rounded-full bg-rose-500/85 text-white" aria-label="Muted">
            <MicOff className="w-3 h-3" />
          </span>
        )}
      </div>
    </div>
  );
}

interface CallModalProps {
  session: ActiveCallSession | null;
  onClose: () => void;
}

export function CallModal({ session, onClose }: CallModalProps) {
  const roomRef = useRef<Room | null>(null);
  const audioSinkRef = useRef<HTMLDivElement | null>(null);
  const audioElsRef = useRef<Map<string, HTMLMediaElement>>(new Map());

  const [connState, setConnState] = useState<'connecting' | 'connected' | 'reconnecting' | 'error' | 'ended'>('connecting');
  const [errorMsg, setErrorMsg] = useState('');
  const [notice, setNotice] = useState('');
  const [micEnabled, setMicEnabled] = useState(true);
  const [camEnabled, setCamEnabled] = useState(false);
  const [screenEnabled, setScreenEnabled] = useState(false);
  const [elapsedSec, setElapsedSec] = useState(0);
  const [participants, setParticipants] = useState<CallParticipantView[]>([]);

  useEffect(() => {
    if (!session) return;
    let disposed = false;
    setConnState('connecting');
    setErrorMsg('');
    setNotice('');
    setElapsedSec(0);
    setMicEnabled(true);
    setCamEnabled(session.mode === 'video');
    setScreenEnabled(false);

    const buildViews = (room: Room): CallParticipantView[] => {
      const list: CallParticipantView[] = [];
      const addParticipant = (p: Participant, isLocal: boolean) => {
        let videoTrack: Track | null = null;
        let micMuted = true;
        p.trackPublications.forEach((pub) => {
          if (pub.kind === Track.Kind.Video && pub.track && !pub.isMuted) {
            if (pub.source === Track.Source.ScreenShare) {
              videoTrack = pub.track;
            } else if (!videoTrack) {
              videoTrack = pub.track;
            }
          }
          if (pub.kind === Track.Kind.Audio && pub.source === Track.Source.Microphone) {
            micMuted = pub.isMuted;
          }
        });
        list.push({
          identity: p.identity,
          name: p.name || (isLocal ? session.participantName : 'Member'),
          isLocal,
          isSpeaking: p.isSpeaking,
          micMuted,
          videoTrack,
        });
      };

      addParticipant(room.localParticipant, true);
      room.remoteParticipants.forEach((rp) => addParticipant(rp, false));
      return list;
    };

    const syncParticipants = () => {
      if (disposed || !roomRef.current) return;
      setParticipants(buildViews(roomRef.current));
    };

    const attachAudioTrack = (track: RemoteTrack, pub: RemoteTrackPublication) => {
      if (track.kind !== Track.Kind.Audio || !audioSinkRef.current) return;
      const key = pub.trackSid;
      if (audioElsRef.current.has(key)) return;
      const el = track.attach();
      el.autoplay = true;
      audioSinkRef.current.appendChild(el);
      audioElsRef.current.set(key, el);
    };

    const detachAudioTrack = (track: RemoteTrack, pub: RemoteTrackPublication) => {
      if (track.kind !== Track.Kind.Audio) return;
      const key = pub.trackSid;
      const existing = audioElsRef.current.get(key);
      if (existing) {
        track.detach(existing);
        existing.remove();
        audioElsRef.current.delete(key);
      }
    };

    const connect = async () => {
      try {
        const user = auth.currentUser;
        if (!user) {
          throw new Error('Please sign in to join a call.');
        }
        const idToken = await user.getIdToken();
        const res = await fetch('/api/livekit/token', {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            Authorization: `Bearer ${idToken}`,
          },
          body: JSON.stringify({
            roomName: session.roomName,
            participantName: session.participantName,
            mode: session.mode,
            canPublish: true,
          }),
        });
        const data = (await res.json().catch(() => ({}))) as {
          url?: string;
          token?: string;
          error?: string;
        };
        if (!res.ok || !data.url || !data.token) {
          throw new Error(data.error || 'Could not authorize call session.');
        }
        if (disposed) return;

        const room = new Room({
          adaptiveStream: true,
          dynacast: true,
        });
        roomRef.current = room;

        room.on(RoomEvent.ConnectionStateChanged, (state) => {
          if (disposed) return;
          if (state === ConnectionState.Connected) setConnState('connected');
          else if (state === ConnectionState.Reconnecting) setConnState('reconnecting');
          else if (state === ConnectionState.Disconnected) setConnState('ended');
        });

        room.on(RoomEvent.ParticipantConnected, syncParticipants);
        room.on(RoomEvent.ParticipantDisconnected, syncParticipants);
        room.on(RoomEvent.ActiveSpeakersChanged, syncParticipants);
        room.on(RoomEvent.TrackMuted, syncParticipants);
        room.on(RoomEvent.TrackUnmuted, syncParticipants);
        room.on(RoomEvent.LocalTrackPublished, (_pub: LocalTrackPublication) => syncParticipants());
        room.on(RoomEvent.LocalTrackUnpublished, (_pub: LocalTrackPublication) => syncParticipants());

        room.on(RoomEvent.TrackSubscribed, (track: RemoteTrack, pub: RemoteTrackPublication, _p: RemoteParticipant) => {
          attachAudioTrack(track, pub);
          syncParticipants();
        });
        room.on(RoomEvent.TrackUnsubscribed, (track: RemoteTrack, pub: RemoteTrackPublication) => {
          detachAudioTrack(track, pub);
          syncParticipants();
        });

        await room.connect(data.url, data.token);
        if (disposed) {
          await room.disconnect();
          return;
        }

        // Start microphone & optional camera gracefully (stay connected even if permission denied)
        try {
          await room.localParticipant.setMicrophoneEnabled(true);
          setMicEnabled(true);
        } catch {
          setMicEnabled(false);
          setNotice('Microphone unavailable or permission denied. You can listen in the call.');
        }

        if (session.mode === 'video') {
          try {
            await room.localParticipant.setCameraEnabled(true);
            setCamEnabled(true);
          } catch {
            setCamEnabled(false);
            setNotice('Camera unavailable or permission denied. Joined with audio only.');
          }
        }

        setConnState('connected');
        syncParticipants();
      } catch (err) {
        if (disposed) return;
        setConnState('error');
        setErrorMsg(err instanceof Error ? err.message : 'Unable to connect to call.');
      }
    };

    connect();

    return () => {
      disposed = true;
      audioElsRef.current.forEach((el) => el.remove());
      audioElsRef.current.clear();
      const room = roomRef.current;
      roomRef.current = null;
      if (room) {
        room.disconnect().catch(() => {});
      }
    };
  }, [session]);

  useEffect(() => {
    if (!session || connState !== 'connected') return;
    const timer = setInterval(() => setElapsedSec((s) => s + 1), 1000);
    return () => clearInterval(timer);
  }, [session, connState]);

  if (!session) return null;

  const formatTimer = (sec: number) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  const toggleMic = async () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !micEnabled;
    try {
      await room.localParticipant.setMicrophoneEnabled(next);
      setMicEnabled(next);
      setNotice('');
    } catch {
      setNotice('Microphone permission is blocked in your browser settings.');
    }
  };

  const toggleCam = async () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !camEnabled;
    try {
      await room.localParticipant.setCameraEnabled(next);
      setCamEnabled(next);
      setNotice('');
    } catch {
      setNotice('Camera permission is blocked or unavailable.');
    }
  };

  const toggleScreenShare = async () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !screenEnabled;
    try {
      await room.localParticipant.setScreenShareEnabled(next);
      setScreenEnabled(next);
    } catch {
      setNotice('Screen sharing was cancelled or is not supported here.');
    }
  };

  const handleEndCall = () => {
    realtimeClient.sendCallSignal({
      type: 'call:end',
      roomName: session.roomName,
      conversationId: session.conversationId,
      mode: session.mode,
      title: session.title,
      targetUserIds: session.targetUserIds,
    });
    if (roomRef.current) {
      roomRef.current.disconnect().catch(() => {});
      roomRef.current = null;
    }
    onClose();
  };

  const hasVideo = session.mode === 'video' || camEnabled || screenEnabled || participants.some((p) => Boolean(p.videoTrack));
  const remoteCount = Math.max(0, participants.length - 1);

  return (
    <div className="fixed inset-0 z-50 bg-black/85 backdrop-blur-md flex items-center justify-center p-4">
      <div className="w-full max-w-4xl rounded-3xl border border-[var(--nenowa-line)] bg-[#0f0c1d] shadow-2xl overflow-hidden flex flex-col max-h-[90vh]">
        {/* Header */}
        <header className="px-5 py-4 border-b border-white/10 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <Avatar name={session.title} src={session.photoURL} size="sm" />
            <div className="min-w-0">
              <div className="font-semibold text-sm text-white truncate">{session.title}</div>
              <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-2">
                <span className="capitalize">{session.mode} call</span>
                <span>·</span>
                <span className="font-mono tabular-nums">
                  {connState === 'connecting' && 'Connecting...'}
                  {connState === 'reconnecting' && 'Reconnecting...'}
                  {connState === 'connected' && formatTimer(elapsedSec)}
                  {connState === 'error' && 'Connection failed'}
                  {connState === 'ended' && 'Ended'}
                </span>
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <span className="px-2.5 py-1 rounded-full bg-white/10 text-xs text-white/85 flex items-center gap-1.5 font-mono tabular-nums">
              <Users className="w-3.5 h-3.5" /> {Math.max(1, participants.length)}
            </span>
            <button
              type="button"
              onClick={handleEndCall}
              aria-label="Close call"
              className="p-2 rounded-full hover:bg-white/10 text-white/80"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        </header>

        {/* Body */}
        <div className="flex-1 overflow-y-auto p-5 flex flex-col items-center justify-center min-h-[300px] gap-4">
          {/* Hidden audio sink for remote participants */}
          <div ref={audioSinkRef} className="hidden" />

          {connState === 'connecting' && (
            <div className="flex flex-col items-center gap-3 text-center py-8">
              <Loader2 className="w-8 h-8 text-[#e879f9] animate-spin" />
              <div className="text-sm font-medium text-white">Connecting to LiveKit room...</div>
              <div className="text-xs text-[var(--nenowa-dim)]">Allow microphone or camera access if prompted.</div>
            </div>
          )}

          {connState === 'error' && (
            <div className="max-w-md rounded-2xl border border-rose-500/35 bg-rose-500/10 p-6 text-center space-y-3">
              <div className="text-sm font-semibold text-rose-200">Unable to join call</div>
              <p className="text-xs text-rose-100/80">{errorMsg}</p>
              <button
                type="button"
                onClick={handleEndCall}
                className="px-5 py-2 rounded-full text-xs font-semibold bg-white/10 hover:bg-white/15 text-white"
              >
                Close
              </button>
            </div>
          )}

          {connState !== 'connecting' && connState !== 'error' && (
            <>
              {hasVideo ? (
                <div
                  className={`w-full grid gap-3 ${
                    participants.length <= 1
                      ? 'grid-cols-1 max-w-xl'
                      : participants.length === 2
                        ? 'grid-cols-1 sm:grid-cols-2'
                        : 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3'
                  }`}
                >
                  {participants.map((p) => (
                    <VideoTile key={p.identity} participant={p} />
                  ))}
                </div>
              ) : (
                <div className="flex flex-col items-center gap-6 py-6">
                  <div className="flex flex-wrap items-center justify-center gap-6">
                    {participants.map((p) => (
                      <div key={p.identity} className="flex flex-col items-center gap-2">
                        <div
                          className={`rounded-full p-1 transition-shadow ${
                            p.isSpeaking
                              ? 'ring-2 ring-[#e879f9] shadow-[0_0_24px_rgba(232,121,249,0.5)]'
                              : 'ring-1 ring-white/10'
                          }`}
                        >
                          <Avatar name={p.name} size="xl" />
                        </div>
                        <div className="text-xs font-medium text-white flex items-center gap-1.5">
                          <span>{p.name}{p.isLocal ? ' (You)' : ''}</span>
                          {p.micMuted && <MicOff className="w-3 h-3 text-rose-400" />}
                        </div>
                      </div>
                    ))}
                  </div>
                  <div className="text-xs text-[var(--nenowa-dim)]">
                    {remoteCount === 0 ? 'Ringing… waiting for others to join.' : `${remoteCount} other ${remoteCount === 1 ? 'person' : 'people'} in this call`}
                  </div>
                </div>
              )}

              {notice && (
                <div className="rounded-xl bg-amber-500/15 border border-amber-400/30 px-4 py-2 text-xs text-amber-200 text-center max-w-lg">
                  {notice}
                </div>
              )}
            </>
          )}
        </div>

        {/* Call Controls */}
        <footer className="px-5 py-4 border-t border-white/10 bg-black/30 flex items-center justify-center gap-3">
          <button
            type="button"
            onClick={toggleMic}
            disabled={connState !== 'connected'}
            aria-label={micEnabled ? 'Mute microphone' : 'Unmute microphone'}
            title={micEnabled ? 'Mute microphone' : 'Unmute microphone'}
            className={`w-12 h-12 rounded-full flex items-center justify-center transition-colors disabled:opacity-40 ${
              micEnabled ? 'bg-white/15 hover:bg-white/25 text-white' : 'bg-rose-500/90 hover:bg-rose-500 text-white'
            }`}
          >
            {micEnabled ? <Mic className="w-5 h-5" /> : <MicOff className="w-5 h-5" />}
          </button>

          <button
            type="button"
            onClick={toggleCam}
            disabled={connState !== 'connected'}
            aria-label={camEnabled ? 'Turn camera off' : 'Turn camera on'}
            title={camEnabled ? 'Turn camera off' : 'Turn camera on'}
            className={`w-12 h-12 rounded-full flex items-center justify-center transition-colors disabled:opacity-40 ${
              camEnabled ? 'bg-white/15 hover:bg-white/25 text-white' : 'bg-white/10 hover:bg-white/20 text-white/75'
            }`}
          >
            {camEnabled ? <Camera className="w-5 h-5" /> : <CameraOff className="w-5 h-5" />}
          </button>

          <button
            type="button"
            onClick={toggleScreenShare}
            disabled={connState !== 'connected'}
            aria-label={screenEnabled ? 'Stop screen share' : 'Share screen'}
            title={screenEnabled ? 'Stop screen share' : 'Share screen'}
            className={`hidden sm:flex w-12 h-12 rounded-full items-center justify-center transition-colors disabled:opacity-40 ${
              screenEnabled ? 'bg-[#7b22f5] text-white' : 'bg-white/10 hover:bg-white/20 text-white/80'
            }`}
          >
            <MonitorUp className="w-5 h-5" />
          </button>

          <button
            type="button"
            onClick={handleEndCall}
            aria-label="End call"
            title="End call"
            className="w-14 h-12 rounded-full bg-rose-600 hover:bg-rose-500 text-white flex items-center justify-center transition-colors"
          >
            <PhoneOff className="w-5 h-5" />
          </button>
        </footer>
      </div>
    </div>
  );
}

interface IncomingCallBannerProps {
  call: CallSignalPayload | null;
  onAccept: (call: CallSignalPayload) => void;
  onDecline: (call: CallSignalPayload) => void;
}

export function IncomingCallBanner({ call, onAccept, onDecline }: IncomingCallBannerProps) {
  if (!call) return null;

  return (
    <div className="fixed top-20 right-4 left-4 sm:left-auto sm:w-96 z-50 rounded-2xl border border-[#e879f9]/40 bg-[#141028]/95 backdrop-blur-md shadow-2xl p-4 flex items-center gap-3">
      <Avatar name={call.fromName} src={call.fromPhoto} size="md" />
      <div className="flex-1 min-w-0">
        <div className="text-sm font-semibold text-white truncate">{call.title || call.fromName}</div>
        <div className="text-xs text-[var(--nenowa-dim)] flex items-center gap-1.5">
          {call.mode === 'video' ? <Video className="w-3.5 h-3.5 text-[#e879f9]" /> : <Phone className="w-3.5 h-3.5 text-[#e879f9]" />}
          <span>Incoming {call.mode} call from {call.fromName}</span>
        </div>
      </div>
      <div className="flex items-center gap-2 shrink-0">
        <button
          type="button"
          onClick={() => onDecline(call)}
          aria-label="Decline call"
          className="w-10 h-10 rounded-full bg-rose-600/90 hover:bg-rose-500 text-white flex items-center justify-center"
        >
          <PhoneOff className="w-4 h-4" />
        </button>
        <button
          type="button"
          onClick={() => onAccept(call)}
          aria-label="Accept call"
          className="w-10 h-10 rounded-full bg-emerald-500 hover:bg-emerald-400 text-white flex items-center justify-center"
        >
          {call.mode === 'video' ? <Video className="w-4 h-4" /> : <Phone className="w-4 h-4" />}
        </button>
      </div>
    </div>
  );
}
