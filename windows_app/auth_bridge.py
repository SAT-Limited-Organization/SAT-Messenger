import html
import json
import ssl
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import webbrowser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from windows_app.config import FirebaseDesktopConfig
from windows_app.settings_store import DesktopSession


def create_ssl_context() -> ssl.SSLContext:
    try:
        import certifi  # type: ignore[import-not-found]

        return ssl.create_default_context(cafile=certifi.where())
    except ImportError:
        return ssl.create_default_context()


def refresh_id_token(config: FirebaseDesktopConfig, session: DesktopSession) -> DesktopSession:
    if not session.refresh_token or not config.api_key:
        return session
    if config.emulator_auth_host:
        return session

    url = f"{config.secure_token_url}?key={urllib.parse.quote(config.api_key)}"
    body = urllib.parse.urlencode(
        {
            "grant_type": "refresh_token",
            "refresh_token": session.refresh_token,
        }
    ).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=body,
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    ctx = create_ssl_context()
    with urllib.request.urlopen(req, timeout=20, context=ctx) as resp:
        data = json.loads(resp.read().decode("utf-8"))

    expires_in = int(data.get("expires_in") or 3600)
    return DesktopSession(
        uid=str(data.get("user_id") or session.uid),
        email=session.email,
        display_name=session.display_name,
        photo_url=session.photo_url,
        id_token=str(data.get("id_token") or session.id_token),
        refresh_token=str(data.get("refresh_token") or session.refresh_token),
        expires_at_ms=int((time.time() + max(expires_in - 120, 60)) * 1000),
    )


