package com.example.ui.screens.manual

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.screens.legal.TermsOfServiceScreen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.SatElectricBlue
import com.example.ui.theme.SatNavyDark
import com.example.ui.theme.SatOnlineGreen
import com.example.ui.theme.SatTeal

data class ManualSection(
    val id: String,
    val category: String,
    val title: String,
    val icon: ImageVector,
    val summary: String,
    val steps: List<String>,
    val tips: List<String> = emptyList(),
    val badge: String? = null
)

private val MANUAL_SECTIONS = listOf(
    ManualSection(
        id = "sign_in",
        category = "Getting Started",
        title = "Registration & Sign-In (Google)",
        icon = Icons.Default.Lock,
        badge = "Zero-Trust",
        summary = "Register or sign in to SAT Messenger securely using your Google account.",
        steps = listOf(
            "On the Sign-In / Registration screen, tap 'Continue with Google'.",
            "Select your Google account via Android Credential Manager; your profile is automatically created and synced to Cloud Firestore on first sign-in.",
            "Need help before signing in? Tap 'App Manual & User Guide' directly on the Registration / Sign-In screen at any time."
        ),
        tips = listOf(
            "Your display name, @username handle, avatar, and real-time availability sync immediately upon registration.",
            "Anonymous sign-in is disabled to preserve zero-trust security across SAT Limited."
        )
    ),
    ManualSection(
        id = "contacts_and_availability",
        category = "Contacts & Availability",
        title = "Contacts Sync & Real-Time Availability",
        icon = Icons.Default.People,
        badge = "Live Sync",
        summary = "Discover registered SAT Messenger users saved in your phone contacts, send friend requests, and view live availability.",
        steps = listOf(
            "Tap the 'Contacts' tab on the bottom navigation bar to open your live contact directory.",
            "Tap 'Find' on the Device Contacts card to grant Contacts permission and automatically highlight registered SAT Messenger users saved on your phone.",
            "Send friend requests by tapping the Star/Add icon on any user (or from Profile/Search) and accept or decline incoming requests in the Requests filter.",
            "Filter contacts by All, Online, Friends, On Device, Requests, or Colleagues, and search by registered name, @primary/@secondary username, email, phone number, or availability.",
            "Set your own real-time availability at the top ('Available', 'Busy', 'Away', 'In a Meeting', or 'Do Not Disturb')."
        ),
        tips = listOf(
            "Green = Available, Blue = In a Meeting, Amber = Away, Red = Busy / Do Not Disturb, Gray = Offline with relative Last Seen time."
        )
    ),
    ManualSection(
        id = "direct_chats",
        category = "Direct Chats",
        title = "1-on-1 Messaging, Select Contact & Self-Chat",
        icon = Icons.Default.Person,
        badge = "Direct",
        summary = "Start conversations cleanly from the stacked '+' Select contact sheet, including Message yourself (You) and emoji reactions.",
        steps = listOf(
            "Tap the emerald '+' (New Message) button at the bottom-right of Chats to open the full-screen 'Select contact' picker, or use the top 'Ask SAT Limited AI or Search' bar.",
            "Choose any registered user on SAT Messenger, tap your own '(You) Message yourself' row for private notes, or use 'New Group', 'New contact', 'New community', or 'Join via invite link'.",
            "Long-press any message bubble to add an emoji reaction (👍, ❤️, 😂, 😮, 😢, 🙏, 🔥, 🎉, 👏, 🚀) or tap '+' for the extended emoji grid.",
            "Long-press a message to Reply with a quoted snippet, Copy text, or Delete for everyone."
        ),
        tips = listOf(
            "Tap any reaction pill under a message to toggle your own reaction or view everyone who reacted.",
            "Use the top carousel inside a conversation to switch quickly between contacts."
        )
    ),
    ManualSection(
        id = "in_chat_message_search",
        category = "Search & Details",
        title = "In-Chat Message Keyword Search",
        icon = Icons.Default.Search,
        badge = "Filter",
        summary = "Filter and jump directly to matching messages inside any conversation by keyword.",
        steps = listOf(
            "Open any direct or group conversation and tap the Search icon in the top bar (or open ⋮ > Search Messages).",
            "Type any keyword to filter messages by text, sender name, file name, or quoted reply text.",
            "Use the Previous / Next arrows beside the match counter (e.g. 1/4) to jump between highlighted matches.",
            "Tap Clear (✕) to reset the keyword or Close to exit search mode."
        ),
        tips = listOf(
            "Deleted placeholder messages are automatically excluded from search matches."
        )
    ),
    ManualSection(
        id = "voice_video_calling",
        category = "Calling",
        title = "Voice & Video Calling & Call History",
        icon = Icons.Default.Call,
        badge = "1:1 & Group",
        summary = "Place real-time 1-on-1, Group Room, and Community voice and video calls with live audio controls, active Join Call banners, and call logs.",
        steps = listOf(
            "1-on-1 Calls: Tap the Phone or Video icon in any direct chat's top bar, Contact Info, or Contacts row.",
            "Group Room & Community Calls: Open any Group Room header (or tap Call/Video on any Community card) to ring all members at once.",
            "Live Join Banner: If a Group or Community call is already in progress, tap 'Join Call' on the active call banner inside the room or community card.",
            "During a call, toggle Mute, Speakerphone, Camera on/off, or Flip Front/Back camera; use 'Leave Call' to step out of a group/community call while others continue, or 'End Call' to close the session.",
            "Browse and redial all direct, group, and community outgoing, incoming, or missed calls from the Calls tab."
        ),
        tips = listOf(
            "Audio routes automatically for communication mode (earpiece for voice calls, speakerphone for video calls)."
        )
    ),
    ManualSection(
        id = "stickers_gifs_whatsapp",
        category = "Stickers & GIFs",
        title = "Stickers, GIFs & WhatsApp Sticker Vault",
        icon = Icons.Default.EmojiEmotions,
        badge = "Media + Vault",
        summary = "Send built-in stickers, animated GIFs, keyboard IME media, and custom stickers synced via your WhatsApp Sticker Vault phone number.",
        steps = listOf(
            "In any direct or group chat composer, tap the Smiley / Sticker icon to open the Stickers & GIFs tray.",
            "Switch between 'Stickers' and 'GIFs', search by keyword, or filter categories (including 'My Vault'). Tap any item to send immediately.",
            "Tap 'Custom Sticker' or 'Device GIF' to import .webp, .png, or animated .gif files directly via Android's zero-permission Photo/Document Picker, or insert stickers/GIFs straight from your Android keyboard.",
            "Tap the green 'WhatsApp' chip to open WhatsApp Sticker Vault: enter your phone number and tap 'Save Number' + 'Sync Vault' to tie your custom stickers to your account across devices.",
            "Import exported .webp sticker files via 'Import .webp / Sticker Files', or open a sticker pack in WhatsApp / a sticker app > Share > SAT Messenger to save straight into My Vault."
        ),
        tips = listOf(
            "Android sandboxing blocks apps from reading WhatsApp's private folders directly; linking your phone number + Share/Import syncs your stickers cleanly across devices.",
            "Long-press any sticker in My Vault (or tap its trash icon inside the Vault dialog) to delete it."
        )
    ),
    ManualSection(
        id = "voice_messaging",
        category = "Voice Clips",
        title = "Voice Recording & In-Chat Audio Playback",
        icon = Icons.Default.Mic,
        badge = "Audio",
        summary = "Record voice notes directly inside any chat using the device microphone and play them back inline.",
        steps = listOf(
            "When the message box is empty, tap the Microphone icon on the right (or choose 'Record Voice Clip' from the paperclip menu).",
            "Grant the Microphone permission when prompted so SAT Messenger can capture audio.",
            "Watch the live elapsed timer and amplitude bars while recording (up to 90 seconds).",
            "Tap Stop to listen to a preview before sending, Discard to cancel, or Send immediately.",
            "Tap Play/Pause inside any voice message bubble and drag the slider to scrub through the clip."
        ),
        tips = listOf(
            "Typing text in the composer automatically switches the Microphone button into the Send button."
        )
    ),
    ManualSection(
        id = "group_rooms",
        category = "Group Rooms",
        title = "Group Chat Rooms & Admin Settings",
        icon = Icons.Default.Group,
        badge = "Collaborative",
        summary = "Create flexible group rooms, edit room name/charter/icon as an admin, add participants, host group calls, and share invite links.",
        steps = listOf(
            "Tap the '+' button on Chats to open Select contact, then tap 'New Group'.",
            "Enter a room name, optional charter/description, optional group icon, and select 0 or more initial colleagues, then tap 'Create Group'.",
            "Tap the room header to open Group Info: Group Admins see 'Edit Settings' and 'Change Group Icon' to rename the room, update its Topic & Charter, or swap its icon, plus 'Add Participants' anytime.",
            "Use the Phone or Video buttons in the group chat header to start a Group Voice Call or Group Video Call."
        ),
        tips = listOf(
            "Only the group creator or promoted Group Admins can edit room settings, icons, or admin roles (enforced in Cloud Firestore rules)."
        )
    ),
    ManualSection(
        id = "invite_links",
        category = "Invite Links",
        title = "Channel, Group & Community Invite Links",
        icon = Icons.Default.Link,
        badge = "Shareable",
        summary = "Generate, share, revoke, and redeem invite links for Group Rooms, Channels, and Communities.",
        steps = listOf(
            "Open any Group Room, Channel, or Community and tap its Share Invite Link action.",
            "Copy the invite code or share URL (e.g. satmessenger.app/invite/...) directly to colleagues.",
            "Admins can tap 'Reset Link' at any time to revoke the old code and issue a fresh one.",
            "To join via a link, tap the Link icon in the Chats top bar, paste the code or URL, preview the destination, and tap Join."
        ),
        tips = listOf(
            "Deep links (satmessenger://invite/...) automatically open the Join Invite dialog once signed in."
        )
    ),
    ManualSection(
        id = "broadcast_channels",
        category = "Channels",
        title = "Flexible Broadcast Channels",
        icon = Icons.Default.Campaign,
        badge = "Flexible",
        summary = "Create public or invite-only channels with customizable posting and reaction permissions.",
        steps = listOf(
            "Open the 'Updates' tab and select 'Channels'.",
            "Tap the megaphone FAB to create a channel with a custom Category (e.g. Engineering, Operations, Alerts).",
            "Configure flexibility toggles: Public vs Private (invite-only), Allow Follower Posts, and Allow Reactions.",
            "Channel admins can update channel settings or delete the channel anytime from the channel header."
        ),
        tips = listOf(
            "Follower counts and broadcast posts sync live across the organization in Cloud Firestore."
        )
    ),
    ManualSection(
        id = "whatsapp_communities",
        category = "Communities",
        title = "Communities, Subgroups & Settings",
        icon = Icons.Default.Groups,
        badge = "Enterprise",
        summary = "Organize departmental subgroup rooms and an announcements hub under one community with admin settings and community-wide calling.",
        steps = listOf(
            "Tap 'Communities' on the bottom bar (or '+' > 'New community' from Chats) to start a community hub with subgroup rooms.",
            "Community Admins see the Settings gear icon and Camera icon on the community card to edit Community Name, Description, Icon, or Manage Admins.",
            "Admins can tap 'Add Subgroup' on any community card to create and link new subgroup rooms at any time.",
            "Tap '📢 Announcements' to broadcast team-wide notices, or tap Voice Call / Video Call on the community card to start a Community Call."
        ),
        tips = listOf(
            "When a Community Voice or Video Call is active, any member can tap 'Join Call' right from the community card."
        )
    ),
    ManualSection(
        id = "sat_limited_ai",
        category = "SAT Limited AI",
        title = "SAT Limited AI Assistant",
        icon = Icons.Default.AutoAwesome,
        badge = "AI + App Check",
        summary = "Launch SAT Limited AI from the stacked AI button above '+' or the search bar for Smart, Fast, or Reasoning modes, web grounding, and photo Q&A.",
        steps = listOf(
            "Tap the floating SAT Limited AI button stacked directly above '+' on Chats, or tap 'AI' inside the 'Ask SAT Limited AI or Search' bar.",
            "Choose a response mode: Smart (balanced + search), Fast (low-latency), or Reasoning (deep technical analysis).",
            "Toggle 'Google Search' to ground answers with live web queries and clickable source citation links, or attach a photo for visual analysis.",
            "If an error banner appears (e.g. 'App Check verification failed / Firebase App Check token is invalid'), ensure Google Play Services is enabled and updated, verify automatic Date & Time is turned on, make sure you are running the latest registered build (v${BuildConfig.VERSION_NAME}), and tap 'Retry'."
        ),
        tips = listOf(
            "All requests to SAT Limited AI are protected with Firebase App Check attestation and require zero manual API keys.",
            "Long-running Smart or Reasoning prompts automatically fail over to Fast mode on transient timeouts or quota limits (never bypassing App Check security)."
        )
    ),
    ManualSection(
        id = "admin_roles_governance",
        category = "Admin Controls",
        title = "Admin Permissions in Groups, Channels & Communities",
        icon = Icons.Default.AdminPanelSettings,
        badge = "Governance",
        summary = "Promote trusted members to Admins and control who can edit Group Room, Channel, and Community settings.",
        steps = listOf(
            "Group Rooms: Open Group Info or tap the Participants icon in the chat header to 'Make Admin' or 'Dismiss'. Only Admins see and can use 'Edit Settings' (name, topic/charter) and 'Change Group Icon'.",
            "Channels: Open a channel as an admin and tap the Admin shield or Settings icon in the top bar to edit channel rules or promote admins.",
            "Communities: Admins see the Settings gear and Icon buttons on the community card to edit Community Name, Description, Icon, Add Subgroup, or Manage Community Admins."
        ),
        tips = listOf(
            "Creators remain protected from demotion, and Cloud Firestore security rules enforce admin permissions server-side."
        )
    ),
    ManualSection(
        id = "whatsapp_status",
        category = "Status & Updates",
        title = "24-Hour Status Updates",
        icon = Icons.Default.DonutLarge,
        badge = "Stories",
        summary = "Share text, photos, or short videos as status stories that automatically expire after 24 hours.",
        steps = listOf(
            "Open the 'Updates' tab and stay on 'Status'.",
            "Tap '+' under My Status, then pick a Photo or Video from your gallery via the Photo Picker, or paste a media URL and choose a background color.",
            "Tap any contact's status update to view images or play shared video clips with inline reply support."
        ),
        tips = listOf(
            "Contacts with active statuses show a green ring around their avatar in Chats."
        )
    ),
    ManualSection(
        id = "media_sharing",
        category = "Media & Files",
        title = "Photos, Media & Document Sharing",
        icon = Icons.Default.AttachFile,
        badge = "Zero-Permission",
        summary = "Share photos, short video clips, and documents securely using Android's zero-permission Photo Picker & Storage Access Framework.",
        steps = listOf(
            "Tap the Image icon in the chat composer (or the paperclip icon > 'Photo & Video' or 'Document & Files').",
            "Pick photos/videos via Photo Picker (PickVisualMedia) or documents via Storage Access Framework (OpenDocument), add an optional caption, and tap Send.",
            "Tap any image or video card inside a conversation to open the full-screen viewer/player, or browse shared items under Contact / Group Info."
        ),
        tips = listOf(
            "Photos are compressed automatically and clips/files work without broad device storage permissions."
        )
    ),
    ManualSection(
        id = "realtime_typing",
        category = "Real-Time & Receipts",
        title = "Live Presence & Typing Indicators",
        icon = Icons.Default.Sync,
        badge = "Instant",
        summary = "Real-time active indicators and animated typing bubbles powered by Firestore listeners.",
        steps = listOf(
            "Presence automatically syncs when you open, background, or change availability in SAT Messenger.",
            "When someone types in a chat, the header displays who is typing alongside an animated 3-dot bubble."
        ),
        tips = listOf(
            "Group rooms display multiple concurrent typers cleanly in the subtitle."
        )
    ),
    ManualSection(
        id = "read_receipts",
        category = "Real-Time & Receipts",
        title = "Read Receipts & Seen Tracking",
        icon = Icons.Default.DoneAll,
        badge = "Verified",
        summary = "Track sent, delivered, and read status ticks across direct and group conversations.",
        steps = listOf(
            "Single check = sent to Firestore; double check = delivered; teal double check = read.",
            "Long-press your outgoing message to see how many participants have read it."
        ),
        tips = listOf(
            "Disable Read Receipts anytime in Profile > Privacy Controls."
        )
    ),
    ManualSection(
        id = "system_notifications",
        category = "Notifications & Badges",
        title = "Phone Notification Center, FCM & Background Running",
        icon = Icons.Default.NotificationsActive,
        badge = "Live + FCM",
        summary = "Keep SAT Messenger running in the background with real-time foreground sync, FCM push alerts, and WorkManager catch-up even when minimized or closed.",
        steps = listOf(
            "Allow notification permission when prompted (or enable it from the Chats banner or Profile > Notification Center).",
            "Open Profile & Settings > Notification Center and keep 'Run in Background' enabled so SAT Messenger stays connected in real time via a quiet Foreground Connection Service paired with FCM and WorkManager.",
            "Tap 'Battery Settings' in Profile & Settings if your phone's battery saver pauses background alerts so you can allow unrestricted background usage.",
            "Use 'Sync FCM' or 'Send Test Notification' anytime to verify your device push token and Notification Center alerts."
        ),
        tips = listOf(
            "Tap 'Pause' directly on the background sync notification or toggle 'Run in Background' off anytime; unread counts update live and deep-link straight into the conversation or call."
        )
    ),
    ManualSection(
        id = "search_and_contact_details",
        category = "Search & Details",
        title = "Global Search, Usernames & Contact Info",
        icon = Icons.Default.Phone,
        badge = "Directory",
        summary = "Search registered users by Registered Name, Email, Phone Number, Primary Username, or Secondary Username.",
        steps = listOf(
            "Your Primary Username comes automatically from the part of your email before '@'.",
            "In Profile & Settings > SAT Messenger Usernames, claim any unpicked Secondary Username. Once set, you can change it up to 3 times on an active change day, followed by a 10-day cooldown.",
            "Tap the person-search icon in the Chats top bar (or use Contacts / New Chat) to search by name, email, phone number, primary @username, or secondary @username.",
            "Inside any chat, tap the top bar title to open Contact / Group Info with copyable email/phone, shared media, and chat management."
        ),
        tips = listOf(
            "Keep your phone number updated in Profile > Profile Details so device contact discovery can match you."
        )
    ),
    ManualSection(
        id = "appearance_and_theme",
        category = "Appearance & Theme",
        title = "Dark Mode, Light Mode & Theme Preferences",
        icon = Icons.Default.Palette,
        badge = "Personalization",
        summary = "Switch between System Default, Light Mode, and Dark Mode anytime with local DataStore persistence.",
        steps = listOf(
            "Open the 'Profile' tab (or Profile & Settings).",
            "Scroll to 'Appearance & Theme' and choose 'System', 'Light', or 'Dark'.",
            "Your theme updates instantly across every screen and persists locally on your device."
        ),
        tips = listOf(
            "System mode automatically matches your Android display dark/light schedule."
        )
    ),
    ManualSection(
        id = "chat_management_and_badges",
        category = "Chat Management",
        title = "Pinning Important Chats, Clearing & Deleting",
        icon = Icons.Default.DeleteSweep,
        badge = "Controls",
        summary = "Pin important direct or group conversations to the top of your dashboard, clear history, or delete chats.",
        steps = listOf(
            "Tap the Pin icon on any chat row (or long-press a conversation > 'Pin Chat to Top', or open the ⋮ menu inside a chat) to keep it pinned at the top.",
            "Tap the 'Pinned' filter chip on the Chats screen to view only your pinned important conversations.",
            "Long-press any chat card in the Chats tab (or open the ⋮ menu inside a chat) to Clear Chat History or Delete Chat.",
            "Confirmation dialogs protect against accidental deletion."
        ),
        tips = listOf(
            "Pin states persist across sessions and devices in your private per-user chat session preferences without affecting other participants."
        )
    ),
    ManualSection(
        id = "privacy_security",
        category = "Privacy & Safety",
        title = "Privacy, Blocking & Compliance",
        icon = Icons.Default.Security,
        badge = "Compliance",
        summary = "Control Read Receipts, Last Seen presence, blocked contacts, compliance reports, and account deletion.",
        steps = listOf(
            "Go to Profile > Privacy Controls to toggle Read Receipts and Online & Last Seen Presence.",
            "Inside a 1-on-1 chat menu (⋮), tap Block Contact or Report to SAT Compliance.",
            "Manage blocked users or permanently delete your account from the Profile screen."
        ),
        tips = listOf(
            "Compliance reports are logged securely to a restricted Firestore collection."
        )
    ),
    ManualSection(
        id = "profile_and_entity_icons",
        category = "Icons & Photos",
        title = "Profile, Group, Channel & Community Icons",
        icon = Icons.Default.PhotoCamera,
        badge = "Customization",
        summary = "Customize or remove photos and icons for your Profile, Group Rooms, Channels, and Communities.",
        steps = listOf(
            "Profile Photo: Open Profile & Settings, tap your avatar camera badge or 'Change Photo', and pick any image via the zero-permission Photo Picker (or tap 'Remove' to revert to initials).",
            "Group Room Icon: Pick a group icon while creating a room in '+' > New Group, or open Group Info as a group admin and tap 'Change Group Icon' / 'Remove Icon'.",
            "Channel Icon: Choose a channel icon during creation or open Channel Settings as a channel admin to change or remove it.",
            "Community Icon: Pick an icon when starting a community, or tap the Camera icon button on any community card you admin to change or remove its icon."
        ),
        tips = listOf(
            "Images are compressed automatically and synced across all members in Cloud Firestore without broad storage permissions."
        )
    ),
    ManualSection(
        id = "app_permissions",
        category = "Permissions & Storage",
        title = "App Permissions, Storage & Media Access",
        icon = Icons.Default.Security,
        badge = "Play-Compliant",
        summary = "Review and manage permissions for Storage & Media, Contacts, Microphone, Notifications, and Network sync.",
        steps = listOf(
            "Storage & Media (Zero-Permission): Photo, video, icon, and document picking use Android's official Photo Picker and Storage Access Framework (OpenDocument) without requiring broad storage permissions.",
            "Contacts (READ_CONTACTS): Requested only when scanning phone contacts in Contacts or Find Friends to highlight registered colleagues.",
            "Microphone (RECORD_AUDIO): Requested when recording voice notes or starting voice/video calls.",
            "Camera (CAMERA): Requested only when initiating or accepting a peer-to-peer video call.",
            "Notifications (POST_NOTIFICATIONS): Requested on Android 13+ so incoming messages and incoming calls appear in your Notification Center.",
            "Open Profile & Settings > App Permissions & Media Access anytime to check status badges, grant missing permissions together, or open Android App Settings."
        ),
        tips = listOf(
            "INTERNET, MODIFY_AUDIO_SETTINGS, and ACCESS_NETWORK_STATE operate automatically at install time for real-time sync and call audio routing."
        )
    ),
    ManualSection(
        id = "downloads_and_updates",
        category = "Downloads & Updates",
        title = "Downloads, Updates & Cross-Platform Packages",
        icon = Icons.Default.Download,
        badge = "Android & Windows",
        summary = "Install SAT Messenger on Android (APK/AAB) or Windows Desktop (.exe) from GitHub Releases, Obtainium, or verified mirrors and check updates in-app.",
        steps = listOf(
            "Download Android packages (sat-messenger-release.apk / sat-messenger-debug.apk / .aab) or the Windows Desktop client (sat-messenger-windows.exe) directly from GitHub Releases.",
            "When sideloading an APK on Android outside an app store, enable 'Install unknown apps' for your browser or file manager when prompted.",
            "Track automatic Android updates via Obtainium by adding the GitHub repository URL, and verify downloaded packages against SHA256SUMS.txt.",
            "Check your currently installed version (v${BuildConfig.VERSION_NAME}, Build ${BuildConfig.VERSION_CODE}) or tap 'Check for Updates' anytime inside Profile & Settings > App Updates."
        ),
        tips = listOf(
            "Keep the same signing keystore across upgrades so Android installs updates cleanly without uninstalling existing local data."
        )
    ),
    ManualSection(
        id = "video_tutorials",
        category = "Video Tutorials",
        title = "Offline Video Tutorials & Walkthroughs",
        icon = Icons.Default.OndemandVideo,
        badge = "6 Videos",
        summary = "Watch step-by-step video walkthroughs for Sign-In, SAT Limited AI, Chat Themes, Groups & Admins, Calling, Stickers & Privacy directly inside the app or on GitHub Pages.",
        steps = listOf(
            "Tap 'Watch Video Tutorials' at the top of this Manual, on the Sign-In screen, inside Chats ⋮ > Video Tutorials, or in Profile & Settings.",
            "Choose any of the 6 offline HD guides (Getting Started, AI & Themes, Groups & Admins, Calls & Stickers, Contacts & Alerts, Channels & Privacy).",
            "Tap chapter jump pills (0:00, 0:04, 0:08, 0:12) to jump straight to any feature step, toggle 1.0x/1.25x/1.5x speed, or switch to fullscreen."
        ),
        tips = listOf(
            "All 6 tutorial videos are bundled offline inside SAT Messenger and also published in the repository under docs/tutorials/."
        )
    ),
    ManualSection(
        id = "terms_of_service",
        category = "Privacy & Safety",
        title = "Terms of App Service & Acceptable Use",
        icon = Icons.Default.Gavel,
        badge = "Governance",
        summary = "Review account rules, acceptable messaging conduct, admin governance authority, SAT Limited AI disclaimers, and liability terms.",
        steps = listOf(
            "Tap 'Read Terms of App Service' in this Manual, on the Sign-In screen, in Chats ⋮ > Terms of App Service, or inside Profile & Settings.",
            "Review clauses covering Google Sign-In, @username policies, group/community admin roles, SAT Limited AI usage, media licensing, and account deletion.",
            "Tap 'Acknowledge Terms' inside the Terms screen to record your local acceptance for the installed app version."
        ),
        tips = listOf(
            "Terms of App Service are also published alongside the Privacy Policy in docs/terms.html."
        )
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppManualScreen(
    onBack: () -> Unit,
    onOpenVideoTutorials: (() -> Unit)? = null,
    onOpenTermsOfService: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showInlineTutorials by remember { mutableStateOf(false) }
    var showInlineTerms by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf(
        "All",
        "Getting Started",
        "SAT Limited AI",
        "Contacts & Availability",
        "Direct Chats",
        "Calling",
        "Stickers & GIFs",
        "Voice Clips",
        "Group Rooms",
        "Admin Controls",
        "Invite Links",
        "Channels",
        "Communities",
        "Status & Updates",
        "Media & Files",
        "Icons & Photos",
        "Notifications & Badges",
        "Search & Details",
        "Appearance & Theme",
        "Chat Management",
        "Real-Time & Receipts",
        "Privacy & Safety",
        "Permissions & Storage",
        "Downloads & Updates",
        "Video Tutorials"
    )

    val filteredSections = remember(searchQuery, selectedCategory) {
        MANUAL_SECTIONS.filter { section ->
            val matchesCategory = selectedCategory == "All" || section.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                section.title.contains(searchQuery, ignoreCase = true) ||
                section.summary.contains(searchQuery, ignoreCase = true) ||
                section.steps.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCategory && matchesQuery
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("manual_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(SatElectricBlue, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Help,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "SAT Messenger Manual",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Official User Guide & Reference",
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 800.dp)
                    .padding(horizontal = 16.dp)
                    .testTag("manual_lazy_column"),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
            item {
                // Header Banner
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = SatNavyDark
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(SatOnlineGreen, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SAT LIMITED ENTERPRISE PLATFORM",
                                style = MaterialTheme.typography.labelSmall,
                                color = SatTeal,
                                letterSpacing = 1.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "How to Use SAT Messenger",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SatTeal.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SatTeal,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("manual_app_version_text")
                                )
                            }
                            com.example.ui.components.BetaVersionBadge()
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Everything you need to know about Google sign-in, SAT Limited AI & App Check, 1-on-1/Group/Community voice & video calls, Stickers, GIFs & WhatsApp Sticker Vault, FCM background notifications, live contact availability, groups, communities, theme controls, and cross-platform downloads.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick Launch Video Tutorials Card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = SatElectricBlue.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (onOpenVideoTutorials != null) {
                                onOpenVideoTutorials()
                            } else {
                                showInlineTutorials = true
                            }
                        }
                        .testTag("manual_open_video_tutorials_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(SatElectricBlue, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircleFilled,
                                contentDescription = "Watch Video Tutorials",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Watch Video Tutorials (6 Offline Guides)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Step-by-step interactive walkthroughs with chapter jumps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Launch Terms of App Service Card
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = SatTeal.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (onOpenTermsOfService != null) {
                                onOpenTermsOfService()
                            } else {
                                showInlineTerms = true
                            }
                        }
                        .testTag("manual_open_terms_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(SatTeal, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = "Terms of App Service",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Terms of App Service",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Service agreement, AI disclaimers, admin governance & user conduct",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Search field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search instructions, features, or tips...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SatElectricBlue
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_search_field")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Category Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(categories) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SatElectricBlue,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            if (filteredSections.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No manual topics match \"$searchQuery\"",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Try searching for 'group', 'receipts', 'sign-in', or select 'All'.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSections, key = { it.id }) { section ->
                    ManualSectionCard(section = section)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            }
        }
    }

    if (showInlineTutorials) {
        Dialog(
            onDismissRequest = { showInlineTutorials = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            VideoTutorialsScreen(
                onBack = { showInlineTutorials = false },
                onOpenManual = { showInlineTutorials = false }
            )
        }
    }

    if (showInlineTerms) {
        Dialog(
            onDismissRequest = { showInlineTerms = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            TermsOfServiceScreen(
                onBack = { showInlineTerms = false },
                onOpenManual = { showInlineTerms = false }
            )
        }
    }
}

@Composable
private fun ManualSectionCard(section: ManualSection) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded }
            .testTag("manual_card_${section.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SatElectricBlue.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        tint = SatElectricBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        section.badge?.let { badgeText ->
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SatTeal.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SatTeal,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = section.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = section.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Step-by-Step Instructions:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    section.steps.forEachIndexed { index, step ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(SatElectricBlue, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                lineHeight = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (section.tips.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SatTeal.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SatTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Enterprise Tip:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SatTeal
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                section.tips.forEach { tip ->
                                    Text(
                                        text = "• $tip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
