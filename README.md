# SAT Messenger

[![Android](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Firebase](https://img.shields.io/badge/Backend-Firebase%20Auth%20%26%20Firestore-FFCA28?logo=firebase&logoColor=black)](https://firebase.google.com)
[![Version](https://img.shields.io/badge/Version-6.2.07.11.2026.14.5.1-beta-0A2540)](app/build.gradle.kts)
[![Docs](https://img.shields.io/badge/Docs-GitHub%20Pages-00BFA5)](https://sat-limited-organization.github.io/SAT-Messenger/)

**SAT Messenger** is a native Kotlin and Jetpack Compose enterprise & team messaging application for **SAT Limited** (with a companion **Windows Desktop** client in `windows_app/`), built on Material Design 3, Firebase Authentication (Google Credential Manager), and real-time Cloud Firestore synchronization.

<img width="665" height="568" alt="Screenshot_20261127-190921_1" src="https://github.com/user-attachments/assets/08e382ef-0be5-4378-b19b-3a0c2d9304ed" />


> **GitHub Pages Documentation:** Browse the full documentation, downloadable packages, searchable web User Manual ([`docs/manual.html`](docs/manual.html)), interactive **Video Tutorials** ([`docs/tutorials.html`](docs/tutorials.html)), [Privacy Policy](docs/privacy.html), and [Terms of App Service](docs/terms.html) in [`docs/`](docs/index.html) (enable **Settings → Pages → Deploy from a branch → `/docs`** to publish at `https://sat-limited-organization.github.io/SAT-Messenger/`).

---

## Download & Distribution (GitHub & Other Services)

**SAT Messenger** is packaged for direct download from **GitHub Releases**, automatic updates via **Obtainium**, **Google Play** (`.aab`), and third-party Android distribution platforms / enterprise MDM (signed universal `.apk`, non-Play metadata compliant).

[![Download Release APK](https://img.shields.io/badge/Download-Release%20APK-00BFA5?style=for-the-badge&logo=android&logoColor=white)](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-release.apk)
[![Download Debug APK](https://img.shields.io/badge/Download-Testing%20APK-1E88E5?style=for-the-badge&logo=github&logoColor=white)](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-debug.apk)

| Package / Artifact | Intended Service / Use Case | Direct Latest Link |
| :--- | :--- | :--- |
| **Signed Release APK** | Direct install, Obtainium, APKPure, Uptodown, MDM, mirrors | [`sat-messenger-release.apk`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-release.apk) *(requires release signing secrets below)* |
| **Universal Debug APK** | Instant GitHub sideloading & Firebase QA testing | [`sat-messenger-debug.apk`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-debug.apk) |
| **Android App Bundle** | Google Play Console submission | [`sat-messenger-release.aab`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-release.aab) *(requires release signing secrets)* |
| **Windows Desktop EXE** | Windows 10/11 desktop companion (`windows_app/`) | [`sat-messenger-windows.exe`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/sat-messenger-windows.exe) |
| **SHA-256 Checksums** | Integrity verification across download mirrors | [`SHA256SUMS.txt`](https://github.com/SAT-Limited-Organization/SAT-Messenger/releases/latest/download/SHA256SUMS.txt) |

- **All Versioned GitHub Releases:** `https://github.com/SAT-Limited-Organization/SAT-Messenger/releases`
- **Application ID:** `com.satmessenger.satlimited`
- **Version:** `6.2.07.11.2026.14.5.1-beta` (`versionCode: 7`)
- **Minimum Android Version:** Android 7.0 (`minSdk 24`, `targetSdk 36`)
- **Third-Party Store Compatibility:**
  - `dependenciesInfo.includeInApk = false` (avoids encrypted Play-only signing blocks inside APKs for clean scanning/verification on F-Droid-compatible trackers & third-party mirrors).
  - `<uses-feature android:name="android.hardware.microphone" android:required="false" />` so phones, tablets, foldables, and Chromebooks are all eligible.
  - Zero broad storage permissions (`PickVisualMedia` photo/video picker).

### Install & Auto-Update Guides

- **GitHub Releases (Direct APK / EXE):** Download `sat-messenger-release.apk` (or `sat-messenger-debug.apk`) on Android and allow **"Install unknown apps"** when prompted, or download `sat-messenger-windows.exe` for Windows 10/11.
- **Obtainium (Auto-Updates from GitHub):** Add `https://github.com/SAT-Limited-Organization/SAT-Messenger` in Obtainium to automatically track versioned releases (`v6.2.07.11.2026.14.5.1-beta`, etc.) and install updates with one tap.
- **Verify Download Integrity:**
  ```bash
  sha256sum -c SHA256SUMS.txt
  ```

---

## Automated GitHub CI/CD Release Setup

This repository includes [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml), which builds on every push to `main`/`master`, every `v*` tag, or manual workflow dispatch:

1. **Add GitHub Repository Secrets** (**Settings → Secrets and variables → Actions**):
   - `GOOGLE_SERVICES_JSON`: Full JSON (or base64) contents of `app/google-services.json`.
   - `DEBUG_KEYSTORE_BASE64` *(recommended for Google Sign-In in QA APK)*: Base64 contents of `debug.keystore.base64`.
   - **For Signed Release APK (`sat-messenger-release.apk`) & Play Store AAB (`sat-messenger-release.aab`):**
     - `RELEASE_KEYSTORE_BASE64`: Base64-encoded `.jks` keystore containing key alias `upload`:
       ```bash
       keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
         -keyalg RSA -keysize 2048 -validity 10000
       base64 -w 0 my-upload-key.jks
       ```
     - `STORE_PASSWORD`: Keystore password for `my-upload-key.jks`.
     - `KEY_PASSWORD`: Key password for alias `upload`.
2. **Push to GitHub** (from Google AI Studio **Settings → Push to GitHub** or `git push`).
3. GitHub Actions automatically tags/publishes **`SAT Messenger v<versionName>`** (`make_latest: true`) with versioned + latest APK/AAB assets and `SHA256SUMS.txt`.

### Build Locally via Gradle
```bash
# Restore/verify debug signing keystore if needed
bash scripts/ensure-debug-keystore.sh

# Build universal debug APK -> app/build/outputs/apk/debug/app-debug.apk
gradle :app:assembleDebug

# Build signed release APK & Play AAB (requires KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD)
gradle :app:assembleRelease :app:bundleRelease
```

---

## Key Features

### Authentication & Onboarding
- **Google Identity Sign-In:** Authenticate securely with **Google** (Jetpack `CredentialManager` + Firebase Auth) with automatic Cloud Firestore profile provisioning.
- **Pre-Auth & In-App Manual + Video Tutorials:** A synchronized **App Manual & User Guide** and **6 Offline Video Tutorials** (with chapter jumps, speed controls, and interactive playback) are available directly on the Sign-In screen, Chats menu, App Manual, and Profile & Settings, as well as on [`docs/tutorials.html`](docs/tutorials.html).

### Video Tutorials (Repository & In-App)

Watch interactive MP4 walkthroughs in the repository ([`docs/tutorials.html`](docs/tutorials.html)) or offline inside the Android app (`VideoTutorialsScreen`):

| # | Video Guide | Repository MP4 File | Topics Covered |
| :--- | :--- | :--- | :--- |
| 1 | **Getting Started, Sign-In & Navigation** | [`docs/tutorials/01_getting_started_and_navigation.mp4`](docs/tutorials/01_getting_started_and_navigation.mp4) | Google Sign-In, 6-tab navigation, quick AI search, Help & Tutorials |
| 2 | **Chats, SAT Limited AI & Chat Themes** | [`docs/tutorials/02_chats_ai_and_customization.mp4`](docs/tutorials/02_chats_ai_and_customization.mp4) | `+` Select contact, SAT AI modes & Google Search, Chat Themes & animations |
| 3 | **Groups, Communities, Admins & Invite Links** | [`docs/tutorials/03_groups_communities_and_invites.mp4`](docs/tutorials/03_groups_communities_and_invites.mp4) | Group rooms, admin settings & promotion, communities, invite links |
| 4 | **Voice/Video Calls, Stickers & Voice Notes** | [`docs/tutorials/04_calls_voice_and_media.mp4`](docs/tutorials/04_calls_voice_and_media.mp4) | 1:1/Group/Community calls, animated stickers, WhatsApp Sticker Vault, voice clips |
| 5 | **Contacts Sync, Live Status & Background Alerts** | [`docs/tutorials/05_contacts_status_and_notifications.mp4`](docs/tutorials/05_contacts_status_and_notifications.mp4) | Device contacts matching, live availability, 24h status, background alerts |
| 6 | **Channels, Privacy Controls & App Updates** | [`docs/tutorials/06_channels_privacy_and_updates.mp4`](docs/tutorials/06_channels_privacy_and_updates.mp4) | Broadcast channels, Read Receipts & Last Seen, search/pins, updates |

> Regenerate tutorial videos anytime with `python3 scripts/generate_tutorial_videos.py`.

### Contacts, Find Friends & Real-Time Availability
- **Firestore-Synced Contact Directory & Find Friends:** Syncs registered user profiles in real time under `users/{userId}` and correlates device phone contacts (`ContactsContract`) by email or phone number to surface registered friends on your device.
- **5-Field Global Search & Dual Usernames:** Search users by Registered Name, Email, Phone Number, Primary `@username` (email prefix), or custom Secondary `@username` (changeable up to 3 times on an active change day with a 10-day cooldown).
- **Live Availability Statuses:** Broadcast and view `Available`, `Busy`, `Away`, `In a Meeting`, `Do Not Disturb`, and `Offline` (with relative `Last seen` timestamps) across Contacts, Chats, Conversation Headers, and Profile.
- **Two-Way Friend Requests & Filtering:** Send/accept/decline friend requests into `/users/{userId}/contacts/{contactId}`, filter by **All**, **Online**, **Friends**, **On Device**, **Requests**, or **Colleagues**, and inspect in-app GitHub Release updates in Profile & Settings.

### SAT Limited AI Assistant & App Check
- **Powered by Firebase AI Logic & App Check:** Conversational AI assistant (`SAT Limited AI`) built directly into the Chats screen with multi-turn context, streaming answers, automatic transient failover, and zero hardcoded API keys.
- **Model Modes & Multimodal Input:** Switch between **Smart** (`gemini-3.8-flash`), **Fast** (`gemini-3.5-flash-lite`), and **Reasoning** (`gemini-4-argon`), and attach photos via the Android Photo Picker for multimodal visual Q&A.
- **Google Search Grounding & Troubleshooting:** Toggle **Google Search** grounding to enrich answers with live web searches and clickable citation links. If *"App Check verification failed / Firebase App Check token is invalid"* appears, verify **Google Play Services** is enabled & updated, set device **Date & Time** to automatic, ensure your installed APK matches `com.satmessenger.satlimited`, and tap **Retry**.

### Messaging, Calling, Stickers, GIFs & Voice Clips
- **1-on-1, Group & Community Calling (WebRTC):** Start voice and video calls in direct chats, Group Rooms, and Communities, join live calls via active **Join Call** banners, switch between **Leave Call** and **End Call**, and redial from **Call History**.
- **Stickers, GIFs & WhatsApp Sticker Vault:** Browse built-in stickers and animated GIFs, import custom `.webp`/`.png`/`.gif` files, insert keyboard IME media, and link your phone number in **WhatsApp Sticker Vault** to sync shared/imported WhatsApp stickers across devices.
- **1-on-1 & Group Chats:** Real-time messages with live typing indicators, read receipts, unread badges, quoted replies, in-chat message search, pinned chats, and Dark/Light/System theme controls.
- **Emoji Reactions, Voice & Media:** Long-press messages for emoji reactions, record up to 90s voice clips (`RECORD_AUDIO`), and share photos/videos/documents via zero-permission Photo Picker & Storage Access Framework.

### Icons, Admin Promotion, Flexible Channels, Communities & Status
- **Custom Profile, Group, Channel & Community Icons:** Change or remove your Profile avatar anytime, and let admins set, update, or remove icons for **Group Rooms**, **Channels**, and **Communities** via the zero-permission Photo Picker.
- **Admin Promotion & Flexible Groups:** Creators and existing admins can promote or dismiss Admins in **Group Rooms**, **Channels**, and **Communities**; create groups with 0+ initial members and add participants later from Group Info.
- **Communities & Subgroups:** Create communities with `📢 Announcements`, add new subgroups anytime via **Add Subgroup**, and auto-sync subgroup membership when joining.
- **Shareable Invite Links & Status:** Generate, copy, revoke/reset, and redeem invite codes and `satmessenger://invite/<code>` / `https://satmessenger.app/invite/<code>` links, plus 24-hour Status stories.

### Background Notifications (FCM + WorkManager)
- **Persistent Delivery When App Is Killed:** `SatFirebaseMessagingService`, Jetpack `WorkManager` (`BackgroundNotificationWorker`), and `SatBootReceiver` deliver direct/group messages, incoming calls, and **Friend Requests** to dedicated Android Notification Center channels even after the app process is closed or rebooted.

---

## Architecture & Project Structure

The app follows **MVVM** + **Clean Repository Architecture** with reactive Kotlin `StateFlow` pipelines and Jetpack Compose Material 3:

```text
├── .github/workflows/
│   └── release-apk.yml               # Automated Android APK/AAB + Windows EXE publisher
├── docs/                             # GitHub Pages static site, Video Tutorials & web User Manual
│   ├── index.html                    # Landing page, downloads & full app docs
│   ├── manual.html                   # Interactive searchable web User Manual (26 guides)
│   ├── tutorials.html                # Interactive Video Tutorials gallery & chapter jumps
│   ├── tutorials/                    # 6 HD MP4 tutorial videos & poster thumbnails
│   ├── architecture.html             # Architecture, Firestore schema & CI/CD docs
│   ├── privacy.html                  # Privacy Policy (data usage, security, user rights)
│   ├── terms.html                    # Terms of App Service (acceptable use, AI & governance)
│   └── README.md                     # Markdown documentation index
├── windows_app/                      # Companion Windows Desktop client + PyInstaller build
├── app/
│   ├── build.gradle.kts              # Android app build config & dependencies
│   ├── google-services.json          # Firebase client configuration
│   └── src/main/java/com/example/
│       ├── MainActivity.kt           # Edge-to-edge host, App Check init, presence & permissions
│       ├── audio/                    # VoiceRecorderManager & VoicePlayerManager
│       ├── calls/                    # WebRtcCallManager & CallForegroundService
│       ├── data/
│       │   ├── model/                # Firestore models, CallSession, CustomSticker & AvailabilityStatus
│       │   └── repository/           # Auth, User, Chat, SocialFeatures, Call, Invite & SatAi repositories
│       ├── media/                    # StickerGifCatalog
│       ├── notifications/            # SatFirebaseMessagingService, BackgroundNotificationWorker & AppNotificationManager
│       ├── util/                     # App Check init & MediaAttachmentHelper
│       └── ui/
│           ├── components/           # MessageBubble, StickerGifPickerTray, WhatsAppStickerImportDialog, VoiceComposer
│           ├── screens/              # AI, Auth, Calls, Chats, Chat/Details, Contacts, Channels, Communities, Status, Profile, Search, Dialogs, Manual
│           ├── theme/                # Material 3 color scheme & typography
│           └── viewmodel/            # MessengerViewModel
├── firebase-blueprint.json           # Firestore schema & security architecture blueprint
├── firestore.rules                   # Zero-trust Firestore security rules
└── firestore.test.js                 # Node emulator security rule tests
```

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language & Async | Kotlin `2.2.10`, Coroutines & Flow |
| UI Framework | Jetpack Compose (BOM `2024.09.00`), Material Design 3 |
| AI & Grounding | Firebase AI Logic (`firebase-ai`), Firebase App Check, Google Search Grounding |
| Authentication | Firebase Auth, Jetpack `CredentialManager`, Google Identity |
| Cloud Database & Push | Cloud Firestore, Firebase Cloud Messaging (`firebase-messaging`), Jetpack `WorkManager` |
| Calling & Media | Stream WebRTC Android (`stream-webrtc-android`), Coil Compose `2.7.0` + `coil-gif`, Photo Picker |
| Windows Desktop | Python `3.11`, Tkinter desktop UI (`windows_app/`), PyInstaller `--onefile` |
| Testing | JUnit 4, Robolectric `4.16.1`, Compose UI Test, Firebase Auth & Firestore Emulators |

---

## Permissions

| Permission | Usage |
| :--- | :--- |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Real-time Firebase Authentication, Cloud Firestore sync, AI Logic, and WebRTC signaling |
| `POST_NOTIFICATIONS` | Incoming message, call, and friend request alerts in Notification Center (Android 13+) |
| `RECORD_AUDIO` | Runtime permission requested when recording voice clips or placing voice/video calls |
| `CAMERA` | Runtime permission requested only when initiating or accepting video calls |

Image and sticker selection uses the Android Photo Picker (`PickVisualMedia`) / Storage Access Framework (`OpenDocument`) and requires no broad storage permissions.

---

## Verification & Testing

Run both the Firestore security rules suite and Android Robolectric/Compose unit tests locally against the Firebase Emulators:

```bash
# Run Firestore rules tests and Android debug unit tests together
firebase emulators:exec --only auth,firestore --project demo-no-project \
  "node --test firestore.test.js && gradle :app:testDebugUnitTest"
```

---

## Configuration Notes

- **Firebase:** Client configuration is stored in `app/google-services.json` (project `sat-limited`). Deploy rule updates with `firebase deploy --only firestore:rules`.
- **Release Signing:** Configure `KEYSTORE_PATH` (default `my-upload-key.jks`, key alias `upload`), `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables or CI secrets when building a signed release APK/AAB (`gradle :app:assembleRelease :app:bundleRelease`).
- **Secrets:** Environment keys belong in AI Studio's **Secrets** panel (mapped via `.env.example`), never hardcoded in source files.
