#!/usr/bin/env python3
"""
Generate SAT Messenger Video Tutorials (.mp4) for both:
  - Repository GitHub Pages documentation: docs/tutorials/*.mp4
  - Android in-app offline raw resources: app/src/main/res/raw/*.mp4

Requires: ImageMagick (`convert`) and `ffmpeg`.
"""

import os
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DOCS_VIDEOS_DIR = ROOT / "docs" / "tutorials"
DOCS_POSTERS_DIR = DOCS_VIDEOS_DIR / "posters"
ANDROID_RAW_DIR = ROOT / "app" / "src" / "main" / "res" / "raw"

FONT_BOLD = "DejaVu-Sans-Bold"
FONT_REG = "DejaVu-Sans"

# 6 Comprehensive SAT Messenger Video Tutorials
# Each tutorial has 4 chapters (4.0s each, 0.4s xfade overlap => 14.8s total)
TUTORIALS = [
    {
        "raw_name": "tut_getting_started",
        "repo_filename": "01_getting_started_and_navigation.mp4",
        "title": "Getting Started, Sign-In & Navigation",
        "category": "Getting Started",
        "badge": "Essential",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Google Sign-In",
                "headline": "Continue securely with Google",
                "body": "Tap Continue with Google on the Sign-In screen.\nCredential Manager syncs your Cloud Firestore\nprofile, handle, and avatar automatically.",
                "tip": "Tap 'App Manual & Video Tutorials' before signing in anytime.",
                "screen": "signin",
                "focus": (78, 300, 302, 348),
            },
            {
                "time": "0:04",
                "step": "2. Home Navigation",
                "headline": "Navigate across 6 core tabs",
                "body": "Switch between Chats, Updates, Communities,\nCalls, Contacts, and Profile from the bottom\nnavigation bar with live unread badges.",
                "tip": "On tablets and foldables, tabs adapt into a Navigation Rail.",
                "screen": "chats",
                "focus": (62, 424, 318, 468),
            },
            {
                "time": "0:08",
                "step": "3. Search & Quick AI",
                "headline": "Search chats or launch SAT AI",
                "body": "Use 'Ask SAT Limited AI or Search' at the top\nof Chats, or tap the glowing AI button above\nthe emerald '+' button for instant help.",
                "tip": "Zero-trust Google Auth keeps every workspace private.",
                "screen": "chats_ai",
                "focus": (262, 306, 312, 354),
            },
            {
                "time": "0:12",
                "step": "4. Help & Tutorials",
                "headline": "Open Manual & Video Guides",
                "body": "Open the Profile tab or top menu anytime to\nsearch the 25-topic Manual and watch offline\nstep-by-step Video Tutorials.",
                "tip": "All tutorial videos play offline directly inside SAT Messenger.",
                "screen": "profile",
                "focus": (76, 224, 304, 270),
            },
        ],
    },
    {
        "raw_name": "tut_chats_ai_themes",
        "repo_filename": "02_chats_ai_and_customization.mp4",
        "title": "Chats, SAT Limited AI & Chat Themes",
        "category": "Messaging & AI",
        "badge": "AI + Themes",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Select Contact",
                "headline": "Start 1-on-1 or self-chats",
                "body": "Tap the emerald '+' button to open Select\ncontact. Message any colleague, tap '(You)'\nfor private notes, or start a group/community.",
                "tip": "Long-press any message bubble to react, reply, or copy.",
                "screen": "select_contact",
                "focus": (76, 336, 304, 386),
            },
            {
                "time": "0:04",
                "step": "2. SAT Limited AI",
                "headline": "Smart, Fast & Reasoning modes",
                "body": "Switch AI modes and toggle Google Search\ngrounding for cited live answers, or attach\nphotos via Photo Picker for visual Q&A.",
                "tip": "Powered by Firebase AI Logic & App Check with auto failover.",
                "screen": "sat_ai",
                "focus": (76, 152, 304, 194),
            },
            {
                "time": "0:08",
                "step": "3. Chat Themes",
                "headline": "Featured, Nature & Minimal themes",
                "body": "Open Chat Theme from any chat menu, Chats ⋮,\nor Profile. Pick curated themes, custom\nbubble accents, gallery wallpapers, or Use AI.",
                "tip": "Apply a theme to one conversation or all chats at once.",
                "screen": "chat_theme",
                "focus": (76, 206, 304, 316),
            },
            {
                "time": "0:12",
                "step": "4. Message Animations",
                "headline": "Pick your animation motion",
                "body": "Choose Spring Swoop, Smooth Glide, or Subtle\nFade for incoming and outgoing bubbles,\npaired with live reaction & receipt animations.",
                "tip": "Theme & animation preferences save automatically in DataStore.",
                "screen": "chat_theme_anim",
                "focus": (76, 336, 304, 412),
            },
        ],
    },
    {
        "raw_name": "tut_groups_communities",
        "repo_filename": "03_groups_communities_and_invites.mp4",
        "title": "Groups, Communities, Admins & Invite Links",
        "category": "Collaboration",
        "badge": "Admin Tools",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Create Groups",
                "headline": "Launch flexible Group Rooms",
                "body": "Tap '+' > New Group to set a room name,\ncharter, and custom icon. Add 0 or more\ncolleagues now or invite participants later.",
                "tip": "Tap the room header anytime to view Group Info.",
                "screen": "group_info",
                "focus": (76, 154, 304, 210),
            },
            {
                "time": "0:04",
                "step": "2. Admin Controls",
                "headline": "Edit settings & promote Admins",
                "body": "Creators and promoted Admins can rename\nrooms, update descriptions, swap icons,\nand promote or dismiss other admins.",
                "tip": "Original creators stay protected against demotion.",
                "screen": "group_info",
                "focus": (76, 224, 304, 282),
            },
            {
                "time": "0:08",
                "step": "3. Communities",
                "headline": "Organize Subgroups & Notices",
                "body": "Create Communities with Announcements,\nadd topic Subgroups anytime, and use admin\nsettings to edit community icon, title, or info.",
                "tip": "Joining a community auto-syncs subgroup access.",
                "screen": "communities",
                "focus": (76, 198, 304, 266),
            },
            {
                "time": "0:12",
                "step": "4. Invite Links",
                "headline": "Share & redeem invite codes",
                "body": "Generate, copy, or reset secure invite links\n(satmessenger://invite/code). Members join\nwith one tap from '+' > Join via invite link.",
                "tip": "Admins can revoke or rotate invite codes instantaneously.",
                "screen": "invite",
                "focus": (76, 286, 304, 344),
            },
        ],
    },
    {
        "raw_name": "tut_calls_media",
        "repo_filename": "04_calls_voice_and_media.mp4",
        "title": "Voice/Video Calls, Stickers & Voice Notes",
        "category": "Calling & Media",
        "badge": "WebRTC + Vault",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Voice & Video Calls",
                "headline": "1:1, Group & Community calling",
                "body": "Tap Phone or Video inside any direct chat,\nGroup Room, or Community card to ring all\nmembers with WebRTC audio & camera controls.",
                "tip": "Tap active 'Join Call' banners to enter ongoing room calls.",
                "screen": "call_screen",
                "focus": (76, 346, 304, 412),
            },
            {
                "time": "0:04",
                "step": "2. Animated Stickers",
                "headline": "Send built-in & tapped stickers",
                "body": "Open the Smiley tray to browse Stickers and\nanimated GIFs. Tap any sticker in chat to\ntrigger interactive bounce & sparkle effects.",
                "tip": "Also insert stickers/GIFs straight from your Android keyboard.",
                "screen": "sticker_tray",
                "focus": (76, 250, 304, 368),
            },
            {
                "time": "0:08",
                "step": "3. WhatsApp Vault",
                "headline": "Sync custom .webp stickers",
                "body": "Tap the green WhatsApp chip in the sticker\ntray to link your phone number, import .webp\nfiles, or share packs directly into My Vault.",
                "tip": "Your custom sticker vault syncs across signed-in devices.",
                "screen": "sticker_tray",
                "focus": (76, 200, 198, 242),
            },
            {
                "time": "0:12",
                "step": "4. Voice Messages",
                "headline": "Record up to 90s voice notes",
                "body": "Tap the Mic icon in an empty composer to\ncapture voice clips with live waveform bars.\nPreview, discard, or send with scrub playback.",
                "tip": "All media sharing uses Android's zero-permission Photo Picker.",
                "screen": "voice_chat",
                "focus": (76, 368, 304, 416),
            },
        ],
    },
    {
        "raw_name": "tut_contacts_status",
        "repo_filename": "05_contacts_status_and_notifications.mp4",
        "title": "Contacts Sync, Live Status & Background Alerts",
        "category": "Presence & Alerts",
        "badge": "Real-Time",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Contacts & Friends",
                "headline": "Discover teammates & friends",
                "body": "Filter Contacts by All, Online, Friends, On\nDevice, Requests, or Colleagues. Search by\nname, @primary/@secondary handle, or phone.",
                "tip": "Tap 'Find' to match registered users in phone contacts.",
                "screen": "contacts",
                "focus": (76, 178, 304, 232),
            },
            {
                "time": "0:04",
                "step": "2. Live Availability",
                "headline": "Broadcast real-time presence",
                "body": "Set Available, Busy, Away, In a Meeting, or\nDo Not Disturb. Presence updates live across\nChats, headers, Contacts, and Profile.",
                "tip": "Offline contacts display their relative Last Seen timestamp.",
                "screen": "contacts",
                "focus": (76, 242, 304, 304),
            },
            {
                "time": "0:08",
                "step": "3. 24h Status Stories",
                "headline": "Share Updates for 24 hours",
                "body": "Open the Updates tab to post text, photo,\nor video Status updates with colored themes\nand see live viewer counts.",
                "tip": "Status stories expire automatically after 24 hours.",
                "screen": "updates",
                "focus": (76, 160, 304, 274),
            },
            {
                "time": "0:12",
                "step": "4. Background Running",
                "headline": "Reliable background alerts",
                "body": "Enable Background Running in Profile to keep\nFCM + WorkManager sync active so messages,\ncalls & friend requests notify even when closed.",
                "tip": "Grant battery exemption for uninterrupted delivery.",
                "screen": "profile_bg",
                "focus": (76, 284, 304, 356),
            },
        ],
    },
    {
        "raw_name": "tut_channels_privacy",
        "repo_filename": "06_channels_privacy_and_updates.mp4",
        "title": "Channels, Privacy Controls & App Updates",
        "category": "Broadcast & Security",
        "badge": "Compliance",
        "chapters": [
            {
                "time": "0:00",
                "step": "1. Broadcast Channels",
                "headline": "Share official announcements",
                "body": "Open Updates > Channels to subscribe to\ncompany broadcasts. Channel admins can post\nupdates, change icons, and delegate admins.",
                "tip": "Share channel invite links so teammates join in one tap.",
                "screen": "channels",
                "focus": (76, 180, 304, 272),
            },
            {
                "time": "0:04",
                "step": "2. Privacy Controls",
                "headline": "Control receipts & Last Seen",
                "body": "Open Profile > Privacy Controls to toggle\nRead Receipts and Online / Last Seen\nvisibility, or manage blocked contacts.",
                "tip": "Block or Report inappropriate messages inside any 1:1 menu.",
                "screen": "profile",
                "focus": (76, 282, 304, 344),
            },
            {
                "time": "0:08",
                "step": "3. In-Chat Search & Pins",
                "headline": "Pin chats & search keywords",
                "body": "Pin priority chats to the top of your list,\nand tap Search inside any conversation to\njump directly between highlighted matches.",
                "tip": "Deleted placeholders are automatically skipped in search.",
                "screen": "chats",
                "focus": (76, 176, 304, 232),
            },
            {
                "time": "0:12",
                "step": "4. App Updates & Sync",
                "headline": "Check releases inside Profile",
                "body": "Tap Check for Updates in Profile & Settings\nto compare your installed build against the\nlatest GitHub Release APK or Windows EXE.",
                "tip": "Tracked automatically with SHA-256 verification and Obtainium.",
                "screen": "profile_bg",
                "focus": (76, 196, 304, 268),
            },
        ],
    },
]


