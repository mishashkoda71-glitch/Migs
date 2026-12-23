# Migs

Migs is an Android-first messenger project.

## Project principles
- GitHub-only development workflow; no Android Studio requirement.
- Zero-budget-first: use free/open-source tooling and free tiers where practical.
- Account secrets stay on-device in an encrypted private file; Android Keystore protects the encryption key.
- The server, when introduced, will handle message delivery and public account identifiers, not store the user's plaintext password.

## Build
The Android app is built by GitHub Actions. Open **Actions → Android CI** to inspect builds. A successful run publishes the debug APK as the `Migs-debug-apk` artifact.

## Current prototype
- Local account creation and sign-in on one device.
- Password verifier (not the raw password) stored in an AES-GCM encrypted app-private file.
- Android Keystore-backed encryption key.
- Chat list, create-chat flow, conversation screen, and text message composer.
- Local chat history persisted on the device.

## Architecture and roadmap
- Draft provider-neutral backend API and data model: [docs/backend-contract.md](docs/backend-contract.md).
- Delivery plan and implementation status: [docs/ROADMAP.md](docs/ROADMAP.md).
- The backend contract is documentation only; no server is deployed or connected yet.

## Not implemented yet
- No network message delivery or multi-device sync.
- No remote account registration or password recovery.
- No groups, channels, media/file sharing, push notifications, or calls.
- No YouTube/TikTok ownership verification.

The current chats are a local UI/storage prototype. Messages created on one device are not sent to another person. A real multi-user messenger needs a backend for account identity, message routing, storage, and abuse prevention. Voice/video calls additionally need signalling and suitable connectivity infrastructure.

## Security notes
The app stores a username and salted password verifier (not the raw password) in an encrypted file under app-private storage. The AES key is generated in Android Keystore and is not stored in the repository. Rooted or compromised devices cannot be guaranteed secure. A lost device or deleted app data currently means the local account and local chat history cannot be recovered.
