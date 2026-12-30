import json
import os
import tempfile
import unittest
import urllib.request

from windows_app.auth_bridge import build_signin_html
from windows_app.config import FirebaseDesktopConfig, load_firebase_config, read_app_version
from windows_app.firebase_client import FirestoreDesktopClient, resolve_chat_display_name
from windows_app.firestore_codec import doc_to_dict, from_firestore_value, to_firestore_value
from windows_app.settings_store import DesktopSession, SettingsStore
from windows_app.theme import filter_chat_messages, resolve_palette
import launch_sat


def _signup_emulator_user(auth_host: str, email: str, display_name: str) -> DesktopSession:
    host = auth_host if auth_host.startswith("http") else f"http://{auth_host}"
    url = f"{host}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key"
    body = json.dumps({"email": email, "password": "Password123!", "displayName": display_name, "returnSecureToken": True}).encode("utf-8")
    req = urllib.request.Request(url, data=body, headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=10) as resp:
        data = json.loads(resp.read().decode("utf-8"))
    return DesktopSession(
        uid=data["localId"],
        email=email,
        display_name=display_name,
        id_token=data["idToken"],
        refresh_token=data.get("refreshToken", ""),
        expires_at_ms=0,
    )


class WindowsAppUnitTests(unittest.TestCase):
    def test_load_firebase_config_and_version(self) -> None:
        cfg = load_firebase_config()
        self.assertEqual(cfg.project_id, "sat-limited")
        self.assertEqual(cfg.database_id, "ai-studio-android-satmesse-2423b8c9-1094-4512-95d3-2d86ce7471be")
        self.assertTrue(len(cfg.api_key) > 10)
        ver = read_app_version()
        self.assertEqual(ver, "6.2.07.11.2026.14.5.1-beta")

    def test_firestore_codec_roundtrip(self) -> None:
        raw = {
            "userId": "u1",
            "count": 42,
            "isOnline": True,
            "tags": ["a", "b"],
            "meta": {"k": "v"},
            "nullable": None,
        }
        encoded = {k: to_firestore_value(v) for k, v in raw.items()}
        decoded = {k: from_firestore_value(v) for k, v in encoded.items()}
        self.assertEqual(decoded, raw)

        doc = doc_to_dict({"name": "projects/p/databases/d/documents/chats/c1", "fields": encoded})
        self.assertEqual(doc["_docId"], "c1")
        self.assertEqual(doc["count"], 42)

    def test_settings_persistence_and_theme_palettes(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            store = SettingsStore(config_dir=tmp)
            self.assertEqual(store.get_theme_mode(), "system")
            store.set_theme_mode("light")
            self.assertEqual(SettingsStore(config_dir=tmp).get_theme_mode(), "light")
            store.set_theme_mode("dark")
            self.assertEqual(SettingsStore(config_dir=tmp).get_theme_mode(), "dark")

            sess = DesktopSession(uid="u_test", email="a@b.com", display_name="Alice", id_token="tok")
            store.save_session(sess)
            loaded = SettingsStore(config_dir=tmp).load_session()
            self.assertIsNotNone(loaded)
            self.assertEqual(loaded.uid, "u_test")  # type: ignore[union-attr]
            store.clear_session()
            self.assertIsNone(SettingsStore(config_dir=tmp).load_session())

        self.assertFalse(resolve_palette("light").is_dark)
        self.assertTrue(resolve_palette("dark").is_dark)

    def test_keyword_search_filters_and_skips_deleted(self) -> None:
        msgs = [
            {"id": "m1", "senderName": "Bob", "text": "Checking orbital window", "deleted": False},
            {"id": "m2", "senderName": "Alice", "text": "Lunch at noon", "deleted": False},
            {"id": "m3", "senderName": "Alice", "text": "Deleted orbital key", "deleted": True},
        ]
        filtered = filter_chat_messages(msgs, "ORBITAL")
        self.assertEqual([m["id"] for m in filtered], ["m1"])

    def test_chat_display_name_resolution(self) -> None:
        users = {"u2": {"userId": "u2", "displayName": "Bob Vance", "email": "bob@sat.com"}}
        chat = {"id": "c1", "type": "direct", "memberIds": ["u1", "u2"]}
        self.assertEqual(resolve_chat_display_name(chat, "u1", users), "Bob Vance")

    def test_signin_html_and_smoke_test_cli(self) -> None:
        cfg = FirebaseDesktopConfig(
            project_id="sat-limited",
            database_id="db1",
            api_key="test-key",
            auth_domain="sat-limited.firebaseapp.com",
            storage_bucket="sat-limited.firebasestorage.app",
        )
        page = build_signin_html(cfg, "state_123")
        self.assertIn("sat-limited.firebaseapp.com", page)
        self.assertIn("signInWithPopup", page)

        with tempfile.TemporaryDirectory() as tmp:
            marker = os.path.join(tmp, "smoke.json")
            rc = launch_sat.main(["--smoke-test", marker])
            self.assertEqual(rc, 0)
            with open(marker, "r", encoding="utf-8") as fh:
                data = json.load(fh)
            self.assertTrue(data["has_api_key"])
            self.assertEqual(data["project_id"], "sat-limited")


@unittest.skipUnless(
    os.environ.get("FIRESTORE_EMULATOR_HOST") and os.environ.get("FIREBASE_AUTH_EMULATOR_HOST"),
    "Firebase Auth & Firestore Emulators not active",
)
class WindowsFirebaseEmulatorIntegrationTests(unittest.TestCase):
    def test_end_to_end_firestore_rest_sync_and_rules(self) -> None:
        cfg = load_firebase_config()
        s_alice = _signup_emulator_user(cfg.emulator_auth_host, "alice.win@sat.com", "Alice Win")
        s_bob = _signup_emulator_user(cfg.emulator_auth_host, "bob.win@sat.com", "Bob Win")

        c_alice = FirestoreDesktopClient(cfg, s_alice)
        c_bob = FirestoreDesktopClient(cfg, s_bob)

        prof_a = c_alice.ensure_user_profile()
        prof_b = c_bob.ensure_user_profile()
        self.assertIsNotNone(prof_a)
        self.assertIsNotNone(prof_b)

        directory = c_alice.fetch_directory_users()
        uids = {u.get("userId") for u in directory}
        self.assertIn(s_alice.uid, uids)
        self.assertIn(s_bob.uid, uids)

        chat = c_alice.start_direct_chat("Alice Win", prof_b)  # type: ignore[arg-type]
        chat_id = str(chat.get("id") or chat.get("_docId"))
        c_alice.toggle_chat_pin(chat_id, True)
        chats = c_alice.fetch_user_chats()
        self.assertTrue(any((c.get("id") == chat_id and c.get("isPinned") is True) for c in chats))

        msg_id = c_alice.send_message(chat, "Alice Win", "Hello from Windows SAT Messenger!")
        msgs = c_bob.fetch_messages(chat_id, is_group=False)
        self.assertTrue(any(m.get("id") == msg_id and m.get("text") == "Hello from Windows SAT Messenger!" for m in msgs))

        target_msg = next(m for m in msgs if m.get("id") == msg_id)
        c_bob.toggle_reaction(chat_id, False, target_msg, "🚀")
        msgs_after_react = c_alice.fetch_messages(chat_id, is_group=False)
        reacted = next(m for m in msgs_after_react if m.get("id") == msg_id)
        self.assertEqual((reacted.get("reactions") or {}).get(s_bob.uid), "🚀")

        c_alice.delete_message(chat_id, False, msg_id)
        msgs_after_del = c_alice.fetch_messages(chat_id, is_group=False)
        deleted_msg = next(m for m in msgs_after_del if m.get("id") == msg_id)
        self.assertTrue(deleted_msg.get("deleted"))

        call = c_alice.start_call("Alice Win", s_bob.uid, "Bob Win", call_type="video", chat_id=chat_id)
        call_id = str(call.get("id") or call.get("_docId"))
        c_bob.update_call_status(call_id, "declined", duration_seconds=0)
        calls = c_alice.fetch_calls()
        self.assertTrue(any(c.get("id") == call_id and c.get("status") == "declined" for c in calls))


if __name__ == "__main__":
    unittest.main()