def draw_phone_ui_commands(screen: str):
    """Return ImageMagick -draw commands for a recognizable SAT Messenger phone screen inside (66, 86) -> (314, 474)."""
    cmds = []
    # Phone outer shell & screen
    cmds += [
        '-fill "#0f172a" -stroke "#294063" -strokewidth 3 -draw "roundrectangle 62,74 318,482 26,26"',
        '-fill "#0b1322" -stroke none -draw "roundrectangle 68,84 312,472 20,20"',
        # Camera speaker notch
        '-fill "#1e293b" -draw "roundrectangle 162,90 218,96 3,3"',
        # Top app bar inside phone
        '-fill "#111c33" -draw "rectangle 68,104 312,138"',
    ]

    if screen in ("signin",):
        cmds += [
            '-fill "#0066ff" -draw "roundrectangle 154,158 226,230 18,18"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 24 -annotate +167+203 "SAT"',
            '-fill "#f8fafc" -font DejaVu-Sans-Bold -pointsize 14 -annotate +122+254 "SAT Messenger"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 10 -annotate +108+272 "Enterprise Cloud Sync"',
            '-fill "#ffffff" -draw "roundrectangle 84,306 296,342 12,12"',
            '-fill "#0f172a" -font DejaVu-Sans-Bold -pointsize 11 -annotate +120+329 "Continue with Google"',
            '-fill "#1e293b" -draw "roundrectangle 84,358 296,392 12,12"',
            '-fill "#00d4b2" -font DejaVu-Sans-Bold -pointsize 10 -annotate +104+379 "App Manual & Video Tutorials"',
        ]
    elif screen in ("chats", "chats_ai"):
        cmds += [
            '-fill "#10b981" -font DejaVu-Sans-Bold -pointsize 13 -annotate +82+127 "SAT Messenger"',
            '-fill "#1e293b" -draw "roundrectangle 80,146 300,170 12,12"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 9 -annotate +94+162 "Ask SAT Limited AI or Search"',
            # Chat rows
            '-fill "#14243b" -draw "roundrectangle 80,180 300,226 10,10"',
            '-fill "#0066ff" -draw "circle 102,203 116,203"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +124+199 "Engineering Ops"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 9 -annotate +124+214 "Pinned • Ready for rollout"',
            '-fill "#14243b" -draw "roundrectangle 80,234 300,280 10,10"',
            '-fill "#00d4b2" -draw "circle 102,257 116,257"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +124+253 "Teshma • Available"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 9 -annotate +124+268 "✓✓ Let\'s review the demo"',
            '-fill "#14243b" -draw "roundrectangle 80,288 300,334 10,10"',
            '-fill "#f59e0b" -draw "circle 102,311 116,311"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +124+307 "Official SAT Limited"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 9 -annotate +124+322 "Community Announcement"',
            # Stacked AI + Emerald FAB
            '-fill "#f1f5f9" -draw "roundrectangle 268,312 306,350 12,12"',
            '-fill "#4f46e5" -font DejaVu-Sans-Bold -pointsize 13 -annotate +278+336 "AI"',
            '-fill "#10b981" -draw "roundrectangle 266,358 308,400 14,14"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 19 -annotate +280+386 "+"',
            # Bottom nav bar
            '-fill "#111c33" -draw "rectangle 68,426 312,470"',
            '-fill "#10b981" -draw "roundrectangle 76,434 114,452 8,8"',
            '-fill "#cbd5e1" -font DejaVu-Sans -pointsize 8 -annotate +82+464 "Chats   Updates  Comm   Calls  Profile"',
        ]
    elif screen == "select_contact":
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "← Select contact"',
            '-fill "#10b981" -draw "circle 98,166 112,166"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 11 -annotate +122+170 "New group"',
            '-fill "#10b981" -draw "circle 98,208 112,208"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 11 -annotate +122+212 "New contact"',
            '-fill "#10b981" -draw "circle 98,250 112,250"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 11 -annotate +122+254 "New community"',
            '-fill "#10b981" -draw "circle 98,292 112,292"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 11 -annotate +122+296 "Join via invite link"',
            '-fill "#14243b" -draw "roundrectangle 80,338 300,384 10,10"',
            '-fill "#0066ff" -draw "circle 100,361 114,361"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +122+357 "Alex Mercer (You)"',
            '-fill "#00d4b2" -font DejaVu-Sans -pointsize 9 -annotate +122+372 "Message yourself"',
        ]
    elif screen == "sat_ai":
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "← SAT Limited AI"',
            '-fill "#0066ff" -draw "roundrectangle 80,156 144,186 10,10"',
            '-fill "#1e293b" -draw "roundrectangle 150,156 210,186 10,10"',
            '-fill "#00b894" -draw "roundrectangle 216,156 300,186 10,10"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 9 -annotate +95+175 "Smart     Fast    Google"',
            '-fill "#1e293b" -draw "roundrectangle 80,214 252,290 12,12"',
            '-fill "#e2e8f0" -font DejaVu-Sans -pointsize 9 -annotate +92+236 "Here are the live release\nnotes & next steps with\nverified Search sources."',
            '-fill "#0066ff" -draw "roundrectangle 166,304 300,342 12,12"',
            '-fill "#ffffff" -font DejaVu-Sans -pointsize 9 -annotate +178+327 "Summarize today\'s plan"',
            '-fill "#1e293b" -draw "roundrectangle 80,418 300,456 16,16"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 9 -annotate +94+441 "Ask SAT Limited AI anything..."',
        ]
    elif screen in ("chat_theme", "chat_theme_anim"):
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "← Chat theme"',
            '-fill "#1e293b" -draw "circle 112,168 134,168"',
            '-fill "#1e293b" -draw "circle 190,168 212,168"',
            '-fill "#1e293b" -draw "circle 268,168 290,168"',
            '-fill "#cbd5e1" -font DejaVu-Sans -pointsize 8 -annotate +95+198 "Bubble     Wallpaper    Use AI"',
            # Theme preview cards
            '-fill "#2b59b0" -draw "roundrectangle 80,212 146,310 12,12"',
            '-fill "#d96d4b" -draw "roundrectangle 96,246 138,266 6,6"',
            '-fill "#e86627" -draw "roundrectangle 156,212 222,310 12,12"',
            '-fill "#5d1323" -draw "roundrectangle 172,246 214,266 6,6"',
            '-fill "#0e4768" -draw "roundrectangle 232,212 298,310 12,12"',
            '-fill "#0066ff" -draw "roundrectangle 248,246 290,266 6,6"',
            # Animation selector card
            '-fill "#14243b" -draw "roundrectangle 80,338 300,410 12,12"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +92+358 "Message animation"',
            '-fill "#0066ff" -draw "roundrectangle 90,372 162,396 8,8"',
            '-fill "#1e293b" -draw "roundrectangle 168,372 238,396 8,8"',
            '-fill "#ffffff" -font DejaVu-Sans -pointsize 8 -annotate +97+387 "Spring Swoop   Smooth Glide"',
        ]
    elif screen in ("group_info", "communities", "invite"):
        title_txt = "← Group Info" if screen == "group_info" else ("← Communities" if screen == "communities" else "← Invite Link")
        cmds += [
            f'-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "{title_txt}"',
            '-fill "#14243b" -draw "roundrectangle 80,156 300,210 12,12"',
            '-fill "#00d4b2" -draw "circle 104,183 118,183"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +128+180 "Core Product Team"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +128+196 "12 members • 2 Admins"',
            '-fill "#14243b" -draw "roundrectangle 80,224 300,280 12,12"',
            '-fill "#0066ff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +92+246 "Admin Controls"',
            '-fill "#cbd5e1" -font DejaVu-Sans -pointsize 9 -annotate +92+265 "Edit Name, Charter, Icon & Admins"',
            '-fill "#14243b" -draw "roundrectangle 80,292 300,348 12,12"',
            '-fill "#10b981" -font DejaVu-Sans-Bold -pointsize 10 -annotate +92+314 "Invite Link Ready"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +92+332 "satmessenger://invite/SAT-9X4K"',
        ]
    elif screen == "call_screen":
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "Group Video Call"',
            '-fill "#0066ff" -draw "circle 190,210 226,210"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 18 -annotate +175+216 "SAT"',
            '-fill "#00d4b2" -font DejaVu-Sans -pointsize 10 -annotate +142+268 "02:14 • HD WebRTC"',
            '-fill "#14243b" -draw "roundrectangle 80,348 300,410 18,18"',
            '-fill "#1e293b" -draw "circle 116,379 134,379"',
            '-fill "#1e293b" -draw "circle 166,379 184,379"',
            '-fill "#1e293b" -draw "circle 216,379 234,379"',
            '-fill "#ef4444" -draw "circle 266,379 284,379"',
            '-fill "#ffffff" -font DejaVu-Sans -pointsize 8 -annotate +104+402 "Mute   Spkr   Cam    End"',
        ]
    elif screen in ("sticker_tray", "voice_chat"):
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "← Engineering Chat"',
            '-fill "#0066ff" -draw "roundrectangle 166,154 298,192 12,12"',
            '-fill "#ffffff" -font DejaVu-Sans -pointsize 9 -annotate +178+176 "Sending animated sticker!"',
            '-fill "#10b981" -draw "roundrectangle 80,204 196,238 10,10"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 9 -annotate +92+225 "WhatsApp Sticker Vault"',
            '-fill "#14243b" -draw "roundrectangle 80,252 300,364 14,14"',
            '-fill "#2563eb" -draw "roundrectangle 92,266 150,318 10,10"',
            '-fill "#00b894" -draw "roundrectangle 160,266 218,318 10,10"',
            '-fill "#f59e0b" -draw "roundrectangle 228,266 286,318 10,10"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 9 -annotate +104+296 "ROCKET     OK!      STAR"',
            '-fill "#1e293b" -draw "roundrectangle 80,374 252,412 16,16"',
            '-fill "#00d4b2" -draw "circle 280,393 298,393"',
            '-fill "#0f172a" -font DejaVu-Sans-Bold -pointsize 9 -annotate +270+396 "MIC"',
        ]
    elif screen in ("contacts", "updates", "channels"):
        hdr = "← Contacts" if screen == "contacts" else ("← Status Updates" if screen == "updates" else "← Channels")
        cmds += [
            f'-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "{hdr}"',
            '-fill "#14243b" -draw "roundrectangle 80,156 300,224 12,12"',
            '-fill "#10b981" -draw "circle 102,190 112,190"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +122+186 "Device Contacts Match"',
            '-fill "#00d4b2" -font DejaVu-Sans -pointsize 8 -annotate +122+202 "Find & Friend Requests"',
            '-fill "#14243b" -draw "roundrectangle 80,238 300,302 12,12"',
            '-fill "#0066ff" -draw "circle 102,270 112,270"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +122+266 "Live Availability"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +122+282 "Available • Meeting • Busy"',
            '-fill "#14243b" -draw "roundrectangle 80,316 300,378 12,12"',
            '-fill "#f59e0b" -draw "circle 102,347 112,347"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +122+343 "24h Stories & Channels"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +122+359 "Broadcasts & viewer list"',
        ]
    else:  # profile / profile_bg
        cmds += [
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 12 -annotate +84+126 "← Profile & Settings"',
            '-fill "#14243b" -draw "roundrectangle 80,152 300,210 12,12"',
            '-fill "#0066ff" -draw "circle 104,181 118,181"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +128+178 "Alex Mercer • v5.2"',
            '-fill "#00d4b2" -font DejaVu-Sans -pointsize 8 -annotate +128+194 "Check for Updates"',
            '-fill "#14243b" -draw "roundrectangle 80,222 300,270 12,12"',
            '-fill "#ffffff" -font DejaVu-Sans-Bold -pointsize 10 -annotate +94+248 "App Manual & Video Guides"',
            '-fill "#14243b" -draw "roundrectangle 80,282 300,354 12,12"',
            '-fill "#10b981" -font DejaVu-Sans-Bold -pointsize 10 -annotate +94+306 "Background Running: ON"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +94+326 "FCM + WorkManager Sync Active"',
            '-fill "#94a3b8" -font DejaVu-Sans -pointsize 8 -annotate +94+340 "Read Receipts & Last Seen"',
        ]
    return cmds


