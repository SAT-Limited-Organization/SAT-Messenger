# SAT Messenger Documentation (GitHub Pages)

Welcome to the `/docs` portal for **SAT Messenger** (`com.satmessenger.satlimited`, version `6.2.07.11.2026.14.5.1-beta`, `versionCode: 7`).

- **Live Documentation Website:** [`docs/index.html`](index.html) *(enable GitHub Pages from branch `main` → folder `/docs`)*
- **Interactive Web User Manual:** [`docs/manual.html`](manual.html)
- **Interactive Video Tutorials:** [`docs/tutorials.html`](tutorials.html) *(6 MP4 walkthroughs in [`docs/tutorials/`](tutorials/))*
- **Architecture, Firestore Schema & CI/CD:** [`docs/architecture.html`](architecture.html)
- **Privacy Policy:** [`docs/privacy.html`](privacy.html)
- **Terms of App Service:** [`docs/terms.html`](terms.html)

---

## Quick App Summary

**SAT Messenger** is a native Kotlin and Jetpack Compose enterprise & team messaging application for **SAT Limited** (with a companion Windows Desktop client), built on Material Design 3, Firebase Authentication (Google Credential Manager), Firebase AI Logic (`SAT Limited AI`), and real-time Cloud Firestore synchronization.

### Downloads (GitHub & Other Services)

| Package / Artifact | Intended Service / Use Case | Direct Latest Link |
| :--- | :--- | :--- |
| **Signed Release APK** | Direct install, Obtainium, APKPure, Uptodown, MDM, mirrors | [`sat-messenger-release.apk`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-release.apk) |
| **Universal Debug APK** | Instant GitHub sideloading & Firebase QA testing | [`sat-messenger-debug.apk`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-debug.apk) |
| **Android App Bundle** | Google Play Console submission | [`sat-messenger-release.aab`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-release.aab) |
| **Windows Desktop EXE** | Windows 10/11 desktop companion (`windows_app/`) | [`sat-messenger-windows.exe`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-windows.exe) |
| **SHA-256 Checksums** | Integrity verification across download mirrors | [`SHA256SUMS.txt`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/SHA256SUMS.txt) |

- **Application ID:** `com.satmessenger.satlimited`
- **Version:** `6.2.07.11.2026.14.5.1-beta` (`versionCode: 7`)
- **Minimum Android Version:** Android 7.0 (`minSdk 24`, `targetSdk 36`)
- **Repository Releases:** `https://github.com/SAT-Limited-Organization/SAT-Messenger/releases`

---

## Core Capabilities

1. **Google Identity & Pre-Auth Manual:** Google Sign-In via Jetpack `CredentialManager` with automatic Cloud Firestore profile provisioning and a searchable manual accessible directly from the Sign-In screen.
2. **Contacts Sync, Find Friends & Real-Time Availability:** Live synced colleague directory, device `ContactsContract` friend matching, 5-field global search (name, email, phone, primary & secondary `@username`), two-way friend requests, and real-time status indicators.
3. **SAT Limited AI Assistant & App Check:** Powered by Firebase AI Logic & App Check with **Smart** (`gemini-3.8-flash`), **Fast** (`gemini-3.5-flash-lite`), and **Reasoning** (`gemini-4-argon`) modes, live **Google Search** grounding with clickable source links, multimodal photo Q&A, automatic transient failover, and Play Services / App Check retry diagnostics.
4. **1-on-1, Group & Community Messaging, Calling, Stickers & GIFs:** Typing indicators, read receipts, quoted replies, emoji reactions, 90-second voice clips, built-in/custom Stickers & GIFs + **WhatsApp Sticker Vault** phone sync, WebRTC **1-on-1, Group Room & Community Voice/Video Calls** with live Join banners, and zero-permission Photo Picker media sharing.
5. **FCM + WorkManager Background Sync, Custom Icons & Updates:** Persistent background notifications for messages, calls, and friend requests even when the app is killed, Profile/Group/Channel/Community icons, admin delegation (`adminIds` + protected creators), Dark/Light/System themes, deep links (`satmessenger://invite/<code>`), 24-hour status stories, and in-app GitHub Release checks.

---

## Enabling GitHub Pages for This Folder

1. Open your repository on GitHub: **Settings → Pages**.
2. Under **Build and deployment → Source**, choose **Deploy from a branch**.
3. Select branch **`main`** (or **`master`**) and folder **`/docs`**, then click **Save**.
4. Your documentation site will be published at `https://sat-limited-organization.github.io/SAT-Messenger/`.
