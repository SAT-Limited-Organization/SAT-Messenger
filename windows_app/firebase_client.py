import json
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from typing import Any

from windows_app.auth_bridge import create_ssl_context, refresh_id_token
from windows_app.config import FirebaseDesktopConfig
from windows_app.firestore_codec import (
    dict_to_fields,
    doc_to_dict,
    parse_rfc3339_ms,
)
from windows_app.settings_store import DesktopSession


class FirebaseRestError(RuntimeError):
    def __init__(self, status: int, message: str):
        super().__init__(message)
        self.status = status
        self.message = message


def resolve_chat_display_name(chat: dict[str, Any], current_uid: str, users_by_id: dict[str, dict[str, Any]]) -> str:
    if chat.get("_isGroup") or chat.get("type") == "group":
        name = str(chat.get("name") or "").strip()
        return name or "Group Room"
    member_ids = [str(m) for m in (chat.get("memberIds") or [])]
    other_id = next((m for m in member_ids if m != current_uid), "")
    peer = users_by_id.get(other_id)
    if peer:
        dn = str(peer.get("displayName") or "").strip()
        if dn:
            return dn
        email = str(peer.get("email") or "").strip()
        if "@" in email:
            return email.split("@", 1)[0]
    participant_names = chat.get("participantNames") or {}
    if other_id and isinstance(participant_names, dict):
        pn = str(participant_names.get(other_id) or "").strip()
        if pn:
            return pn
    if chat.get("lastSenderId") == other_id and str(chat.get("lastSenderName") or "").strip():
        return str(chat["lastSenderName"]).strip()
    if other_id:
        return f"User_{other_id[:6]}"
    return "Chat"


def resolve_peer_id(chat: dict[str, Any], current_uid: str) -> str:
    member_ids = [str(m) for m in (chat.get("memberIds") or [])]
    return next((m for m in member_ids if m != current_uid), "")