def render_chapter_png(tut: dict, idx: int, out_png: Path):
    ch = tut["chapters"][idx]
    fx1, fy1, fx2, fy2 = ch["focus"]

    cmd = [
        "convert",
        "-size", "960x540",
        "gradient:#070f1e-#0d2240",
        # Subtle decorative top glow bar
        "-fill", "#0066ff28", "-stroke", "none", "-draw", "circle 860,60 720,60",
        "-fill", "#00d4b222", "-draw", "circle 140,480 40,480",
        # Top category badge
        "-fill", "#00d4b226", "-stroke", "#00d4b2", "-strokewidth", "1.5",
        "-draw", "roundrectangle 370,48 560,78 14,14",
        "-fill", "#00d4b2", "-stroke", "none", "-font", FONT_BOLD, "-pointsize", "13",
        "-annotate", "+386+68", f"{tut['category'].upper()}",
        # Video Title
        "-fill", "#94a3b8", "-font", FONT_BOLD, "-pointsize", "14",
        "-annotate", "+580+68", f"SAT MESSENGER TUTORIAL {idx + 1}/4",
        "-fill", "#ffffff", "-font", FONT_BOLD, "-pointsize", "24",
        "-annotate", "+370+114", tut["title"],
        # Step Pill
        "-fill", "#0066ff", "-draw", "roundrectangle 370,138 560,174 16,16",
        "-fill", "#ffffff", "-font", FONT_BOLD, "-pointsize", "16",
        "-annotate", "+388+162", ch["step"],
        # Chapter Headline
        "-fill", "#f8fafc", "-font", FONT_BOLD, "-pointsize", "26",
        "-annotate", "+370+218", ch["headline"],
        # Chapter Body Card
        "-fill", "#101e36", "-stroke", "#233857", "-strokewidth", "1.5",
        "-draw", "roundrectangle 370,238 916,368 16,16",
        "-fill", "#e2e8f0", "-stroke", "none", "-font", FONT_REG, "-pointsize", "18",
        "-annotate", "+392+274", ch["body"],
        # Enterprise Tip Banner
        "-fill", "#00d4b21c", "-stroke", "#00d4b266", "-strokewidth", "1",
        "-draw", "roundrectangle 370,384 916,432 12,12",
        "-fill", "#00d4b2", "-stroke", "none", "-font", FONT_BOLD, "-pointsize", "13",
        "-annotate", "+388+413", f"PRO TIP: {ch['tip']}",
    ]

    # Add phone mockup draw commands
    phone_args = []
    for raw in draw_phone_ui_commands(ch["screen"]):
        # Parse simple "-flag value" segments
        import shlex
        phone_args.extend(shlex.split(raw))
    cmd.extend(phone_args)

    # Highlighted focus ring around the active UI feature on the phone
    cmd.extend([
        "-fill", "none", "-stroke", "#00d4b2", "-strokewidth", "3.5",
        "-draw", f"roundrectangle {fx1},{fy1} {fx2},{fy2} 12,12",
        "-fill", "#00d4b2", "-stroke", "none", "-draw", f"circle {fx2-4},{fy1+4} {fx2+2},{fy1+4}",
    ])

    # Bottom chapter timeline chips
    for c_i, chap in enumerate(tut["chapters"]):
        bx1 = 370 + c_i * 138
        bx2 = bx1 + 128
        fill_col = "#0066ff" if c_i == idx else "#14243b"
        text_col = "#ffffff" if c_i == idx else "#94a3b8"
        cmd.extend([
            "-fill", fill_col, "-stroke", "#233857", "-strokewidth", "1",
            "-draw", f"roundrectangle {bx1},450 {bx2},482 10,10",
            "-fill", text_col, "-stroke", "none", "-font", FONT_BOLD, "-pointsize", "11",
            "-annotate", f"+{bx1+10}+470", f"{chap['time']} Step {c_i+1}",
        ])

    cmd.append(str(out_png))
    subprocess.run(cmd, check=True)


