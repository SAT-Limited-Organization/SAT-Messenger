import json
import os
import re
import sys
from dataclasses import dataclass

DEFAULT_PROJECT_ID = "sat-limited"
DEFAULT_DATABASE_ID = "ai-studio-android-satmesse-2423b8c9-1094-4512-95d3-2d86ce7471be"
DEFAULT_AUTH_DOMAIN = "sat-limited.firebaseapp.com"


@dataclass(frozen=True)
class FirebaseDesktopConfig:
    project_id: str
    database_id: str
    api_key: str
    auth_domain: str
    storage_bucket: str
    emulator_firestore_host: str = ""
    emulator_auth_host: str = ""

    @property
    def firestore_base_url(self) -> str:
        if self.emulator_firestore_host:
            host = self.emulator_firestore_host.rstrip("/")
            if not host.startswith("http"):
                host = f"http://{host}"
            return f"{host}/v1/projects/{self.project_id}/databases/{self.database_id}/documents"
        return (
            f"https://firestore.googleapis.com/v1/projects/{self.project_id}"
            f"/databases/{self.database_id}/documents"
        )

    @property
    def identity_toolkit_base_url(self) -> str:
        if self.emulator_auth_host:
            host = self.emulator_auth_host.rstrip("/")
            if not host.startswith("http"):
                host = f"http://{host}"
            return f"{host}/identitytoolkit.googleapis.com/v1"
        return "https://identitytoolkit.googleapis.com/v1"

    @property
    def secure_token_url(self) -> str:
        if self.emulator_auth_host:
            host = self.emulator_auth_host.rstrip("/")
            if not host.startswith("http"):
                host = f"http://{host}"
            return f"{host}/securetoken.googleapis.com/v1/token"
        return "https://securetoken.googleapis.com/v1/token"


def get_resource_roots() -> list[str]:
    roots: list[str] = []
    meipass = getattr(sys, "_MEIPASS", None)
    if meipass:
        roots.append(meipass)
    pkg_dir = os.path.dirname(os.path.abspath(__file__))
    repo_root = os.path.dirname(pkg_dir)
    roots.extend([repo_root, pkg_dir, os.getcwd()])
    seen: list[str] = []
    for root in roots:
        norm = os.path.abspath(root)
        if norm not in seen:
            seen.append(norm)
    return seen


def find_bundled_file(*relative_candidates: str) -> str | None:
    for root in get_resource_roots():
        for rel in relative_candidates:
            candidate = os.path.join(root, rel)
            if os.path.isfile(candidate):
                return candidate
    return None


def read_app_version(fallback: str = "6.2.07.11.2026.14.5.1-beta") -> str:
    gradle_path = find_bundled_file("app/build.gradle.kts", "build.gradle.kts")
    if gradle_path:
        try:
            with open(gradle_path, "r", encoding="utf-8") as fh:
                content = fh.read()
            match = re.search(r'versionName\s*=\s*"([^"]+)"', content)
            if match:
                return match.group(1)
        except OSError:
            pass
    return fallback


def load_firebase_config() -> FirebaseDesktopConfig:
    project_id = DEFAULT_PROJECT_ID
    database_id = DEFAULT_DATABASE_ID
    api_key = os.environ.get("SAT_FIREBASE_API_KEY", "").strip()
    storage_bucket = f"{DEFAULT_PROJECT_ID}.firebasestorage.app"

    gs_path = find_bundled_file("app/google-services.json", "google-services.json")
    if gs_path:
        with open(gs_path, "r", encoding="utf-8") as fh:
            gs = json.load(fh)
        info = gs.get("project_info") or {}
        project_id = info.get("project_id") or project_id
        storage_bucket = info.get("storage_bucket") or storage_bucket
        clients = gs.get("client") or []
        preferred = None
        for client in clients:
            android_info = (client.get("client_info") or {}).get("android_client_info") or {}
            if android_info.get("package_name") == "com.satmessenger.satlimited":
                preferred = client
                break
        if preferred is None and clients:
            preferred = clients[0]
        if preferred and not api_key:
            keys = preferred.get("api_key") or []
            if keys:
                api_key = (keys[0].get("current_key") or "").strip()

    fb_json_path = find_bundled_file("firebase.json")
    if fb_json_path:
        try:
            with open(fb_json_path, "r", encoding="utf-8") as fh:
                fb_json = json.load(fh)
            fs_entries = fb_json.get("firestore")
            if isinstance(fs_entries, list) and fs_entries:
                database_id = fs_entries[0].get("database") or database_id
            elif isinstance(fs_entries, dict):
                database_id = fs_entries.get("database") or database_id
        except (OSError, json.JSONDecodeError):
            pass

    return FirebaseDesktopConfig(
        project_id=project_id,
        database_id=database_id,
        api_key=api_key,
        auth_domain=f"{project_id}.firebaseapp.com" if project_id else DEFAULT_AUTH_DOMAIN,
        storage_bucket=storage_bucket,
        emulator_firestore_host=os.environ.get("FIRESTORE_EMULATOR_HOST", "").strip(),
        emulator_auth_host=os.environ.get("FIREBASE_AUTH_EMULATOR_HOST", "").strip(),
    )
