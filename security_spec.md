# NENOWA Security Specification

## Data Invariants
1. Public user profiles (`/users/{uid}`) never expose PII (`email`, `phone`, `walletBalanceUGX`). Private fields live strictly in `/usersPrivate/{uid}` accessible only to the owner or verified Super Admin.
2. Users cannot self-assign `verified: true`, `suspended: true`, or privileged `role` values (`admin`, `super_admin`, `moderator`) on profile create or update.
3. Conversation access (`get`, `list`, `messages`) is restricted strictly to authenticated members listed in `memberIds` (bounded `<= 50`) or `/conversations/{id}/members/{uid}`. Administrators do NOT have blanket read access to private chats.
4. View-once message payloads live in `/conversations/{id}/viewOncePayloads/{msgId}` and are unreadable once `consumed == true`; first opening atomically sets `consumed: true` and deletes the payload document.
5. Audit logs (`/auditLogs`) are append-only by verified administrators; deletion and modification are always denied.
6. Wallet balances (`walletBalanceUGX`) cannot be mutated by normal users.
7. Every admin privilege check requires `request.auth.token.email_verified == true`.

## Dirty Dozen Adversarial Payloads
1. Profile creation setting `role: "super_admin"` and `verified: true` -> DENIED.
2. Profile update attempting shadow field `isAdmin: true` -> DENIED.
3. Non-owner reading `/usersPrivate/{victimUid}` -> DENIED.
4. Unverified admin email reading `/auditLogs` -> DENIED.
5. Non-member reading `/conversations/{convId}/messages/{msgId}` -> DENIED.
6. Non-member listing `/conversations` without `memberIds` filter -> DENIED.
7. Sender forging `senderId` on a message -> DENIED.
8. Opening `/conversations/{convId}/viewOncePayloads/{msgId}` after `consumed == true` -> DENIED.
9. Injecting a 2000-character document ID (`isValidId` guard) -> DENIED.
10. Deleting an `/auditLogs/{logId}` record as an admin -> DENIED.
11. Mutating another user's post text -> DENIED.
12. Creating a post with `likesCount: 99999` -> DENIED.