class FirestoreDesktopClient:
    def __init__(self, config: FirebaseDesktopConfig, session: DesktopSession, on_session_refreshed=None):
        self.config = config
        self.session = session
        self.on_session_refreshed = on_session_refreshed
        self._ssl_ctx = create_ssl_context()

    @property
    def _documents_root_path(self) -> str:
        return (
            f"projects/{self.config.project_id}/databases/{self.config.database_id}/documents"
        )

    @property
    def _base_api_prefix(self) -> str:
        if self.config.emulator_firestore_host:
            host = self.config.emulator_firestore_host.rstrip("/")
            if not host.startswith("http"):
                host = f"http://{host}"
            return f"{host}/v1/{self._documents_root_path}"
        return f"https://firestore.googleapis.com/v1/{self._documents_root_path}"

    def _ensure_fresh_token(self) -> str:
        now_ms = int(time.time() * 1000)
        if self.session.refresh_token and self.session.expires_at_ms > 0 and now_ms >= self.session.expires_at_ms:
            try:
                refreshed = refresh_id_token(self.config, self.session)
                self.session = refreshed
                if self.on_session_refreshed:
                    self.on_session_refreshed(refreshed)
            except Exception:
                pass
        return self.session.id_token

    def _request_json(self, url: str, method: str = "GET", payload: dict[str, Any] | None = None) -> Any:
        token = self._ensure_fresh_token()
        headers = {"Accept": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        body = None
        if payload is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(payload).encode("utf-8")

        req = urllib.request.Request(url, data=body, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=25, context=self._ssl_ctx) as resp:
                raw = resp.read().decode("utf-8")
                return json.loads(raw) if raw.strip() else {}
        except urllib.error.HTTPError as err:
            raw_err = err.read().decode("utf-8", errors="replace")
            msg = raw_err
            try:
                parsed = json.loads(raw_err)
                if isinstance(parsed, dict) and "error" in parsed:
                    eobj = parsed["error"]
                    msg = eobj.get("message") if isinstance(eobj, dict) else str(eobj)
            except Exception:
                pass
            raise FirebaseRestError(err.code, str(msg)) from err

    def get_document(self, relative_path: str) -> dict[str, Any] | None:
        clean = relative_path.strip("/")
        url = f"{self._base_api_prefix}/{clean}"
        try:
            doc = self._request_json(url, method="GET")
            return doc_to_dict(doc)
        except FirebaseRestError as err:
            if err.status == 404:
                return None
            raise

    def list_collection(self, relative_path: str, page_size: int = 200) -> list[dict[str, Any]]:
        clean = relative_path.strip("/")
        url = f"{self._base_api_prefix}/{clean}?pageSize={page_size}"
        data = self._request_json(url, method="GET")
        docs = data.get("documents") or []
        return [doc_to_dict(d) for d in docs]

    def run_query(
        self,
        collection_id: str,
        parent_relative_path: str = "",
        where_field: str = "",
        where_op: str = "EQUAL",
        where_value: Any = None,
        order_by_field: str = "",
        descending: bool = False,
        limit: int = 250,
    ) -> list[dict[str, Any]]:
        parent = (
            f"{self._base_api_prefix}/{parent_relative_path.strip('/')}"
            if parent_relative_path.strip("/")
            else self._base_api_prefix
        )
        url = f"{parent}:runQuery"
        structured_query: dict[str, Any] = {
            "from": [{"collectionId": collection_id}],
            "limit": limit,
        }
        if where_field:
            from windows_app.firestore_codec import to_firestore_value

            structured_query["where"] = {
                "fieldFilter": {
                    "field": {"fieldPath": where_field},
                    "op": where_op,
                    "value": to_firestore_value(where_value),
                }
            }
        if order_by_field:
            structured_query["orderBy"] = [
                {
                    "field": {"fieldPath": order_by_field},
                    "direction": "DESCENDING" if descending else "ASCENDING",
                }
            ]

        results = self._request_json(url, method="POST", payload={"structuredQuery": structured_query})
        out: list[dict[str, Any]] = []
        if isinstance(results, list):
            for entry in results:
                doc = entry.get("document") if isinstance(entry, dict) else None
                if doc:
                    out.append(doc_to_dict(doc))
        return out

    def commit_writes(self, writes: list[dict[str, Any]]) -> Any:
        url = f"{self._base_api_prefix}:commit"
        return self._request_json(url, method="POST", payload={"writes": writes})

    def _doc_resource_name(self, relative_path: str) -> str:
        return f"{self._documents_root_path}/{relative_path.strip('/')}"

    def _build_upsert_write(
        self,
        relative_path: str,
        data: dict[str, Any],
        server_timestamp_fields: list[str] | None = None,
        update_mask_fields: list[str] | None = None,
    ) -> dict[str, Any]:
        doc_name = self._doc_resource_name(relative_path)
        write: dict[str, Any] = {
            "update": {
                "name": doc_name,
                "fields": dict_to_fields(data),
            }
        }
        if update_mask_fields is not None:
            write["updateMask"] = {"fieldPaths": update_mask_fields}
        if server_timestamp_fields:
            write["updateTransforms"] = [
                {"fieldPath": field, "setToServerValue": "REQUEST_TIME"}
                for field in server_timestamp_fields
            ]
        return write

    def ensure_user_profile(self) -> dict[str, Any] | None:
        uid = self.session.uid
        if not uid:
            return None
        existing = self.get_document(f"users/{uid}")
        email = (self.session.email or (existing or {}).get("email") or "").strip()[:200]
        raw_name = (
            self.session.display_name
            or (existing or {}).get("displayName")
            or (email.split("@", 1)[0] if "@" in email else "")
            or f"User_{uid[:6]}"
        ).strip()[:100]
        primary_username = (email.split("@", 1)[0] if "@" in email else raw_name).strip()[:100]
        avatar_url = (self.session.photo_url or (existing or {}).get("avatarUrl") or None)

        if existing is None:
            payload: dict[str, Any] = {
                "userId": uid,
                "displayName": raw_name,
                "email": email,
                "primaryUsername": primary_username,
                "avatarUrl": avatar_url,
                "statusMessage": "Available",
                "availabilityStatus": "Available",
                "isOnline": True,
            }
            write = self._build_upsert_write(
                f"users/{uid}",
                payload,
                server_timestamp_fields=["createdAt", "updatedAt", "lastSeen"],
            )
            self.commit_writes([write])
        else:
            update_fields: dict[str, Any] = {
                "userId": uid,
                "displayName": raw_name,
                "email": email,
                "primaryUsername": primary_username,
                "isOnline": True,
                "availabilityStatus": existing.get("availabilityStatus") or "Available",
            }
            if avatar_url and not existing.get("avatarUrl"):
                update_fields["avatarUrl"] = avatar_url
            mask = list(update_fields.keys())
            write = self._build_upsert_write(
                f"users/{uid}",
                update_fields,
                server_timestamp_fields=["updatedAt", "lastSeen"],
                update_mask_fields=mask,
            )
            self.commit_writes([write])
        return self.get_document(f"users/{uid}")

    def set_availability(self, status_label: str, is_online: bool = True) -> None:
        uid = self.session.uid
        if not uid:
            return
        fields = {
            "userId": uid,
            "availabilityStatus": status_label,
            "isOnline": is_online,
        }
        write = self._build_upsert_write(
            f"users/{uid}",
            fields,
            server_timestamp_fields=["updatedAt", "lastSeen"],
            update_mask_fields=list(fields.keys()),
        )
        self.commit_writes([write])

    def fetch_directory_users(self) -> list[dict[str, Any]]:
        users = self.list_collection("users", page_size=250)
        users.sort(key=lambda u: (not bool(u.get("isOnline")), str(u.get("displayName") or "").lower()))
        return users

    def fetch_user_chats(self) -> list[dict[str, Any]]:
        uid = self.session.uid
        direct_chats = self.run_query(
            collection_id="chats",
            where_field="memberIds",
            where_op="ARRAY_CONTAINS",
            where_value=uid,
        )
        group_rooms = self.run_query(
            collection_id="chatRooms",
            where_field="memberIds",
            where_op="ARRAY_CONTAINS",
            where_value=uid,
        )
        sessions = self.list_collection(f"users/{uid}/chatSessions", page_size=250)
        pin_map = {
            str(s.get("chatId") or s.get("_docId")): {
                "isPinned": bool(s.get("isPinned", False)),
                "pinnedAtMs": int(s.get("pinnedAtMs") or 0),
            }
            for s in sessions
        }

        combined: list[dict[str, Any]] = []
        seen_ids: set[str] = set()
        for chat in direct_chats:
            cid = str(chat.get("id") or chat.get("_docId") or "")
            if not cid or cid in seen_ids:
                continue
            seen_ids.add(cid)
            chat["_isGroup"] = (chat.get("type") == "group")
            pin_info = pin_map.get(cid)
            if pin_info is not None:
                chat["isPinned"] = pin_info["isPinned"]
                chat["pinnedAtMs"] = pin_info["pinnedAtMs"]
            else:
                chat["isPinned"] = bool(chat.get("isPinned", False))
            combined.append(chat)

        for room in group_rooms:
            rid = str(room.get("id") or room.get("_docId") or "")
            if not rid or rid in seen_ids:
                continue
            seen_ids.add(rid)
            room["type"] = "group"
            room["_isGroup"] = True
            pin_info = pin_map.get(rid)
            if pin_info is not None:
                room["isPinned"] = pin_info["isPinned"]
                room["pinnedAtMs"] = pin_info["pinnedAtMs"]
            else:
                room["isPinned"] = bool(room.get("isPinned", False))
            combined.append(room)

        def sort_key(item: dict[str, Any]) -> tuple[int, int, int]:
            is_pinned = 1 if item.get("isPinned") else 0
            pinned_ms = int(item.get("pinnedAtMs") or 0) if is_pinned else 0
            ts_ms = parse_rfc3339_ms(item.get("lastTimestamp") or item.get("updatedAt") or item.get("createdAt"))
            return (-is_pinned, -pinned_ms, -ts_ms)

        combined.sort(key=sort_key)
        return combined

    def toggle_chat_pin(self, chat_id: str, pinned: bool) -> None:
        uid = self.session.uid
        pinned_ms = int(time.time() * 1000) if pinned else None
        payload: dict[str, Any] = {
            "chatId": chat_id,
            "isPinned": pinned,
            "pinnedAtMs": pinned_ms,
        }
        write = self._build_upsert_write(
            f"users/{uid}/chatSessions/{chat_id}",
            payload,
            server_timestamp_fields=["updatedAt"],
        )
        self.commit_writes([write])

    def start_direct_chat(self, my_name: str, peer: dict[str, Any]) -> dict[str, Any]:
        uid = self.session.uid
        peer_id = str(peer.get("userId") or peer.get("_docId") or "")
        pair = sorted([uid, peer_id])
        chat_id = f"direct_{pair[0]}_{pair[1]}"

        for existing_chat in self.fetch_user_chats():
            if str(existing_chat.get("id") or existing_chat.get("_docId")) == chat_id:
                existing_chat["_isGroup"] = False
                return existing_chat

        peer_name = str(peer.get("displayName") or peer.get("email") or "User").strip()[:100]
        payload = {
            "id": chat_id,
            "type": "direct",
            "memberIds": pair,
            "participantNames": {
                uid: my_name[:100],
                peer_id: peer_name,
            },
            "isPinned": False,
        }
        write = self._build_upsert_write(
            f"chats/{chat_id}",
            payload,
            server_timestamp_fields=["createdAt", "updatedAt", "lastTimestamp"],
        )
        self.commit_writes([write])
        created = self.get_document(f"chats/{chat_id}") or payload
        created["_isGroup"] = False
        return created

    def fetch_messages(self, chat_id: str, is_group: bool = False) -> list[dict[str, Any]]:
        parent = f"chatRooms/{chat_id}" if is_group else f"chats/{chat_id}"
        msgs = self.run_query(
            collection_id="messages",
            parent_relative_path=parent,
            order_by_field="createdAt",
            descending=False,
            limit=300,
        )
        return msgs

    def send_message(
        self,
        chat: dict[str, Any],
        sender_name: str,
        text: str,
        reply_to: dict[str, Any] | None = None,
    ) -> str:
        uid = self.session.uid
        chat_id = str(chat.get("id") or chat.get("_docId") or "")
        is_group = bool(chat.get("_isGroup") or chat.get("type") == "group")
        parent_col = "chatRooms" if is_group else "chats"
        msg_id = f"msg_{int(time.time() * 1000)}_{uuid.uuid4().hex[:6]}"
        member_ids = [str(m) for m in (chat.get("memberIds") or [uid])]

        msg_payload: dict[str, Any] = {
            "id": msg_id,
            "chatId": chat_id,
            "senderId": uid,
            "senderName": sender_name[:100],
            "text": text[:10000],
            "memberIds": member_ids,
            "type": "text",
            "status": "sent",
            "deleted": False,
        }
        if reply_to:
            msg_payload["replyToId"] = str(reply_to.get("id") or reply_to.get("_docId") or "")[:128]
            msg_payload["replyToText"] = str(reply_to.get("text") or "")[:500]
            msg_payload["replyToSender"] = str(reply_to.get("senderName") or "")[:100]

        msg_write = self._build_upsert_write(
            f"{parent_col}/{chat_id}/messages/{msg_id}",
            msg_payload,
            server_timestamp_fields=["createdAt"],
        )

        chat_fields = {
            "lastMessageText": text[:500],
            "lastSenderId": uid,
            "lastSenderName": sender_name[:100],
        }
        chat_write = self._build_upsert_write(
            f"{parent_col}/{chat_id}",
            chat_fields,
            server_timestamp_fields=["lastTimestamp", "updatedAt"],
            update_mask_fields=list(chat_fields.keys()),
        )
        self.commit_writes([msg_write, chat_write])
        return msg_id

    def delete_message(self, chat_id: str, is_group: bool, msg_id: str) -> None:
        parent_col = "chatRooms" if is_group else "chats"
        fields = {"deleted": True, "text": ""}
        write = self._build_upsert_write(
            f"{parent_col}/{chat_id}/messages/{msg_id}",
            fields,
            update_mask_fields=["deleted", "text"],
        )
        self.commit_writes([write])

    def toggle_reaction(self, chat_id: str, is_group: bool, msg: dict[str, Any], emoji: str) -> None:
        uid = self.session.uid
        msg_id = str(msg.get("id") or msg.get("_docId") or "")
        parent_col = "chatRooms" if is_group else "chats"
        reactions = dict(msg.get("reactions") or {})
        if reactions.get(uid) == emoji:
            reactions.pop(uid, None)
        else:
            reactions[uid] = emoji
        write = self._build_upsert_write(
            f"{parent_col}/{chat_id}/messages/{msg_id}",
            {"reactions": reactions},
            update_mask_fields=["reactions"],
        )
        self.commit_writes([write])

    def fetch_channels(self) -> list[dict[str, Any]]:
        channels = self.list_collection("channels", page_size=100)
        channels.sort(key=lambda c: str(c.get("name") or "").lower())
        return channels

    def fetch_channel_posts(self, channel_id: str) -> list[dict[str, Any]]:
        return self.run_query(
            collection_id="posts",
            parent_relative_path=f"channels/{channel_id}",
            order_by_field="createdAt",
            descending=False,
            limit=100,
        )

    def fetch_calls(self) -> list[dict[str, Any]]:
        uid = self.session.uid
        calls = self.run_query(
            collection_id="calls",
            where_field="participantIds",
            where_op="ARRAY_CONTAINS",
            where_value=uid,
            limit=100,
        )
        calls.sort(
            key=lambda c: -parse_rfc3339_ms(c.get("startedAt") or c.get("createdAt") or c.get("updatedAt"))
        )
        return calls

    def start_call(
        self,
        caller_name: str,
        callee_id: str,
        callee_name: str,
        call_type: str = "audio",
        chat_id: str | None = None,
    ) -> dict[str, Any]:
        uid = self.session.uid
        call_id = f"call_{int(time.time() * 1000)}_{uuid.uuid4().hex[:6]}"
        payload = {
            "id": call_id,
            "chatId": chat_id,
            "callerId": uid,
            "callerName": caller_name[:100],
            "calleeId": callee_id,
            "calleeName": callee_name[:100],
            "participantIds": [uid, callee_id],
            "callType": "video" if call_type == "video" else "audio",
            "status": "ringing",
            "mutedParticipantIds": [],
            "videoDisabledParticipantIds": [],
            "durationSeconds": 0,
        }
        write = self._build_upsert_write(
            f"calls/{call_id}",
            payload,
            server_timestamp_fields=["createdAt", "startedAt", "updatedAt"],
        )
        self.commit_writes([write])
        return self.get_document(f"calls/{call_id}") or payload

    def delete_document(self, relative_path: str) -> None:
        clean = relative_path.strip("/")
        url = f"{self._base_api_prefix}/{clean}"
        self._request_json(url, method="DELETE")

    def delete_call_log(self, call_id: str) -> None:
        self.delete_document(f"calls/{call_id}")

    def update_call_status(self, call_id: str, status: str, duration_seconds: int = 0) -> None:
        fields = {
            "status": status,
            "durationSeconds": max(0, int(duration_seconds)),
            "endedBy": self.session.uid,
        }
        server_fields = ["updatedAt"]
        if status in ("ended", "declined", "missed"):
            server_fields.append("endedAt")
        elif status == "active":
            server_fields.append("answeredAt")
        write = self._build_upsert_write(
            f"calls/{call_id}",
            fields,
            server_timestamp_fields=server_fields,
            update_mask_fields=list(fields.keys()),
        )
        self.commit_writes([write])
