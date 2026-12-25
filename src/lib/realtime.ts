export interface CallSignalPayload {
  type: 'call:invite' | 'call:accept' | 'call:decline' | 'call:end';
  roomName: string;
  conversationId: string;
  mode: 'audio' | 'video';
  title: string;
  fromUserId: string;
  fromName: string;
  fromPhoto: string;
}

type WsEvent =
  | { type: 'presence:sync'; onlineUserIds: string[] }
  | { type: 'typing:start'; conversationId: string; userId: string; displayName: string }
  | { type: 'typing:stop'; conversationId: string; userId: string; displayName: string }
  | CallSignalPayload;

type Listener = (ev: WsEvent) => void;

class RealtimeClient {
  private ws: WebSocket | null = null;
  private listeners = new Set<Listener>();
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private userId = '';
  private displayName = '';
  private activeRoom: string | null = null;
  private stopped = false;

  connect(userId: string, displayName: string) {
    this.userId = userId;
    this.displayName = displayName;
    this.stopped = false;
    if (this.ws && (this.ws.readyState === WebSocket.OPEN || this.ws.readyState === WebSocket.CONNECTING)) {
      this.send({ type: 'auth:hello', userId, displayName });
      if (this.activeRoom) this.send({ type: 'room:join', conversationId: this.activeRoom });
      return;
    }
    this.openSocket();
  }

  private openSocket() {
    if (this.stopped || typeof window === 'undefined') return;
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${protocol}//${window.location.host}/ws`;
    try {
      const sock = new WebSocket(url);
      this.ws = sock;

      sock.onopen = () => {
        if (this.userId) {
          this.send({ type: 'auth:hello', userId: this.userId, displayName: this.displayName });
        }
        if (this.activeRoom) {
          this.send({ type: 'room:join', conversationId: this.activeRoom });
        }
      };

      sock.onmessage = (event) => {
        try {
          const data = JSON.parse(String(event.data)) as WsEvent;
          if (data && data.type) {
            this.listeners.forEach((cb) => cb(data));
          }
        } catch {
          // Ignore malformed payloads
        }
      };

      sock.onclose = () => {
        this.ws = null;
        if (!this.stopped) {
          if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
          this.reconnectTimer = setTimeout(() => this.openSocket(), 2500);
        }
      };

      sock.onerror = () => {
        sock.close();
      };
    } catch {
      // Retry on transient error
    }
  }

  joinRoom(conversationId: string | null) {
    this.activeRoom = conversationId;
    this.send({ type: 'room:join', conversationId });
  }

  sendTyping(conversationId: string, typing: boolean) {
    this.send({
      type: typing ? 'typing:start' : 'typing:stop',
      conversationId,
    });
  }

  sendCallSignal(signal: {
    type: 'call:invite' | 'call:accept' | 'call:decline' | 'call:end';
    roomName: string;
    conversationId: string;
    mode: 'audio' | 'video';
    title: string;
    fromPhoto?: string;
    targetUserIds?: string[];
  }) {
    this.send(signal);
  }

  subscribe(listener: Listener): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  disconnect() {
    this.stopped = true;
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    if (this.ws) {
      this.ws.close();
      this.ws = null;
    }
  }

  private send(payload: unknown) {
    if (this.ws && this.ws.readyState === WebSocket.OPEN) {
      this.ws.send(JSON.stringify(payload));
    }
  }
}

export const realtimeClient = new RealtimeClient();
