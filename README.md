# Migs

Migs is an Android-first messenger project.

## Project principles
- GitHub-only development workflow; no Android Studio requirement.
- Zero-budget-first: use free/open-source tooling and free tiers where practical.
- Account secrets stay on-device in an encrypted private file; Android Keystore protects the encryption key.
- The server, when introduced, will handle message delivery and public account identifiers, not store the user's plaintext password.

## Build
The Android app is built by GitHub Actions. Open **Actions → Android CI → Run workflow** to build an APK, or push a change to `main`.

## Current scope
This first milestone establishes the Android project, a basic Compose welcome screen, and encrypted local account-vault primitives. Messaging, channels, verification, and WebRTC calling are later milestones and require a backend/signalling infrastructure.

## Security notes
The app stores a username and password verifier (not the raw password) in an encrypted file under app-private storage. The AES key is generated in Android Keystore and is not stored in the repository. Rooted or compromised devices cannot be guaranteed secure.
