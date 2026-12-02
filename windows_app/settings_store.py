import json
import os
from dataclasses import asdict, dataclass
from typing import Literal

ThemeMode = Literal["system", "light", "dark"]


@dataclass
class DesktopSession:
    uid: str = ""
    email: str = ""
    display_name: str = ""
    photo_url: str = ""
    id_token: str = ""
    refresh_token: str = ""
    expires_at_ms: int = 0

    @property
    def is_valid(self) -> bool:
        return bool(self.uid and (self.id_token or self.refresh_token))


def get_config_dir() -> str:
    if os.name == "nt":
        base = os.environ.get("APPDATA") or os.path.expanduser("~")
    else:
        base = os.environ.get("XDG_CONFIG_HOME") or os.path.join(os.path.expanduser("~"), ".config")
    path = os.path.join(base, "SATMessenger")
    os.makedirs(path, exist_ok=True)
    return path


class SettingsStore:
    def __init__(self, config_dir: str | None = None):
        self.config_dir = config_dir or get_config_dir()
        os.makedirs(self.config_dir, exist_ok=True)
        self.settings_path = os.path.join(self.config_dir, "settings.json")
        self.session_path = os.path.join(self.config_dir, "session.json")

    def get_theme_mode(self) -> ThemeMode:
        data = self._read_json(self.settings_path)
        mode = str(data.get("theme_mode", "system")).lower()
        if mode in ("system", "light", "dark"):
            return mode  # type: ignore[return-value]
        return "system"

    def set_theme_mode(self, mode: ThemeMode) -> None:
        data = self._read_json(self.settings_path)
        data["theme_mode"] = mode
        self._write_json(self.settings_path, data)

    def load_session(self) -> DesktopSession | None:
        data = self._read_json(self.session_path)
        if not data:
            return None
        session = DesktopSession(
            uid=str(data.get("uid") or ""),
            email=str(data.get("email") or ""),
            display_name=str(data.get("display_name") or ""),
            photo_url=str(data.get("photo_url") or ""),
            id_token=str(data.get("id_token") or ""),
            refresh_token=str(data.get("refresh_token") or ""),
            expires_at_ms=int(data.get("expires_at_ms") or 0),
        )
        return session if session.is_valid else None

    def save_session(self, session: DesktopSession) -> None:
        self._write_json(self.session_path, asdict(session))

    def clear_session(self) -> None:
        if os.path.exists(self.session_path):
            try:
                os.remove(self.session_path)
            except OSError:
                pass

    @staticmethod
    def _read_json(path: str) -> dict:
        if not os.path.isfile(path):
            return {}
        try:
            with open(path, "r", encoding="utf-8") as fh:
                parsed = json.load(fh)
            return parsed if isinstance(parsed, dict) else {}
        except (OSError, json.JSONDecodeError):
            return {}

    @staticmethod
    def _write_json(path: str, data: dict) -> None:
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as fh:
            json.dump(data, fh, indent=2)


def detect_windows_dark_mode() -> bool:
    if os.name != "nt":
        return True
    try:
        import winreg  # type: ignore[import-not-found]

        with winreg.OpenKey(
            winreg.HKEY_CURRENT_USER,
            r"Software\Microsoft\Windows\CurrentVersion\Themes\Personalize",
        ) as key:
            value, _ = winreg.QueryValueEx(key, "AppsUseLightTheme")
            return int(value) == 0
    except Exception:
        return True
