# Migs

Migs is an Android-first messenger project.

## Project principles
- GitHub-only development workflow; no Android Studio requirement.
- Zero-budget-first: use free/open-source tooling and free tiers where practical.
- Account secrets stay on-device in an encrypted private file; Android Keystore protects the encryption key.
- The server handles account identity and message delivery. Android uses only the public Supabase publishable key; server-only secrets stay in Edge Function secrets.

## Build
The Android app is built by GitHub Actions. Open **Actions → Android CI** to inspect builds. A successful run publishes the debug APK as the `Migs-debug-apk` artifact.

## Current implementation
- Local account vault remains available as the existing on-device prototype.
- Supabase project URL and publishable key are configured in the Android build.
- Android INTERNET permission and an HTTP client for the Migs Edge Function are added.
- API client supports remote register/login, profile lookup, direct conversation creation, text send, and message fetch.
- The UI is not switched to remote accounts/chats yet; that happens after the database migration and Edge Function are deployed and tested.

## Backend setup
See [docs/SUPABASE_SETUP.md](docs/SUPABASE_SETUP.md). Apply the SQL migration and deploy the `migs-api` Edge Function before expecting remote requests to succeed.

## Not implemented yet
- UI integration with remote accounts and conversations.
- End-to-end encryption, groups, channels, attachments, push notifications, and calls.
- YouTube/TikTok ownership verification.

## Security notes
The publishable key is designed for client use and is not a secret. Never put the Supabase service-role key, database password, or `MIGS_TOKEN_SECRET` in the Android app or public repository. The backend is an initial foundation, not production-ready: rate limiting, abuse controls, token refresh/revocation, account deletion, monitoring, and a reviewed recovery flow remain necessary.
