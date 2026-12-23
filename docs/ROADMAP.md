# Migs development roadmap

## Current prototype
- Local username/password account on one device.
- Password verifier protected by AES-GCM and Android Keystore.
- Local chat list and persisted text messages.
- GitHub Actions debug APK build.

## Phase 1 — backend foundation (design)
- [x] Define a provider-neutral HTTP API contract.
- [x] Define account, conversation, and message data model.
- [ ] Select a zero-cost development deployment after checking current limits and regional availability.
- [ ] Implement server-side registration/login, password hashing, access-token lifecycle, and migrations.
- [ ] Add automated API tests and abuse/rate-limit tests.

## Phase 2 — Android network integration
- [ ] Add a network repository behind the existing chat UI.
- [ ] Keep local-only mode explicit when no backend is configured.
- [ ] Add send retry/idempotency and cursor-based history sync.
- [ ] Store access tokens with Android Keystore-backed encryption.
- [ ] Test two separate devices with two independent accounts.

## Later
- [ ] Groups and channels.
- [ ] Image, video, voice-message, and file transfer.
- [ ] Push notifications.
- [ ] Account recovery and optional email binding.
- [ ] Voice/video calls.
- [ ] Verified creator/channel profiles.

A feature is not complete until it has automated tests and a successful Android CI build. Do not describe a local-only feature as networked functionality.