def build_tutorial_video(tut: dict, work_dir: Path):
    slide_paths = []
    for idx in range(len(tut["chapters"])):
        slide_png = work_dir / f"{tut['raw_name']}_slide_{idx}.png"
        render_chapter_png(tut, idx, slide_png)
        slide_paths.append(slide_png)

    # Save first slide as high-res web poster thumbnail
    DOCS_POSTERS_DIR.mkdir(parents=True, exist_ok=True)
    poster_path = DOCS_POSTERS_DIR / f"{tut['raw_name']}.png"
    shutil.copy2(slide_paths[0], poster_path)

    # 4 chapters x 4.0s with 0.4s xfade overlaps => 14.8s total duration
    dur = 4.0
    fade = 0.4
    total_dur = dur * 4 - fade * 3  # 14.8s

    out_repo_mp4 = DOCS_VIDEOS_DIR / tut["repo_filename"]
    out_raw_mp4 = ANDROID_RAW_DIR / f"{tut['raw_name']}.mp4"

    # Build smooth xfade + bottom timeline progress bar + gentle chime audio cue on chapters
    filter_complex = (
        f"[0:v]fps=24,format=yuv420p,setsar=1[v0];"
        f"[1:v]fps=24,format=yuv420p,setsar=1[v1];"
        f"[2:v]fps=24,format=yuv420p,setsar=1[v2];"
        f"[3:v]fps=24,format=yuv420p,setsar=1[v3];"
        f"[v0][v1]xfade=transition=slideleft:duration={fade}:offset={dur - fade}[xf1];"
        f"[xf1][v2]xfade=transition=slideleft:duration={fade}:offset={2*dur - 2*fade}[xf2];"
        f"[xf2][v3]xfade=transition=slideleft:duration={fade}:offset={3*dur - 3*fade},"
        f"drawbox=x=0:y=533:w=iw:h=7:color=0x1e293b@0.9:t=fill,"
        f"drawbox=x=0:y=533:w='iw*min(1,t/{total_dur})':h=7:color=0x00d4b2@1.0:t=fill[vout];"
        f"aevalsrc=exprs='"
        f"0.08*sin(2*PI*523.25*t)*exp(-12*mod(t,3.6))*lt(mod(t,3.6),0.28)+"
        f"0.06*sin(2*PI*659.25*t)*exp(-14*max(0,mod(t,3.6)-0.08))*between(mod(t,3.6),0.08,0.38)"
        f"':s=44100:d={total_dur}[aout]"
    )

    ffmpeg_cmd = [
        "ffmpeg", "-y",
        "-loop", "1", "-t", str(dur), "-i", str(slide_paths[0]),
        "-loop", "1", "-t", str(dur), "-i", str(slide_paths[1]),
        "-loop", "1", "-t", str(dur), "-i", str(slide_paths[2]),
        "-loop", "1", "-t", str(dur), "-i", str(slide_paths[3]),
        "-filter_complex", filter_complex,
        "-map", "[vout]", "-map", "[aout]",
        "-c:v", "libx264", "-preset", "medium", "-crf", "26",
        "-pix_fmt", "yuv420p",
        "-c:a", "aac", "-b:a", "64k", "-ac", "1",
        "-movflags", "+faststart",
        "-t", str(total_dur),
        str(out_repo_mp4),
    ]
    subprocess.run(ffmpeg_cmd, check=True, stdout=subprocess.DEVNULL, stderr=subprocess.PIPE)
    shutil.copy2(out_repo_mp4, out_raw_mp4)
    size_kb = out_repo_mp4.stat().st_size / 1024.0
    print(f"Generated {out_repo_mp4.name} & {out_raw_mp4.name} ({size_kb:.1f} KB)")


def main():
    DOCS_VIDEOS_DIR.mkdir(parents=True, exist_ok=True)
    DOCS_POSTERS_DIR.mkdir(parents=True, exist_ok=True)
    ANDROID_RAW_DIR.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory() as tmp:
        work = Path(tmp)
        for tut in TUTORIALS:
            build_tutorial_video(tut, work)


if __name__ == "__main__":
    main()