def build_signin_html(config: FirebaseDesktopConfig, state_token: str) -> str:
    fb_cfg = json.dumps(
        {
            "apiKey": config.api_key,
            "authDomain": config.auth_domain,
            "projectId": config.project_id,
            "storageBucket": config.storage_bucket,
        }
    )
    safe_state = html.escape(state_token, quote=True)
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>SAT Messenger — Windows Sign-In</title>
  <style>
    body {{
      margin: 0;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: linear-gradient(160deg, #070F1E 0%, #0E1D34 60%, #102A43 100%);
      color: #F8FAFC;
      font-family: "Segoe UI", system-ui, -apple-system, sans-serif;
    }}
    .card {{
      width: min(440px, 90vw);
      background: #0F172A;
      border: 1px solid #1E3A5F;
      border-radius: 18px;
      padding: 32px;
      box-shadow: 0 20px 50px rgba(0,0,0,0.45);
      text-align: center;
    }}
    .badge {{
      display: inline-block;
      background: rgba(0, 191, 165, 0.16);
      color: #00BFA5;
      border: 1px solid rgba(0, 191, 165, 0.4);
      padding: 4px 12px;
      border-radius: 999px;
      font-size: 12px;
      font-weight: 700;
      margin-bottom: 14px;
    }}
    h1 {{ margin: 0 0 8px; font-size: 24px; }}
    p {{ color: #94A3B8; font-size: 14px; line-height: 1.5; margin: 0 0 22px; }}
    button {{
      width: 100%;
      padding: 13px 18px;
      border: 0;
      border-radius: 12px;
      background: #1E88E5;
      color: #FFFFFF;
      font-size: 15px;
      font-weight: 600;
      cursor: pointer;
    }}
    button:hover {{ background: #2563EB; }}
    button:disabled {{ opacity: 0.6; cursor: not-allowed; }}
    .status {{
      margin-top: 16px;
      font-size: 13px;
      color: #CBD5E1;
      min-height: 20px;
      word-break: break-word;
    }}
    .error {{ color: #FCA5A5; }}
    .success {{ color: #6EE7B7; }}
  </style>
  <script src="https://www.gstatic.com/firebasejs/10.14.1/firebase-app-compat.js"></script>
  <script src="https://www.gstatic.com/firebasejs/10.14.1/firebase-auth-compat.js"></script>
</head>
<body>
  <div class="card">
    <div class="badge">SAT MESSENGER FOR WINDOWS</div>
    <h1>Sign in with Google</h1>
    <p>Authenticate with your Google account to sync chats, contacts, channels, and calls with SAT Messenger.</p>
    <button id="googleBtn" onclick="startGoogleSignIn()">Continue with Google</button>
    <div id="status" class="status">Ready to connect to SAT Limited Firebase Auth.</div>
  </div>
  <script>
    const firebaseConfig = {fb_cfg};
    const app = firebase.initializeApp(firebaseConfig);
    const auth = firebase.auth();
    const stateToken = "{safe_state}";
    const statusEl = document.getElementById("status");
    const btn = document.getElementById("googleBtn");

    async function completeSession(user) {{
      const idToken = await user.getIdToken(true);
      const res = await fetch("/callback", {{
        method: "POST",
        headers: {{ "Content-Type": "application/json" }},
        body: JSON.stringify({{
          state: stateToken,
          uid: user.uid || "",
          email: user.email || "",
          displayName: user.displayName || "",
          photoURL: user.photoURL || "",
          idToken: idToken,
          refreshToken: user.refreshToken || ""
        }})
      }});
      if (!res.ok) {{
        throw new Error("Desktop callback rejected: " + res.status);
      }}
      statusEl.className = "status success";
      statusEl.textContent = "Signed in as " + (user.email || user.displayName || user.uid) + "! You can close this tab and return to SAT Messenger.";
      btn.disabled = true;
      btn.textContent = "Signed In";
    }}

    async function startGoogleSignIn() {{
      btn.disabled = true;
      statusEl.className = "status";
      statusEl.textContent = "Opening Google Sign-In...";
      const provider = new firebase.auth.GoogleAuthProvider();
      provider.setCustomParameters({{ prompt: "select_account" }});
      try {{
        const result = await auth.signInWithPopup(provider);
        await completeSession(result.user);
      }} catch (err) {{
        if (err && (err.code === "auth/popup-blocked" || err.code === "auth/operation-not-supported-in-this-environment")) {{
          statusEl.textContent = "Popup blocked — redirecting to Google Sign-In...";
          await auth.signInWithRedirect(provider);
          return;
        }}
        statusEl.className = "status error";
        statusEl.textContent = "Sign-in failed: " + (err && err.message ? err.message : String(err));
        btn.disabled = false;
      }}
    }}

    auth.getRedirectResult().then(async (result) => {{
      if (result && result.user) {{
        await completeSession(result.user);
      }}
    }}).catch((err) => {{
      statusEl.className = "status error";
      statusEl.textContent = "Redirect sign-in error: " + (err && err.message ? err.message : String(err));
    }});
  </script>
</body>
</html>
"""


class GoogleBrowserAuthSession:
    """Starts a localhost Firebase Auth popup bridge and waits for browser completion."""

    def __init__(self, config: FirebaseDesktopConfig):
        self.config = config
        self.state_token = str(int(time.time() * 1000))
        self.done_event = threading.Event()
        self.session: DesktopSession | None = None
        self.error: str = ""
        self._server: ThreadingHTTPServer | None = None
        self._cancelled = False

    def cancel(self) -> None:
        self._cancelled = True
        self.error = "Sign-in cancelled."
        self.done_event.set()
        self._shutdown_server()

    def _shutdown_server(self) -> None:
        if self._server is not None:
            try:
                self._server.shutdown()
                self._server.server_close()
            except Exception:
                pass
            self._server = None

    def start_and_wait(self, timeout_seconds: int = 180) -> tuple[DesktopSession | None, str]:
        if not self.config.api_key:
            return None, "Missing Firebase API key in google-services.json."

        parent = self
        html_bytes = build_signin_html(self.config, self.state_token).encode("utf-8")

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, format: str, *args) -> None:  # noqa: A002
                return

            def do_GET(self) -> None:  # noqa: N802
                if self.path.split("?", 1)[0] in ("/", "/signin"):
                    self.send_response(200)
                    self.send_header("Content-Type", "text/html; charset=utf-8")
                    self.send_header("Content-Length", str(len(html_bytes)))
                    self.end_headers()
                    self.wfile.write(html_bytes)
                    return
                self.send_response(404)
                self.end_headers()

            def do_POST(self) -> None:  # noqa: N802
                if self.path != "/callback":
                    self.send_response(404)
                    self.end_headers()
                    return
                try:
                    length = int(self.headers.get("Content-Length") or "0")
                    payload = json.loads(self.rfile.read(length).decode("utf-8"))
                    if str(payload.get("state") or "") != parent.state_token:
                        self.send_response(403)
                        self.end_headers()
                        return
                    parent.session = DesktopSession(
                        uid=str(payload.get("uid") or ""),
                        email=str(payload.get("email") or ""),
                        display_name=str(payload.get("displayName") or ""),
                        photo_url=str(payload.get("photoURL") or ""),
                        id_token=str(payload.get("idToken") or ""),
                        refresh_token=str(payload.get("refreshToken") or ""),
                        expires_at_ms=int((time.time() + 3300) * 1000),
                    )
                    ack = b'{"ok":true}'
                    self.send_response(200)
                    self.send_header("Content-Type", "application/json")
                    self.send_header("Content-Length", str(len(ack)))
                    self.end_headers()
                    self.wfile.write(ack)
                    parent.done_event.set()
                except Exception as exc:
                    parent.error = str(exc)
                    self.send_response(400)
                    self.end_headers()
                    parent.done_event.set()

        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self._server = server
        port = server.server_port
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()

        signin_url = f"http://localhost:{port}/"
        webbrowser.open(signin_url)

        completed = self.done_event.wait(timeout=timeout_seconds)
        self._shutdown_server()

        if self._cancelled:
            return None, "Sign-in cancelled."
        if not completed:
            return None, "Google Sign-In timed out after 3 minutes."
        if self.error:
            return None, self.error
        if self.session and self.session.is_valid:
            return self.session, ""
        return None, "Google Sign-In did not return a valid Firebase session."
