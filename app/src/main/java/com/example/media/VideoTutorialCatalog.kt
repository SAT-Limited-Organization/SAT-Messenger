package com.example.media

import androidx.annotation.RawRes
import com.example.R

data class TutorialChapter(
    val timestampSeconds: Int,
    val timeLabel: String,
    val stepTitle: String,
    val summary: String,
    val tip: String
)

data class VideoTutorialItem(
    val id: String,
    val title: String,
    val category: String,
    val badge: String,
    val durationSeconds: Int,
    val durationLabel: String,
    val summary: String,
    @param:RawRes val rawResId: Int,
    val rawResName: String,
    val repoVideoRelativePath: String,
    val chapters: List<TutorialChapter>
)

object VideoTutorialCatalog {

    val tutorials: List<VideoTutorialItem> = listOf(
        VideoTutorialItem(
            id = "getting_started",
            title = "Getting Started, Sign-In & Navigation",
            category = "Getting Started",
            badge = "Essential",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Sign in securely with Google Credential Manager, navigate all 6 bottom tabs, and open the App Manual & Video Tutorials anytime.",
            rawResId = R.raw.tut_getting_started,
            rawResName = "tut_getting_started",
            repoVideoRelativePath = "docs/tutorials/01_getting_started_and_navigation.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Google Sign-In",
                    summary = "Tap Continue with Google on the Sign-In screen. Credential Manager syncs your Cloud Firestore profile, handle, and avatar automatically.",
                    tip = "Tap 'App Manual & Video Tutorials' before signing in anytime."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. Home Navigation",
                    summary = "Switch between Chats, Updates, Communities, Calls, Contacts, and Profile from the bottom navigation bar with live unread badges.",
                    tip = "On tablets and foldables, tabs adapt into a Navigation Rail."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. Search & Quick AI",
                    summary = "Use 'Ask SAT Limited AI or Search' at the top of Chats, or tap the glowing AI button above the emerald '+' button for instant help.",
                    tip = "Zero-trust Google Auth keeps every workspace private."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. Help & Tutorials",
                    summary = "Open the Profile tab or top menu anytime to search the 25-topic Manual and watch offline step-by-step Video Tutorials.",
                    tip = "All tutorial videos play offline directly inside SAT Messenger."
                )
            )
        ),
        VideoTutorialItem(
            id = "chats_ai_themes",
            title = "Chats, SAT Limited AI & Chat Themes",
            category = "Messaging & AI",
            badge = "AI + Themes",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Start 1-on-1 or self-chats via '+', ask SAT Limited AI with Smart/Fast/Reasoning + Google Search, and customize Chat Themes & message animations.",
            rawResId = R.raw.tut_chats_ai_themes,
            rawResName = "tut_chats_ai_themes",
            repoVideoRelativePath = "docs/tutorials/02_chats_ai_and_customization.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Select Contact",
                    summary = "Tap the emerald '+' button to open Select contact. Message any colleague, tap '(You)' for private notes, or start a group/community.",
                    tip = "Long-press any message bubble to react, reply, or copy."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. SAT Limited AI",
                    summary = "Switch AI modes (Smart, Fast, Reasoning) and toggle Google Search grounding for cited live answers, or attach photos via Photo Picker for visual Q&A.",
                    tip = "Powered by Firebase AI Logic & App Check with automatic failover."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. Chat Themes",
                    summary = "Open Chat Theme from any chat menu, Chats ⋮, or Profile. Pick Featured, Nature, or Minimal presets, custom bubble accents, gallery wallpapers, or Use AI.",
                    tip = "Apply a theme to a single conversation or all chats at once."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. Message Animations",
                    summary = "Choose Spring Swoop, Smooth Glide, or Subtle Fade for incoming and outgoing bubbles, paired with live reaction & read-receipt animations.",
                    tip = "Theme & animation preferences save automatically in DataStore."
                )
            )
        ),
        VideoTutorialItem(
            id = "groups_communities",
            title = "Groups, Communities, Admins & Invite Links",
            category = "Collaboration",
            badge = "Admin Tools",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Create flexible Group Rooms & Communities, edit room/community settings as an admin, promote admins, and share or redeem invite links.",
            rawResId = R.raw.tut_groups_communities,
            rawResName = "tut_groups_communities",
            repoVideoRelativePath = "docs/tutorials/03_groups_communities_and_invites.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Create Groups",
                    summary = "Tap '+' > New Group to set a room name, charter, and custom icon. Add 0 or more colleagues now or invite participants later.",
                    tip = "Tap the room header anytime to view Group Info."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. Admin Controls",
                    summary = "Creators and promoted Admins can rename rooms, update descriptions, swap icons, and promote or dismiss other admins.",
                    tip = "Original creators stay protected against demotion."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. Communities",
                    summary = "Create Communities with Announcements, add topic Subgroups anytime, and use admin settings to edit community icon, title, or info.",
                    tip = "Joining a community auto-syncs subgroup access."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. Invite Links",
                    summary = "Generate, copy, or reset secure invite links (satmessenger://invite/code). Members join with one tap from '+' > Join via invite link.",
                    tip = "Admins can revoke or rotate invite codes instantaneously."
                )
            )
        ),
        VideoTutorialItem(
            id = "calls_media",
            title = "Voice/Video Calls, Stickers & Voice Notes",
            category = "Calling & Media",
            badge = "WebRTC + Vault",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Place 1:1, Group & Community voice/video calls, tap animated stickers, sync custom .webp packs via WhatsApp Sticker Vault, and record 90s voice clips.",
            rawResId = R.raw.tut_calls_media,
            rawResName = "tut_calls_media",
            repoVideoRelativePath = "docs/tutorials/04_calls_voice_and_media.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Voice & Video Calls",
                    summary = "Tap Phone or Video inside any direct chat, Group Room, or Community card to ring all members with WebRTC audio & camera controls.",
                    tip = "Tap active 'Join Call' banners to enter ongoing room calls."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. Animated Stickers",
                    summary = "Open the Smiley tray to browse Stickers and animated GIFs. Tap any sticker in chat to trigger interactive bounce & sparkle effects.",
                    tip = "Also insert stickers/GIFs straight from your Android keyboard."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. WhatsApp Vault",
                    summary = "Tap the green WhatsApp chip in the sticker tray to link your phone number, import .webp files, or share packs directly into My Vault.",
                    tip = "Your custom sticker vault syncs across signed-in devices."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. Voice Messages",
                    summary = "Tap the Mic icon in an empty composer to capture voice clips with live waveform bars. Preview, discard, or send with scrub playback.",
                    tip = "All media sharing uses Android's zero-permission Photo Picker."
                )
            )
        ),
        VideoTutorialItem(
            id = "contacts_status",
            title = "Contacts Sync, Live Status & Background Alerts",
            category = "Presence & Alerts",
            badge = "Real-Time",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Discover registered teammates from phone contacts, broadcast live availability, share 24h Status updates, and keep Background Running notifications reliable.",
            rawResId = R.raw.tut_contacts_status,
            rawResName = "tut_contacts_status",
            repoVideoRelativePath = "docs/tutorials/05_contacts_status_and_notifications.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Contacts & Friends",
                    summary = "Filter Contacts by All, Online, Friends, On Device, Requests, or Colleagues. Search by name, @primary/@secondary handle, or phone.",
                    tip = "Tap 'Find' to match registered users in phone contacts."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. Live Availability",
                    summary = "Set Available, Busy, Away, In a Meeting, or Do Not Disturb. Presence updates live across Chats, headers, Contacts, and Profile.",
                    tip = "Offline contacts display their relative Last Seen timestamp."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. 24h Status Stories",
                    summary = "Open the Updates tab to post text, photo, or video Status updates with colored themes and see live viewer counts.",
                    tip = "Status stories expire automatically after 24 hours."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. Background Running",
                    summary = "Enable Background Running in Profile to keep FCM + WorkManager sync active so messages, calls & friend requests notify even when closed.",
                    tip = "Grant battery exemption for uninterrupted delivery."
                )
            )
        ),
        VideoTutorialItem(
            id = "channels_privacy",
            title = "Channels, Privacy Controls & App Updates",
            category = "Broadcast & Security",
            badge = "Compliance",
            durationSeconds = 15,
            durationLabel = "0:15",
            summary = "Subscribe to broadcast Channels, toggle Read Receipts & Last Seen privacy, search & pin important chats, and verify app updates from GitHub Releases.",
            rawResId = R.raw.tut_channels_privacy,
            rawResName = "tut_channels_privacy",
            repoVideoRelativePath = "docs/tutorials/06_channels_privacy_and_updates.mp4",
            chapters = listOf(
                TutorialChapter(
                    timestampSeconds = 0,
                    timeLabel = "0:00",
                    stepTitle = "1. Broadcast Channels",
                    summary = "Open Updates > Channels to subscribe to company broadcasts. Channel admins can post updates, change icons, and delegate admins.",
                    tip = "Share channel invite links so teammates join in one tap."
                ),
                TutorialChapter(
                    timestampSeconds = 4,
                    timeLabel = "0:04",
                    stepTitle = "2. Privacy Controls",
                    summary = "Open Profile > Privacy Controls to toggle Read Receipts and Online / Last Seen visibility, or manage blocked contacts.",
                    tip = "Block or Report inappropriate messages inside any 1:1 menu."
                ),
                TutorialChapter(
                    timestampSeconds = 8,
                    timeLabel = "0:08",
                    stepTitle = "3. In-Chat Search & Pins",
                    summary = "Pin priority chats to the top of your list, and tap Search inside any conversation to jump directly between highlighted matches.",
                    tip = "Deleted placeholders are automatically skipped in search."
                ),
                TutorialChapter(
                    timestampSeconds = 12,
                    timeLabel = "0:12",
                    stepTitle = "4. App Updates & Sync",
                    summary = "Tap Check for Updates in Profile & Settings to compare your installed build against the latest GitHub Release APK or Windows EXE.",
                    tip = "Tracked automatically with SHA-256 verification and Obtainium."
                )
            )
        )
    )

    val categories: List<String> = listOf(
        "All",
        "Getting Started",
        "Messaging & AI",
        "Collaboration",
        "Calling & Media",
        "Presence & Alerts",
        "Broadcast & Security"
    )

    fun filter(query: String, category: String): List<VideoTutorialItem> {
        val normalized = query.trim()
        return tutorials.filter { item ->
            val matchesCategory = category == "All" || item.category == category
            val matchesQuery = normalized.isEmpty() ||
                item.title.contains(normalized, ignoreCase = true) ||
                item.summary.contains(normalized, ignoreCase = true) ||
                item.category.contains(normalized, ignoreCase = true) ||
                item.chapters.any {
                    it.stepTitle.contains(normalized, ignoreCase = true) ||
                        it.summary.contains(normalized, ignoreCase = true)
                }
            matchesCategory && matchesQuery
        }
    }
}
