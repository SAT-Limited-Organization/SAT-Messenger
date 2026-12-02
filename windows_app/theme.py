from dataclasses import dataclass
from typing import Any

from windows_app.settings_store import ThemeMode, detect_windows_dark_mode


@dataclass(frozen=True)
class DesktopPalette:
    is_dark: bool
    bg: str
    surface: str
    surface_alt: str
    card: str
    border: str
    text: str
    text_muted: str
    accent: str
    teal: str
    outgoing_bg: str
    incoming_bg: str
    highlight_bg: str
    highlight_fg: str
    danger: str
    success: str


DARK_PALETTE = DesktopPalette(
    is_dark=True,
    bg="#070F1E",
    surface="#0C172B",
    surface_alt="#11203A",
    card="#152642",
    border="#1E3A5F",
    text="#F1F5F9",
    text_muted="#94A3B8",
    accent="#1E88E5",
    teal="#00BFA5",
    outgoing_bg="#123A5C",
    incoming_bg="#182945",
    highlight_bg="#FACC15",
    highlight_fg="#0F172A",
    danger="#EF4444",
    success="#10B981",
)

LIGHT_PALETTE = DesktopPalette(
    is_dark=False,
    bg="#F1F5F9",
    surface="#FFFFFF",
    surface_alt="#E2E8F0",
    card="#FFFFFF",
    border="#CBD5E1",
    text="#0F172A",
    text_muted="#475569",
    accent="#1565C0",
    teal="#00897B",
    outgoing_bg="#DBEAFE",
    incoming_bg="#F8FAFC",
    highlight_bg="#FEF08A",
    highlight_fg="#0F172A",
    danger="#DC2626",
    success="#059669",
)


def resolve_palette(mode: ThemeMode) -> DesktopPalette:
    if mode == "dark":
        return DARK_PALETTE
    if mode == "light":
        return LIGHT_PALETTE
    return DARK_PALETTE if detect_windows_dark_mode() else LIGHT_PALETTE


def message_matches_query(msg: dict[str, Any], query: str) -> bool:
    if bool(msg.get("deleted", False)):
        return False
    q = query.strip().lower()
    if not q:
        return True
    haystacks = [
        str(msg.get("text") or ""),
        str(msg.get("senderName") or ""),
        str(msg.get("fileName") or ""),
        str(msg.get("replyToText") or ""),
    ]
    return any(q in h.lower() for h in haystacks)


def filter_chat_messages(messages: list[dict[str, Any]], query: str) -> list[dict[str, Any]]:
    q = query.strip()
    if not q:
        return list(messages)
    return [m for m in messages if message_matches_query(m, q)]
