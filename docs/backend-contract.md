# Migs backend contract (draft)

Status: design only. No server is deployed and the Android app does not call these endpoints yet.

## Goals

- Support username-based accounts without requiring a phone number or email address.
- Deliver messages between authenticated devices and provide history sync.
- Keep the raw password out of persistent storage and logs.
- Start with a small, self-hostable HTTP API; do not bind the Android client to a paid provider.
- Require HTTPS in every non-local deployment.

## API conventions

Base path: `/v1`

Requests and responses use UTF-8 JSON. Timestamps are UTC Unix milliseconds. IDs are opaque UUIDs. The server must validate all input, enforce per-user authorization, rate-limit authentication and message creation, and never trust a sender ID supplied by the client.

### Register

`POST /v1/auth/register`

Request:
```json
{ "username": "example", "password": "a-long-user-chosen-password" }
```

Success (201):
```json
{ "user": { "id": "uuid", "username": "example" }, "accessToken": "opaque-token", "expiresAt": 0 }
```

The server stores only a modern password hash (prefer Argon2id with unique salt and tuned parameters), never the raw password. Usernames are normalized and unique. Passwords are sent only over TLS and must never appear in logs.

### Login

`POST /v1/auth/login`

Request has the same username/password fields. Success returns the same response shape as registration. Invalid credentials return a generic `401` response.

### Current account

`GET /v1/me`

Requires `Authorization: Bearer <accessToken>`. Returns the authenticated user's public profile.

### Create or find a direct conversation

`POST /v1/conversations/direct`

Request:
```json
{ "username": "recipient" }
```

Returns the existing direct conversation or creates one, without exposing whether unrelated usernames exist to unauthenticated callers.

### Send a text message

`POST /v1/conversations/{conversationId}/messages`

Request:
```json
{ "clientMessageId": "uuid", "text": "Hello", "createdAt": 0 }
```

The authenticated account is always the sender. `clientMessageId` is an idempotency key so retries do not duplicate messages. The server validates conversation membership and message length.

### Sync messages

`GET /v1/conversations/{conversationId}/messages?after={cursor}&limit=50`

Returns messages after an opaque cursor, ordered oldest first:
```json
{
  "items": [
    { "id": "uuid", "clientMessageId": "uuid", "conversationId": "uuid", "senderId": "uuid", "text": "Hello", "createdAt": 0 }
  ],
  "nextCursor": "opaque-cursor-or-null"
}
```

The server checks conversation membership before returning any data. Clients persist the cursor and retry safely after connectivity loss.

## Initial data model

- `users(id, username_normalized, username_display, password_hash, created_at)`
- `conversations(id, kind, created_at)`
- `conversation_members(conversation_id, user_id, joined_at)`
- `messages(id, conversation_id, sender_id, client_message_id, body, created_at)`

Unique constraints: normalized username; (conversation_id, sender_id, client_message_id). Add indexes for conversation membership and (conversation_id, created_at, id).

## Security and privacy requirements

- HTTPS only outside local development.
- Store access tokens using Android Keystore-backed encrypted storage; never commit tokens or server secrets.
- Use short-lived access tokens and a revocation strategy before public release.
- Enforce authorization on every conversation and message operation.
- Add request size limits, message length limits, abuse reporting, rate limits, and account deletion before public launch.
- Do not claim end-to-end encryption. This draft describes transport security only; E2EE needs a separately reviewed key-management and multi-device design.
- Keep the existing local prototype available when the server is not configured; do not silently pretend local messages were delivered.

## Not part of this draft

Groups, channels, attachments, voice/video calls, push notifications, account recovery, and creator verification are later phases. Calls require separate signalling and connectivity infrastructure.
