import threading
import time
from typing import Any

from windows_app import APP_NAME
from windows_app.auth_bridge import GoogleBrowserAuthSession
from windows_app.config import FirebaseDesktopConfig, find_bundled_file, load_firebase_config, read_app_version
from windows_app.firebase_client import (
    FirestoreDesktopClient,
    resolve_chat_display_name,
    resolve_peer_id,
)
from windows_app.firestore_codec import format_timestamp_short
from windows_app.settings_store import DesktopSession, SettingsStore, ThemeMode
from windows_app.theme import DesktopPalette, filter_chat_messages, resolve_palette

AVAILABILITY_OPTIONS = [
    "Available",
    "Busy",
    "Away",
    "In a Meeting",
    "Do Not Disturb",
    "Offline",
]


class SatMessengerDesktopApp:
    def __init__(self, root: Any, tk: Any, messagebox: Any):
        self.root = root
        self.tk = tk
        self.messagebox = messagebox
        self.config: FirebaseDesktopConfig = load_firebase_config()
        self.app_version = read_app_version()
        self.settings = SettingsStore()
        self.theme_mode: ThemeMode = self.settings.get_theme_mode()
        self.palette: DesktopPalette = resolve_palette(self.theme_mode)

        self.session: DesktopSession | None = self.settings.load_session()
        self.client: FirestoreDesktopClient | None = None
        self.auth_bridge: GoogleBrowserAuthSession | None = None

        self.active_tab: str = "chats"
        self.sidebar_filter: str = ""
        self.chat_search_active: bool = False
        self.chat_search_query: str = ""
        self.chat_search_index: int = 0
        self.calls_filter: str = "all"

        self.user_profile: dict[str, Any] = {}
        self.directory_users: list[dict[str, Any]] = []
        self.users_by_id: dict[str, dict[str, Any]] = {}
        self.chats: list[dict[str, Any]] = []
        self.selected_chat_id: str | None = None
        self.messages: list[dict[str, Any]] = []
        self.reply_to_msg: dict[str, Any] | None = None
        self.channels: list[dict[str, Any]] = []
        self.selected_channel_id: str | None = None
        self.channel_posts: list[dict[str, Any]] = []
        self.calls: list[dict[str, Any]] = []

        self._poll_job = None
        self._closing = False
        self._sync_in_flight = False
        self._message_line_map: list[tuple[int, int, dict[str, Any]]] = []

        self.root.title(f"{APP_NAME} — Windows v{self.app_version}")
        self.root.geometry("1120x740")
        self.root.minsize(840, 560)
        self._apply_window_icon()
        self.root.protocol("WM_DELETE_WINDOW", self._on_close)
        self.root.bind("<Control-f>", self._on_ctrl_f)

        self.main_container = tk.Frame(self.root)
        self.main_container.pack(fill=tk.BOTH, expand=True)

        if self.session and self.session.is_valid:
            self._init_client_and_workspace(self.session)
        else:
            self._render_signin_screen()

    def _apply_window_icon(self) -> None:
        png_path = find_bundled_file(
            "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
            "ic_launcher.png",
        )
        if png_path:
            try:
                img = self.tk.PhotoImage(file=png_path)
                self.root.iconphoto(True, img)
                self._icon_ref = img
            except Exception:
                pass

    def _clear_container(self) -> None:
        for child in list(self.main_container.winfo_children()):
            child.destroy()

    def _on_close(self) -> None:
        self._closing = True
        if self._poll_job is not None:
            try:
                self.root.after_cancel(self._poll_job)
            except Exception:
                pass
            self._poll_job = None
        if self.auth_bridge is not None:
            self.auth_bridge.cancel()
        if self.client is not None:
            client = self.client
            threading.Thread(
                target=lambda: self._safe_run(lambda: client.set_availability("Offline", False)),
                daemon=True,
            ).start()
        self.root.destroy()

    @staticmethod
    def _safe_run(fn) -> None:
        try:
            fn()
        except Exception:
            pass

    def _on_ctrl_f(self, _event=None) -> None:
        if self.client is not None and self.active_tab == "chats" and self.selected_chat_id:
            self.chat_search_active = True
            self._refresh_right_pane()

    # ── Sign-In Screen ────────────────────────────────────────────────────────
    def _render_signin_screen(self, status_text: str = "", is_error: bool = False) -> None:
        self._clear_container()
        p = self.palette
        self.root.configure(bg=p.bg)
        self.main_container.configure(bg=p.bg)

        wrapper = self.tk.Frame(self.main_container, bg=p.bg)
        wrapper.place(relx=0.5, rely=0.5, anchor=self.tk.CENTER)

        card = self.tk.Frame(
            wrapper,
            bg=p.surface,
            highlightbackground=p.border,
            highlightthickness=1,
            padx=36,
            pady=32,
            width=460,
        )
        card.pack()

        self.tk.Label(
            card,
            text="SAT MESSENGER • WINDOWS",
            bg=p.surface,
            fg=p.teal,
            font=("Segoe UI", 10, "bold"),
        ).pack(pady=(0, 8))

        self.tk.Label(
            card,
            text="SAT Messenger",
            bg=p.surface,
            fg=p.text,
            font=("Segoe UI", 22, "bold"),
        ).pack(pady=(0, 6))

        self.tk.Label(
            card,
            text="Enterprise & team messaging synced live with your\nAndroid SAT Messenger account via Firebase.",
            bg=p.surface,
            fg=p.text_muted,
            font=("Segoe UI", 10),
            justify=self.tk.CENTER,
        ).pack(pady=(0, 22))

        self._signin_status_var = self.tk.StringVar(value=status_text)
        self._signin_status_lbl = self.tk.Label(
            card,
            textvariable=self._signin_status_var,
            bg=p.surface,
            fg=p.danger if is_error else p.teal,
            font=("Segoe UI", 9),
            wraplength=380,
            justify=self.tk.CENTER,
        )
        if status_text:
            self._signin_status_lbl.pack(pady=(0, 12))

        self._google_btn = self.tk.Button(
            card,
            text="Sign in with Google",
            command=self._start_google_signin,
            bg=p.accent,
            fg="#FFFFFF",
            activebackground=p.teal,
            relief=self.tk.FLAT,
            font=("Segoe UI", 11, "bold"),
            padx=20,
            pady=10,
            width=26,
            cursor="hand2",
        )
        self._google_btn.pack(pady=(0, 10))

        self.tk.Button(
            card,
            text="Open App Manual & Guide",
            command=self._show_manual_dialog,
            bg=p.surface_alt,
            fg=p.text,
            relief=self.tk.FLAT,
            font=("Segoe UI", 9),
            padx=14,
            pady=6,
            width=26,
            cursor="hand2",
        ).pack(pady=(0, 16))

        self.tk.Label(
            card,
            text=f"Windows Edition v{self.app_version} • Project: {self.config.project_id}",
            bg=p.surface,
            fg=p.text_muted,
            font=("Segoe UI", 8),
        ).pack()

    def _start_google_signin(self) -> None:
        if self.auth_bridge is not None:
            self.auth_bridge.cancel()
        self._google_btn.configure(state=self.tk.DISABLED, text="Waiting for browser sign-in...")
        self._signin_status_var.set("Browser opened. Complete Google Sign-In to continue.")
        if not self._signin_status_lbl.winfo_ismapped():
            self._signin_status_lbl.pack(pady=(0, 12))

        bridge = GoogleBrowserAuthSession(self.config)
        self.auth_bridge = bridge

        def _worker() -> None:
            session, err = bridge.start_and_wait(timeout_seconds=180)
            if self._closing:
                return

            def _finish() -> None:
                self.auth_bridge = None
                if session and session.is_valid:
                    self.settings.save_session(session)
                    self._init_client_and_workspace(session)
                else:
                    self._render_signin_screen(status_text=err or "Sign-in failed.", is_error=True)

            self.root.after(0, _finish)

        threading.Thread(target=_worker, daemon=True).start()

    # ── Authenticated Workspace ───────────────────────────────────────────────
    def _init_client_and_workspace(self, session: DesktopSession) -> None:
        self.session = session
        self.client = FirestoreDesktopClient(
            config=self.config,
            session=session,
            on_session_refreshed=self.settings.save_session,
        )
        self._render_workspace_shell()
        self._trigger_initial_sync()

    def _trigger_initial_sync(self) -> None:
        client = self.client
        if client is None:
            return

        def _worker() -> None:
            try:
                profile = client.ensure_user_profile() or {}
                users = client.fetch_directory_users()
                chats = client.fetch_user_chats()
                channels = client.fetch_channels()
                calls = client.fetch_calls()
                if self._closing:
                    return

                def _apply() -> None:
                    self.user_profile = profile
                    self.directory_users = users
                    self.users_by_id = {str(u.get("userId") or u.get("_docId")): u for u in users}
                    self.chats = chats
                    self.channels = channels
                    self.calls = calls
                    if self.selected_chat_id is None and self.chats:
                        self.selected_chat_id = str(self.chats[0].get("id") or self.chats[0].get("_docId"))
                    self._refresh_sidebar_list()
                    self._refresh_right_pane()
                    self._fetch_active_chat_messages()
                    self._schedule_poll()

                self.root.after(0, _apply)
            except Exception as exc:
                if not self._closing:
                    self.root.after(
                        0,
                        lambda: self._set_status_bar(f"Sync notice: {exc}", is_error=True),
                    )
                    self.root.after(0, self._schedule_poll)

        threading.Thread(target=_worker, daemon=True).start()

    def _schedule_poll(self) -> None:
        if self._closing or self.client is None:
            return
        if self._poll_job is not None:
            try:
                self.root.after_cancel(self._poll_job)
            except Exception:
                pass
        self._poll_job = self.root.after(3500, self._run_background_sync)

    def _run_background_sync(self) -> None:
        if self._closing or self.client is None:
            return
        if self._sync_in_flight:
            self._schedule_poll()
            return
        self._sync_in_flight = True
        client = self.client
        active_chat = self._get_selected_chat()
        active_channel_id = self.selected_channel_id

        def _worker() -> None:
            try:
                users = client.fetch_directory_users()
                chats = client.fetch_user_chats()
                calls = client.fetch_calls()
                msgs = None
                if active_chat is not None:
                    cid = str(active_chat.get("id") or active_chat.get("_docId"))
                    is_grp = bool(active_chat.get("_isGroup") or active_chat.get("type") == "group")
                    msgs = client.fetch_messages(cid, is_group=is_grp)
                posts = None
                if self.active_tab == "channels" and active_channel_id:
                    posts = client.fetch_channel_posts(active_channel_id)

                if self._closing:
                    return

                def _apply() -> None:
                    self._sync_in_flight = False
                    self.directory_users = users
                    self.users_by_id = {str(u.get("userId") or u.get("_docId")): u for u in users}
                    self.chats = chats
                    self.calls = calls
                    if msgs is not None and msgs != self.messages:
                        self.messages = msgs
                        if self.active_tab == "chats":
                            self._render_messages_view()
                    if posts is not None and posts != self.channel_posts:
                        self.channel_posts = posts
                        if self.active_tab == "channels":
                            self._refresh_right_pane()
                    self._refresh_sidebar_list()
                    self._set_status_bar("Synced with SAT Cloud Firestore")
                    self._schedule_poll()

                self.root.after(0, _apply)
            except Exception as exc:
                def _on_err() -> None:
                    self._sync_in_flight = False
                    self._set_status_bar(f"Sync paused: {exc}", is_error=True)
                    self._schedule_poll()

                if not self._closing:
                    self.root.after(0, _on_err)

        threading.Thread(target=_worker, daemon=True).start()

    def _render_workspace_shell(self) -> None:
        self._clear_container()
        p = self.palette
        self.root.configure(bg=p.bg)
        self.main_container.configure(bg=p.bg)

        # Top header bar
        top = self.tk.Frame(
            self.main_container,
            bg=p.surface,
            highlightbackground=p.border,
            highlightthickness=1,
            height=50,
        )
        top.pack(fill=self.tk.X, side=self.tk.TOP)

        display = (self.session.display_name or self.session.email or "SAT User") if self.session else "SAT User"
        self.tk.Label(
            top,
            text=f"  {APP_NAME} Desktop",
            bg=p.surface,
            fg=p.text,
            font=("Segoe UI", 12, "bold"),
        ).pack(side=self.tk.LEFT, pady=10)

        self._status_bar_var = self.tk.StringVar(value=f"Signed in as {display}")
        self._status_bar_lbl = self.tk.Label(
            top,
            textvariable=self._status_bar_var,
            bg=p.surface,
            fg=p.teal,
            font=("Segoe UI", 9),
        )
        self._status_bar_lbl.pack(side=self.tk.RIGHT, padx=14)

        # Body split
        body = self.tk.Frame(self.main_container, bg=p.bg)
        body.pack(fill=self.tk.BOTH, expand=True)

        # Left sidebar
        self.sidebar_frame = self.tk.Frame(
            body,
            bg=p.surface,
            width=330,
            highlightbackground=p.border,
            highlightthickness=1,
        )
        self.sidebar_frame.pack(side=self.tk.LEFT, fill=self.tk.Y)
        self.sidebar_frame.pack_propagate(False)

        # Nav tabs row
        tabs_row = self.tk.Frame(self.sidebar_frame, bg=p.surface, pady=8, padx=6)
        tabs_row.pack(fill=self.tk.X)
        self._tab_buttons: dict[str, Any] = {}
        for tab_id, label in [
            ("chats", "Chats"),
            ("contacts", "Contacts"),
            ("channels", "Channels"),
            ("calls", "Calls"),
            ("settings", "Settings"),
        ]:
            btn = self.tk.Button(
                tabs_row,
                text=label,
                command=lambda tid=tab_id: self._switch_tab(tid),
                relief=self.tk.FLAT,
                font=("Segoe UI", 9, "bold"),
                padx=8,
                pady=6,
                cursor="hand2",
            )
            btn.pack(side=self.tk.LEFT, expand=True, fill=self.tk.X, padx=2)
            self._tab_buttons[tab_id] = btn

        # Sidebar filter
        filter_row = self.tk.Frame(self.sidebar_frame, bg=p.surface, padx=10, pady=4)
        filter_row.pack(fill=self.tk.X)
        self._sidebar_filter_var = self.tk.StringVar(value=self.sidebar_filter)
        self._sidebar_filter_var.trace_add("write", self._on_sidebar_filter_change)
        self.tk.Entry(
            filter_row,
            textvariable=self._sidebar_filter_var,
            bg=p.surface_alt,
            fg=p.text,
            insertbackground=p.teal,
            relief=self.tk.FLAT,
            font=("Segoe UI", 10),
        ).pack(fill=self.tk.X, ipady=6, ipadx=8)

        # Scrollable sidebar listbox
        list_wrap = self.tk.Frame(self.sidebar_frame, bg=p.surface, padx=8, pady=6)
        list_wrap.pack(fill=self.tk.BOTH, expand=True)
        self.sidebar_listbox = self.tk.Listbox(
            list_wrap,
            bg=p.surface,
            fg=p.text,
            selectbackground=p.accent,
            selectforeground="#FFFFFF",
            activestyle="none",
            relief=self.tk.FLAT,
            borderwidth=0,
            highlightthickness=0,
            font=("Segoe UI", 10),
        )
        self.sidebar_listbox.pack(fill=self.tk.BOTH, expand=True)
        self.sidebar_listbox.bind("<<ListboxSelect>>", self._on_sidebar_select)
        self._sidebar_keys: list[str] = []

        # Right main pane
        self.right_pane = self.tk.Frame(body, bg=p.bg)
        self.right_pane.pack(side=self.tk.RIGHT, fill=self.tk.BOTH, expand=True)

        self._update_tab_styles()
        self._refresh_sidebar_list()
        self._refresh_right_pane()

    def _set_status_bar(self, text: str, is_error: bool = False) -> None:
        if hasattr(self, "_status_bar_var"):
            self._status_bar_var.set(text)
            self._status_bar_lbl.configure(fg=self.palette.danger if is_error else self.palette.teal)

    def _update_tab_styles(self) -> None:
        p = self.palette
        for tid, btn in self._tab_buttons.items():
            if tid == self.active_tab:
                btn.configure(bg=p.accent, fg="#FFFFFF")
            else:
                btn.configure(bg=p.surface_alt, fg=p.text)

    def _switch_tab(self, tab_id: str) -> None:
        self.active_tab = tab_id
        self._update_tab_styles()
        self._refresh_sidebar_list()
        self._refresh_right_pane()

    def _on_sidebar_filter_change(self, *_args) -> None:
        self.sidebar_filter = self._sidebar_filter_var.get().strip().lower()
        self._refresh_sidebar_list()

    def _get_selected_chat(self) -> dict[str, Any] | None:
        if not self.selected_chat_id:
            return None
        for ch in self.chats:
            if str(ch.get("id") or ch.get("_docId")) == self.selected_chat_id:
                return ch
        return None

    def _refresh_sidebar_list(self) -> None:
        if not hasattr(self, "sidebar_listbox"):
            return
        self.sidebar_listbox.delete(0, self.tk.END)
        self._sidebar_keys = []
        uid = self.session.uid if self.session else ""
        q = self.sidebar_filter

        if self.active_tab == "chats":
            for chat in self.chats:
                cid = str(chat.get("id") or chat.get("_docId") or "")
                title = resolve_chat_display_name(chat, uid, self.users_by_id)
                preview = str(chat.get("lastMessageText") or "").strip().replace("\n", " ")
                if q and q not in title.lower() and q not in preview.lower():
                    continue
                pin_prefix = "📌 " if chat.get("isPinned") else ""
                grp_prefix = "[Group] " if (chat.get("_isGroup") or chat.get("type") == "group") else ""
                ts = format_timestamp_short(chat.get("lastTimestamp") or chat.get("updatedAt"))
                suffix = f" ({ts})" if ts else ""
                label = f"{pin_prefix}{grp_prefix}{title}{suffix}"
                if preview:
                    label = f"{label} — {preview[:34]}"
                self.sidebar_listbox.insert(self.tk.END, label)
                self._sidebar_keys.append(cid)
                if cid == self.selected_chat_id:
                    idx = len(self._sidebar_keys) - 1
                    self.sidebar_listbox.selection_set(idx)
        elif self.active_tab == "contacts":
            for user in self.directory_users:
                user_id = str(user.get("userId") or user.get("_docId") or "")
                if user_id == uid:
                    continue
                name = str(user.get("displayName") or user.get("email") or user_id)
                email = str(user.get("email") or "")
                sec = str(user.get("secondaryUsername") or "")
                if q and q not in name.lower() and q not in email.lower() and q not in sec.lower():
                    continue
                status = str(user.get("availabilityStatus") or ("Available" if user.get("isOnline") else "Offline"))
                dot = "●" if user.get("isOnline") else "○"
                self.sidebar_listbox.insert(self.tk.END, f"{dot} {name} [{status}]")
                self._sidebar_keys.append(user_id)
        elif self.active_tab == "channels":
            for ch in self.channels:
                cid = str(ch.get("id") or ch.get("_docId") or "")
                name = str(ch.get("name") or "Channel")
                if q and q not in name.lower():
                    continue
                self.sidebar_listbox.insert(self.tk.END, f"📢 {name}")
                self._sidebar_keys.append(cid)
                if cid == self.selected_channel_id:
                    self.sidebar_listbox.selection_set(len(self._sidebar_keys) - 1)
        elif self.active_tab == "calls":
            for call in self.calls:
                call_id = str(call.get("id") or call.get("_docId") or "")
                peer = (
                    call.get("calleeName")
                    if call.get("callerId") == uid
                    else call.get("callerName")
                ) or "User"
                if q and q not in str(peer).lower():
                    continue
                icon = "📹" if call.get("callType") == "video" else "📞"
                st = str(call.get("status") or "ended").title()
                self.sidebar_listbox.insert(self.tk.END, f"{icon} {peer} — {st}")
                self._sidebar_keys.append(call_id)
        else:
            for key, label in [
                ("profile", "👤 Profile & Availability"),
                ("theme", "🎨 Theme (System / Light / Dark)"),
                ("manual", "📘 App Manual & User Guide"),
            ]:
                self.sidebar_listbox.insert(self.tk.END, label)
                self._sidebar_keys.append(key)

    def _on_sidebar_select(self, _event=None) -> None:
        sel = self.sidebar_listbox.curselection()
        if not sel:
            return
        idx = sel[0]
        if idx >= len(self._sidebar_keys):
            return
        key = self._sidebar_keys[idx]

        if self.active_tab == "chats":
            if key != self.selected_chat_id:
                self.selected_chat_id = key
                self.reply_to_msg = None
                self.chat_search_query = ""
                self.chat_search_active = False
                self.messages = []
                self._refresh_right_pane()
                self._fetch_active_chat_messages()
        elif self.active_tab == "contacts":
            peer = self.users_by_id.get(key)
            if peer:
                self._open_direct_chat_with(peer)
        elif self.active_tab == "channels":
            self.selected_channel_id = key
            self._fetch_channel_posts(key)
        elif self.active_tab == "settings":
            self._refresh_right_pane()

    def _fetch_active_chat_messages(self) -> None:
        chat = self._get_selected_chat()
        client = self.client
        if not chat or not client:
            return
        cid = str(chat.get("id") or chat.get("_docId"))
        is_grp = bool(chat.get("_isGroup") or chat.get("type") == "group")

        def _worker() -> None:
            try:
                msgs = client.fetch_messages(cid, is_group=is_grp)
                if not self._closing and self.selected_chat_id == cid:
                    self.root.after(0, lambda: self._apply_fetched_messages(msgs))
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Failed loading messages: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    def _apply_fetched_messages(self, msgs: list[dict[str, Any]]) -> None:
        self.messages = msgs
        if self.active_tab == "chats":
            self._render_messages_view()

    def _fetch_channel_posts(self, channel_id: str) -> None:
        client = self.client
        if not client:
            return

        def _worker() -> None:
            try:
                posts = client.fetch_channel_posts(channel_id)
                if not self._closing and self.selected_channel_id == channel_id:
                    def _apply() -> None:
                        self.channel_posts = posts
                        self._refresh_right_pane()

                    self.root.after(0, _apply)
            except Exception:
                pass

        threading.Thread(target=_worker, daemon=True).start()

    def _open_direct_chat_with(self, peer: dict[str, Any]) -> None:
        client = self.client
        if not client:
            return
        my_name = str(
            self.user_profile.get("displayName")
            or (self.session.display_name if self.session else "")
            or "SAT User"
        )
        self._set_status_bar("Opening conversation...")

        def _worker() -> None:
            try:
                chat = client.start_direct_chat(my_name, peer)
                chats = client.fetch_user_chats()
                cid = str(chat.get("id") or chat.get("_docId"))
                if not self._closing:
                    def _apply() -> None:
                        self.chats = chats
                        self.active_tab = "chats"
                        self.selected_chat_id = cid
                        self._update_tab_styles()
                        self._refresh_sidebar_list()
                        self._refresh_right_pane()
                        self._fetch_active_chat_messages()

                    self.root.after(0, _apply)
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Unable to open chat: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    # ── Right Pane Rendering ──────────────────────────────────────────────────
    def _refresh_right_pane(self) -> None:
        for child in list(self.right_pane.winfo_children()):
            child.destroy()

        if self.active_tab == "chats":
            self._render_chat_pane()
        elif self.active_tab == "contacts":
            self._render_contacts_pane()
        elif self.active_tab == "channels":
            self._render_channels_pane()
        elif self.active_tab == "calls":
            self._render_calls_pane()
        else:
            self._render_settings_pane()

    def _render_chat_pane(self) -> None:
        p = self.palette
        chat = self._get_selected_chat()
        if not chat:
            empty = self.tk.Frame(self.right_pane, bg=p.bg)
            empty.pack(fill=self.tk.BOTH, expand=True)
            self.tk.Label(
                empty,
                text="Select a conversation on the left, or switch to Contacts to start a chat.",
                bg=p.bg,
                fg=p.text_muted,
                font=("Segoe UI", 12),
            ).pack(expand=True)
            return

        uid = self.session.uid if self.session else ""
        title = resolve_chat_display_name(chat, uid, self.users_by_id)
        peer_id = resolve_peer_id(chat, uid)
        peer = self.users_by_id.get(peer_id)
        is_pinned = bool(chat.get("isPinned", False))

        # Chat header
        header = self.tk.Frame(
            self.right_pane,
            bg=p.surface,
            highlightbackground=p.border,
            highlightthickness=1,
            padx=16,
            pady=10,
        )
        header.pack(fill=self.tk.X)

        info_col = self.tk.Frame(header, bg=p.surface)
        info_col.pack(side=self.tk.LEFT, fill=self.tk.X, expand=True)
        self.tk.Label(
            info_col,
            text=title,
            bg=p.surface,
            fg=p.text,
            font=("Segoe UI", 13, "bold"),
            anchor=self.tk.W,
        ).pack(anchor=self.tk.W)
        sub = "Group Room"
        if peer:
            sub = str(peer.get("availabilityStatus") or ("Online" if peer.get("isOnline") else "Offline"))
        self.tk.Label(
            info_col,
            text=sub,
            bg=p.surface,
            fg=p.teal if peer and peer.get("isOnline") else p.text_muted,
            font=("Segoe UI", 9),
            anchor=self.tk.W,
        ).pack(anchor=self.tk.W)

        actions = self.tk.Frame(header, bg=p.surface)
        actions.pack(side=self.tk.RIGHT)
        for btn_text, cmd in [
            ("Unpin" if is_pinned else "Pin", lambda: self._toggle_pin_selected(chat)),
            ("Search", self._toggle_chat_search),
            ("Voice Call", lambda: self._initiate_call(chat, "audio")),
            ("Video Call", lambda: self._initiate_call(chat, "video")),
        ]:
            self.tk.Button(
                actions,
                text=btn_text,
                command=cmd,
                bg=p.surface_alt,
                fg=p.text,
                relief=self.tk.FLAT,
                font=("Segoe UI", 9, "bold"),
                padx=10,
                pady=5,
                cursor="hand2",
            ).pack(side=self.tk.LEFT, padx=3)

        # In-chat keyword search bar
        if self.chat_search_active:
            search_bar = self.tk.Frame(
                self.right_pane,
                bg=p.surface_alt,
                padx=12,
                pady=6,
            )
            search_bar.pack(fill=self.tk.X)

            self.tk.Label(
                search_bar,
                text="Search history:",
                bg=p.surface_alt,
                fg=p.text,
                font=("Segoe UI", 9, "bold"),
            ).pack(side=self.tk.LEFT, padx=(0, 8))

            self._chat_search_var = self.tk.StringVar(value=self.chat_search_query)
            self._chat_search_var.trace_add("write", self._on_chat_search_changed)
            search_entry = self.tk.Entry(
                search_bar,
                textvariable=self._chat_search_var,
                bg=p.surface,
                fg=p.text,
                insertbackground=p.teal,
                relief=self.tk.FLAT,
                font=("Segoe UI", 10),
                width=28,
            )
            search_entry.pack(side=self.tk.LEFT, ipady=4, ipadx=6)
            search_entry.focus_set()

            self._search_count_lbl = self.tk.Label(
                search_bar,
                text="",
                bg=p.surface_alt,
                fg=p.teal,
                font=("Segoe UI", 9, "bold"),
                padx=8,
            )
            self._search_count_lbl.pack(side=self.tk.LEFT)

            self.tk.Button(
                search_bar,
                text="↑ Prev",
                command=lambda: self._step_chat_search(-1),
                bg=p.surface,
                fg=p.text,
                relief=self.tk.FLAT,
                padx=8,
                pady=3,
            ).pack(side=self.tk.LEFT, padx=2)
            self.tk.Button(
                search_bar,
                text="↓ Next",
                command=lambda: self._step_chat_search(1),
                bg=p.surface,
                fg=p.text,
                relief=self.tk.FLAT,
                padx=8,
                pady=3,
            ).pack(side=self.tk.LEFT, padx=2)
            self.tk.Button(
                search_bar,
                text="Close",
                command=self._close_chat_search,
                bg=p.surface,
                fg=p.text_muted,
                relief=self.tk.FLAT,
                padx=8,
                pady=3,
            ).pack(side=self.tk.RIGHT)

        # Messages transcript area
        msg_wrap = self.tk.Frame(self.right_pane, bg=p.bg, padx=14, pady=10)
        msg_wrap.pack(fill=self.tk.BOTH, expand=True)

        self.messages_text = self.tk.Text(
            msg_wrap,
            bg=p.bg,
            fg=p.text,
            relief=self.tk.FLAT,
            wrap=self.tk.WORD,
            font=("Segoe UI", 10),
            padx=12,
            pady=10,
            state=self.tk.DISABLED,
            cursor="arrow",
        )
        scroll = self.tk.Scrollbar(msg_wrap, command=self.messages_text.yview)
        self.messages_text.configure(yscrollcommand=scroll.set)
        scroll.pack(side=self.tk.RIGHT, fill=self.tk.Y)
        self.messages_text.pack(side=self.tk.LEFT, fill=self.tk.BOTH, expand=True)
        self.messages_text.bind("<Button-3>", self._on_message_right_click)

        # Reply bar
        if self.reply_to_msg:
            reply_bar = self.tk.Frame(self.right_pane, bg=p.surface_alt, padx=14, pady=6)
            reply_bar.pack(fill=self.tk.X)
            r_sender = self.reply_to_msg.get("senderName") or "User"
            r_text = str(self.reply_to_msg.get("text") or "")[:90]
            self.tk.Label(
                reply_bar,
                text=f"Replying to {r_sender}: {r_text}",
                bg=p.surface_alt,
                fg=p.teal,
                font=("Segoe UI", 9),
                anchor=self.tk.W,
            ).pack(side=self.tk.LEFT, fill=self.tk.X, expand=True)
            self.tk.Button(
                reply_bar,
                text="✕",
                command=self._clear_reply,
                bg=p.surface_alt,
                fg=p.text_muted,
                relief=self.tk.FLAT,
            ).pack(side=self.tk.RIGHT)

        # Composer
        composer = self.tk.Frame(
            self.right_pane,
            bg=p.surface,
            highlightbackground=p.border,
            highlightthickness=1,
            padx=12,
            pady=10,
        )
        composer.pack(fill=self.tk.X, side=self.tk.BOTTOM)

        self.composer_text = self.tk.Text(
            composer,
            height=2,
            bg=p.surface_alt,
            fg=p.text,
            insertbackground=p.teal,
            relief=self.tk.FLAT,
            font=("Segoe UI", 10),
            wrap=self.tk.WORD,
            padx=10,
            pady=6,
        )
        self.composer_text.pack(side=self.tk.LEFT, fill=self.tk.X, expand=True, padx=(0, 10))
        self.composer_text.bind("<Return>", self._on_composer_enter)

        self.tk.Button(
            composer,
            text="Send",
            command=self._send_current_message,
            bg=p.accent,
            fg="#FFFFFF",
            activebackground=p.teal,
            relief=self.tk.FLAT,
            font=("Segoe UI", 10, "bold"),
            padx=18,
            pady=8,
            cursor="hand2",
        ).pack(side=self.tk.RIGHT)

        self._render_messages_view()

    def _render_messages_view(self) -> None:
        if not hasattr(self, "messages_text"):
            return
        p = self.palette
        uid = self.session.uid if self.session else ""
        query = self.chat_search_query.strip() if self.chat_search_active else ""
        visible_msgs = filter_chat_messages(self.messages, query)

        if hasattr(self, "_search_count_lbl"):
            if not query:
                self._search_count_lbl.configure(text="")
            elif not visible_msgs:
                self._search_count_lbl.configure(text="0/0")
            else:
                idx = max(0, min(self.chat_search_index, len(visible_msgs) - 1))
                self.chat_search_index = idx
                self._search_count_lbl.configure(text=f"{idx + 1}/{len(visible_msgs)}")

        t = self.messages_text
        t.configure(state=self.tk.NORMAL)
        t.delete("1.0", self.tk.END)
        t.tag_configure("sender_me", foreground=p.teal, font=("Segoe UI", 9, "bold"))
        t.tag_configure("sender_peer", foreground=p.accent, font=("Segoe UI", 9, "bold"))
        t.tag_configure("meta", foreground=p.text_muted, font=("Segoe UI", 8))
        t.tag_configure("reply", foreground=p.text_muted, font=("Segoe UI", 9, "italic"))
        t.tag_configure("body", foreground=p.text, font=("Segoe UI", 10))
        t.tag_configure("deleted", foreground=p.text_muted, font=("Segoe UI", 9, "italic"))
        t.tag_configure("match_hl", background=p.highlight_bg, foreground=p.highlight_fg)
        t.tag_configure("active_msg", background=p.surface_alt)

        self._message_line_map = []
        active_msg_line = None

        if query and not visible_msgs:
            t.insert(self.tk.END, f'No messages matching "{query}".\n', "meta")
        elif not visible_msgs:
            t.insert(self.tk.END, "No messages yet. Say hello!\n", "meta")
        else:
            for i, msg in enumerate(visible_msgs):
                start_line = int(t.index(self.tk.END).split(".")[0]) - 1
                is_me = str(msg.get("senderId") or "") == uid
                sender = "You" if is_me else str(msg.get("senderName") or "User")
                ts = format_timestamp_short(msg.get("createdAt"))
                t.insert(self.tk.END, sender, "sender_me" if is_me else "sender_peer")
                if ts:
                    t.insert(self.tk.END, f"  {ts}", "meta")
                t.insert(self.tk.END, "\n")

                if msg.get("replyToText"):
                    r_sender = msg.get("replyToSender") or "User"
                    t.insert(self.tk.END, f"  ↳ {r_sender}: {msg['replyToText']}\n", "reply")

                if msg.get("deleted"):
                    t.insert(self.tk.END, "This message was deleted.\n", "deleted")
                else:
                    m_type = str(msg.get("type") or "text")
                    body_text = str(msg.get("text") or "")
                    if m_type == "audio":
                        dur = msg.get("durationSeconds") or 0
                        body_text = f"🎤 Voice clip ({dur}s)" + (f" — {body_text}" if body_text else "")
                    elif m_type == "image":
                        body_text = "🖼️ Photo" + (f" — {body_text}" if body_text else "")
                    elif m_type == "video":
                        body_text = "🎬 Video clip" + (f" — {body_text}" if body_text else "")
                    elif m_type == "file":
                        fname = msg.get("fileName") or "Attachment"
                        body_text = f"📎 {fname}" + (f" — {body_text}" if body_text else "")

                    line_start_idx = t.index(self.tk.END + "-1c")
                    t.insert(self.tk.END, body_text + "\n", "body")
                    if query:
                        lower_body = body_text.lower()
                        lower_q = query.lower()
                        pos = 0
                        while True:
                            found = lower_body.find(lower_q, pos)
                            if found < 0:
                                break
                            s_idx = f"{line_start_idx}+{found}c"
                            e_idx = f"{line_start_idx}+{found + len(query)}c"
                            t.tag_add("match_hl", s_idx, e_idx)
                            pos = found + max(1, len(query))

                reactions = msg.get("reactions") or {}
                if isinstance(reactions, dict) and reactions:
                    counts: dict[str, int] = {}
                    for em in reactions.values():
                        counts[str(em)] = counts.get(str(em), 0) + 1
                    badge = "  ".join(f"{em} {cnt}" for em, cnt in counts.items())
                    t.insert(self.tk.END, f"  [{badge}]\n", "meta")

                t.insert(self.tk.END, "\n")
                end_line = int(t.index(self.tk.END).split(".")[0]) - 1
                self._message_line_map.append((start_line, end_line, msg))

                if query and i == self.chat_search_index:
                    t.tag_add("active_msg", f"{start_line}.0", f"{end_line}.0")
                    active_msg_line = f"{start_line}.0"

        if active_msg_line:
            t.see(active_msg_line)
        else:
            t.see(self.tk.END)
        t.configure(state=self.tk.DISABLED)

    def _on_message_right_click(self, event) -> None:
        if not hasattr(self, "messages_text"):
            return
        index = self.messages_text.index(f"@{event.x},{event.y}")
        line_no = int(index.split(".")[0])
        target_msg = None
        for start_l, end_l, msg in self._message_line_map:
            if start_l <= line_no <= end_l:
                target_msg = msg
                break
        if target_msg is None or target_msg.get("deleted"):
            return

        menu = self.tk.Menu(self.root, tearoff=0)
        menu.add_command(label="Reply", command=lambda: self._set_reply(target_msg))
        for emoji in ["👍", "❤️", "😂", "🔥", "🎉"]:
            menu.add_command(
                label=f"React {emoji}",
                command=lambda em=emoji: self._react_to_message(target_msg, em),
            )
        if self.session and target_msg.get("senderId") == self.session.uid:
            menu.add_separator()
            menu.add_command(
                label="Delete Message",
                command=lambda: self._delete_message(target_msg),
            )
        menu.tk_popup(event.x_root, event.y_root)

    def _set_reply(self, msg: dict[str, Any]) -> None:
        self.reply_to_msg = msg
        self._refresh_right_pane()

    def _clear_reply(self) -> None:
        self.reply_to_msg = None
        self._refresh_right_pane()

    def _react_to_message(self, msg: dict[str, Any], emoji: str) -> None:
        chat = self._get_selected_chat()
        client = self.client
        if not chat or not client:
            return
        cid = str(chat.get("id") or chat.get("_docId"))
        is_grp = bool(chat.get("_isGroup") or chat.get("type") == "group")

        def _worker() -> None:
            try:
                client.toggle_reaction(cid, is_grp, msg, emoji)
                msgs = client.fetch_messages(cid, is_group=is_grp)
                if not self._closing:
                    self.root.after(0, lambda: self._apply_fetched_messages(msgs))
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Reaction failed: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    def _delete_message(self, msg: dict[str, Any]) -> None:
        chat = self._get_selected_chat()
        client = self.client
        if not chat or not client:
            return
        cid = str(chat.get("id") or chat.get("_docId"))
        is_grp = bool(chat.get("_isGroup") or chat.get("type") == "group")
        mid = str(msg.get("id") or msg.get("_docId"))

        def _worker() -> None:
            try:
                client.delete_message(cid, is_grp, mid)
                msgs = client.fetch_messages(cid, is_group=is_grp)
                if not self._closing:
                    self.root.after(0, lambda: self._apply_fetched_messages(msgs))
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Delete failed: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    def _on_composer_enter(self, event) -> str | None:
        if event.state & 0x1:  # Shift+Enter adds newline
            return None
        self._send_current_message()
        return "break"

    def _send_current_message(self) -> None:
        chat = self._get_selected_chat()
        client = self.client
        if not chat or not client or not hasattr(self, "composer_text"):
            return
        text = self.composer_text.get("1.0", self.tk.END).strip()
        if not text:
            return
        self.composer_text.delete("1.0", self.tk.END)
        reply = self.reply_to_msg
        self.reply_to_msg = None
        if reply is not None:
            self._refresh_right_pane()
        sender_name = str(
            self.user_profile.get("displayName")
            or (self.session.display_name if self.session else "")
            or "SAT User"
        )
        cid = str(chat.get("id") or chat.get("_docId"))
        is_grp = bool(chat.get("_isGroup") or chat.get("type") == "group")

        def _worker() -> None:
            try:
                client.send_message(chat, sender_name, text, reply_to=reply)
                msgs = client.fetch_messages(cid, is_group=is_grp)
                chats = client.fetch_user_chats()
                if not self._closing:
                    def _apply() -> None:
                        self.chats = chats
                        self.messages = msgs
                        self._refresh_sidebar_list()
                        self._render_messages_view()

                    self.root.after(0, _apply)
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Send failed: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    def _toggle_pin_selected(self, chat: dict[str, Any]) -> None:
        client = self.client
        if not client:
            return
        cid = str(chat.get("id") or chat.get("_docId"))
        new_pinned = not bool(chat.get("isPinned", False))

        def _worker() -> None:
            try:
                client.toggle_chat_pin(cid, new_pinned)
                chats = client.fetch_user_chats()
                if not self._closing:
                    def _apply() -> None:
                        self.chats = chats
                        self._refresh_sidebar_list()
                        self._refresh_right_pane()

                    self.root.after(0, _apply)
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Pin failed: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    def _toggle_chat_search(self) -> None:
        self.chat_search_active = not self.chat_search_active
        if not self.chat_search_active:
            self.chat_search_query = ""
        self._refresh_right_pane()

    def _close_chat_search(self) -> None:
        self.chat_search_active = False
        self.chat_search_query = ""
        self._refresh_right_pane()

    def _on_chat_search_changed(self, *_args) -> None:
        self.chat_search_query = self._chat_search_var.get()
        visible = filter_chat_messages(self.messages, self.chat_search_query)
        self.chat_search_index = max(0, len(visible) - 1)
        self._render_messages_view()

    def _step_chat_search(self, delta: int) -> None:
        visible = filter_chat_messages(self.messages, self.chat_search_query)
        if not visible:
            return
        self.chat_search_index = (self.chat_search_index + delta) % len(visible)
        self._render_messages_view()

    def _initiate_call(self, chat: dict[str, Any], call_type: str) -> None:
        client = self.client
        uid = self.session.uid if self.session else ""
        if not client or not uid:
            return
        peer_id = resolve_peer_id(chat, uid)
        if not peer_id:
            self.messagebox.showinfo("Calls", "Direct 1-on-1 calls require a direct conversation partner.", parent=self.root)
            return
        peer_name = resolve_chat_display_name(chat, uid, self.users_by_id)
        my_name = str(
            self.user_profile.get("displayName")
            or (self.session.display_name if self.session else "")
            or "SAT User"
        )
        cid = str(chat.get("id") or chat.get("_docId"))

        def _worker() -> None:
            try:
                call = client.start_call(my_name, peer_id, peer_name, call_type=call_type, chat_id=cid)
                calls = client.fetch_calls()
                if not self._closing:
                    def _show() -> None:
                        self.calls = calls
                        self._set_status_bar(f"Signaled {call_type} call to {peer_name}")
                        self.messagebox.showinfo(
                            "Call Signaled",
                            f"Sent {call_type} call ring to {peer_name} (ID: {call.get('id')}).\n"
                            "They will receive an incoming call alert on their SAT Messenger device.",
                            parent=self.root,
                        )

                    self.root.after(0, _show)
            except Exception as exc:
                if not self._closing:
                    self.root.after(0, lambda: self._set_status_bar(f"Call failed: {exc}", is_error=True))

        threading.Thread(target=_worker, daemon=True).start()

    # ── Secondary Panes ───────────────────────────────────────────────────────
    def _render_contacts_pane(self) -> None:
        p = self.palette
        wrap = self.tk.Frame(self.right_pane, bg=p.bg, padx=24, pady=20)
        wrap.pack(fill=self.tk.BOTH, expand=True)
        self.tk.Label(
            wrap,
            text="Contacts Directory",
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 16, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 12))
        self.tk.Label(
            wrap,
            text="Click any colleague on the left sidebar to open or start a direct chat.",
            bg=p.bg,
            fg=p.text_muted,
            font=("Segoe UI", 10),
        ).pack(anchor=self.tk.W)

    def _render_channels_pane(self) -> None:
        p = self.palette
        wrap = self.tk.Frame(self.right_pane, bg=p.bg, padx=20, pady=16)
        wrap.pack(fill=self.tk.BOTH, expand=True)

        channel = next(
            (c for c in self.channels if str(c.get("id") or c.get("_docId")) == self.selected_channel_id),
            None,
        )
        if not channel:
            self.tk.Label(
                wrap,
                text="Select a broadcast channel on the left to read posts.",
                bg=p.bg,
                fg=p.text_muted,
                font=("Segoe UI", 11),
            ).pack(expand=True)
            return

        self.tk.Label(
            wrap,
            text=str(channel.get("name") or "Channel"),
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 16, "bold"),
        ).pack(anchor=self.tk.W)
        self.tk.Label(
            wrap,
            text=str(channel.get("description") or ""),
            bg=p.bg,
            fg=p.text_muted,
            font=("Segoe UI", 10),
        ).pack(anchor=self.tk.W, pady=(2, 12))

        feed = self.tk.Text(
            wrap,
            bg=p.surface,
            fg=p.text,
            relief=self.tk.FLAT,
            wrap=self.tk.WORD,
            padx=12,
            pady=10,
            font=("Segoe UI", 10),
        )
        feed.pack(fill=self.tk.BOTH, expand=True)
        if not self.channel_posts:
            feed.insert(self.tk.END, "No posts in this channel yet.")
        else:
            for post in self.channel_posts:
                author = post.get("authorName") or "Admin"
                ts = format_timestamp_short(post.get("createdAt"))
                feed.insert(self.tk.END, f"{author} ({ts})\n{post.get('text') or ''}\n\n")
        feed.configure(state=self.tk.DISABLED)

    def _render_calls_pane(self) -> None:
        p = self.palette
        uid = self.session.uid if self.session else ""
        wrap = self.tk.Frame(self.right_pane, bg=p.bg, padx=20, pady=16)
        wrap.pack(fill=self.tk.BOTH, expand=True)

        self.tk.Label(
            wrap,
            text="Call History & Signaling",
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 16, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 10))

        box = self.tk.Text(
            wrap,
            bg=p.surface,
            fg=p.text,
            relief=self.tk.FLAT,
            wrap=self.tk.WORD,
            padx=12,
            pady=10,
            font=("Segoe UI", 10),
        )
        box.pack(fill=self.tk.BOTH, expand=True)
        if not self.calls:
            box.insert(self.tk.END, "No call history yet. Start a voice or video call from any chat.")
        else:
            for call in self.calls:
                is_out = call.get("callerId") == uid
                peer = call.get("calleeName") if is_out else call.get("callerName")
                direction = "Outgoing" if is_out else "Incoming"
                ctype = str(call.get("callType") or "audio").title()
                status = str(call.get("status") or "ended").title()
                dur = int(call.get("durationSeconds") or 0)
                ts = format_timestamp_short(call.get("startedAt") or call.get("createdAt"))
                box.insert(self.tk.END, f"{direction} {ctype} Call — {peer} [{status}, {dur}s] ({ts})\n")
        box.configure(state=self.tk.DISABLED)

    def _render_settings_pane(self) -> None:
        p = self.palette
        wrap = self.tk.Frame(self.right_pane, bg=p.bg, padx=24, pady=20)
        wrap.pack(fill=self.tk.BOTH, expand=True)

        self.tk.Label(
            wrap,
            text="Profile & Settings",
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 16, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 14))

        # User summary
        email = (self.session.email if self.session else "") or self.user_profile.get("email") or ""
        name = self.user_profile.get("displayName") or (self.session.display_name if self.session else "") or "SAT User"
        self.tk.Label(
            wrap,
            text=f"{name} ({email})",
            bg=p.bg,
            fg=p.teal,
            font=("Segoe UI", 12, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 14))

        # Availability selector
        self.tk.Label(
            wrap,
            text="Live Availability Status",
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 11, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 6))
        avail_row = self.tk.Frame(wrap, bg=p.bg)
        avail_row.pack(anchor=self.tk.W, pady=(0, 16))
        for st in AVAILABILITY_OPTIONS:
            self.tk.Button(
                avail_row,
                text=st,
                command=lambda label=st: self._update_availability(label),
                bg=p.surface_alt,
                fg=p.text,
                relief=self.tk.FLAT,
                font=("Segoe UI", 9),
                padx=10,
                pady=5,
            ).pack(side=self.tk.LEFT, padx=3)

        # Theme selector
        self.tk.Label(
            wrap,
            text="Appearance Theme",
            bg=p.bg,
            fg=p.text,
            font=("Segoe UI", 11, "bold"),
        ).pack(anchor=self.tk.W, pady=(0, 6))
        theme_row = self.tk.Frame(wrap, bg=p.bg)
        theme_row.pack(anchor=self.tk.W, pady=(0, 20))
        for mode, label in [("system", "System Default"), ("light", "Light Mode"), ("dark", "Dark Mode")]:
            active = self.theme_mode == mode
            self.tk.Button(
                theme_row,
                text=label,
                command=lambda m=mode: self._change_theme(m),  # type: ignore[misc]
                bg=p.accent if active else p.surface_alt,
                fg="#FFFFFF" if active else p.text,
                relief=self.tk.FLAT,
                font=("Segoe UI", 9, "bold" if active else "normal"),
                padx=12,
                pady=6,
            ).pack(side=self.tk.LEFT, padx=4)

        btn_row = self.tk.Frame(wrap, bg=p.bg)
        btn_row.pack(anchor=self.tk.W, pady=(8, 0))
        self.tk.Button(
            btn_row,
            text="App Manual & User Guide",
            command=self._show_manual_dialog,
            bg=p.surface_alt,
            fg=p.text,
            relief=self.tk.FLAT,
            padx=14,
            pady=8,
        ).pack(side=self.tk.LEFT, padx=(0, 8))
        self.tk.Button(
            btn_row,
            text="Sign Out",
            command=self._sign_out,
            bg=p.danger,
            fg="#FFFFFF",
            relief=self.tk.FLAT,
            font=("Segoe UI", 9, "bold"),
            padx=16,
            pady=8,
        ).pack(side=self.tk.LEFT)

    def _update_availability(self, label: str) -> None:
        client = self.client
        if not client:
            return
        is_online = label != "Offline"
        threading.Thread(
            target=lambda: self._safe_run(lambda: client.set_availability(label, is_online)),
            daemon=True,
        ).start()
        self._set_status_bar(f"Availability updated to {label}")

    def _change_theme(self, mode: ThemeMode) -> None:
        self.theme_mode = mode
        self.settings.set_theme_mode(mode)
        self.palette = resolve_palette(mode)
        self._render_workspace_shell()

    def _sign_out(self) -> None:
        client = self.client
        if client:
            threading.Thread(
                target=lambda: self._safe_run(lambda: client.set_availability("Offline", False)),
                daemon=True,
            ).start()
        if self._poll_job is not None:
            try:
                self.root.after_cancel(self._poll_job)
            except Exception:
                pass
            self._poll_job = None
        self.settings.clear_session()
        self.session = None
        self.client = None
        self._render_signin_screen("Signed out cleanly.")

    def _show_manual_dialog(self) -> None:
        self.messagebox.showinfo(
            f"{APP_NAME} — User Manual",
            (
                "SAT Messenger for Windows connects directly to the same Cloud Firestore workspace "
                "as the Android app.\n\n"
                "• Chats & Pinning: Pin important chats to the top using the Pin button.\n"
                "• In-Chat Search: Press Ctrl+F or click Search inside any chat to filter & highlight keywords.\n"
                "• Right-Click Messages: Reply, add emoji reactions, or delete your own messages.\n"
                "• Themes: Switch between System Default, Light Mode, and Dark Mode in Settings."
            ),
            parent=self.root,
        )


def run_desktop_app() -> int:
    try:
        import tkinter as tk
        from tkinter import messagebox
    except Exception as exc:
        print(f"Tkinter desktop UI unavailable: {exc}")
        return 1

    root = tk.Tk()
    SatMessengerDesktopApp(root, tk, messagebox)
    root.mainloop()
    return 0
