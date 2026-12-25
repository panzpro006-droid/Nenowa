import type { Express, Request, Response } from 'express';
import { AccessToken } from 'livekit-server-sdk';
import { z } from 'zod';
import { allowMediaRate, verifyFirebaseBearerToken, type VerifiedAuthUser } from './mediaEngine.ts';

function getTrimmedEnv(name: string): string {
  return (process.env[name] || '').trim();
}

export function isLiveKitConfigured(): boolean {
  return Boolean(
    getTrimmedEnv('LIVEKIT_URL') &&
      getTrimmedEnv('LIVEKIT_API_KEY') &&
      getTrimmedEnv('LIVEKIT_API_SECRET'),
  );
}

function normalizeLiveKitUrl(raw: string): string {
  const trimmed = raw.trim().replace(/\/+$/, '');
  if (trimmed.startsWith('https://')) {
    return `wss://${trimmed.slice('https://'.length)}`;
  }
  if (trimmed.startsWith('http://')) {
    return `ws://${trimmed.slice('http://'.length)}`;
  }
  return trimmed;
}

const tokenRequestSchema = z.object({
  roomName: z
    .string()
    .min(2)
    .max(120)
    .regex(/^[a-zA-Z0-9_-]+$/, 'Invalid room name'),
  participantName: z.string().min(1).max(60).optional(),
  mode: z.enum(['audio', 'video']).default('audio'),
  canPublish: z.boolean().optional(),
});

export function registerLiveKitRoutes(app: Express) {
  // Public boolean status check (never exposes credentials or host secrets)
  app.get('/api/livekit/status', (_req: Request, res: Response) => {
    res.json({
      configured: isLiveKitConfigured(),
    });
  });

  // Mint short-lived LiveKit access token for an authenticated user
  app.post('/api/livekit/token', async (req: Request, res: Response) => {
    const ip = req.ip || 'unknown';
    if (!allowMediaRate(`livekit:${ip}`, 30)) {
      return res.status(429).json({ error: 'Too many call requests. Please wait a moment.' });
    }

    let user: VerifiedAuthUser;
    try {
      user = await verifyFirebaseBearerToken(req);
    } catch (err) {
      return res.status(401).json({ error: err instanceof Error ? err.message : 'Authentication required' });
    }

    if (!isLiveKitConfigured()) {
      return res.status(503).json({
        error: 'LiveKit calling credentials are not configured on this server.',
      });
    }

    const parsed = tokenRequestSchema.safeParse(req.body);
    if (!parsed.success) {
      return res.status(400).json({ error: 'Invalid call room parameters.' });
    }

    const { roomName, participantName, mode, canPublish = true } = parsed.data;
    const apiKey = getTrimmedEnv('LIVEKIT_API_KEY');
    const apiSecret = getTrimmedEnv('LIVEKIT_API_SECRET');
    const url = normalizeLiveKitUrl(getTrimmedEnv('LIVEKIT_URL'));

    const safeName = (participantName || user.email.split('@')[0] || 'Member').trim().slice(0, 60);

    try {
      const at = new AccessToken(apiKey, apiSecret, {
        identity: user.uid,
        name: safeName,
        ttl: '1h',
        metadata: JSON.stringify({
          mode,
          uid: user.uid,
        }),
      });
      at.addGrant({
        roomJoin: true,
        room: roomName,
        canPublish,
        canSubscribe: true,
        canPublishData: true,
      });
      const token = await at.toJwt();

      return res.json({
        url,
        token,
        roomName,
        identity: user.uid,
        participantName: safeName,
        mode,
      });
    } catch (err) {
      console.error('LiveKit token error:', err);
      return res.status(500).json({ error: 'Unable to start call session. Please retry.' });
    }
  });
}
