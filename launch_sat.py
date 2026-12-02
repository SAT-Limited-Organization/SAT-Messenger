import argparse
import os
import re
import shutil
import subprocess
import sys
import threading
import time

APP_PACKAGE = "com.satmessenger.satlimited"
MAIN_ACTIVITY = "com.example.MainActivity"
APK_FILENAME = "SAT-Messenger.apk"
DEFAULT_ADB_TARGETS = (
    "127.0.0.1:58526",  # Windows Subsystem for Android (WSA)
    "127.0.0.1:5555",   # BlueStacks / standard local ADB bridge
    "127.0.0.1:5554",   # Android Emulator
    "127.0.0.1:62001",  # NoxPlayer
)


def get_base_path() -> str:
    return getattr(sys, "_MEIPASS", os.path.dirname(os.path.abspath(__file__)))


def resolve_bundled_paths() -> tuple[str, str]:
    base_path = get_base_path()
    adb_name = "adb.exe" if os.name == "nt" else "adb"
    adb_path = os.path.join(base_path, adb_name)
    if not os.path.isfile(adb_path):
        adb_on_path = shutil.which(adb_name) or shutil.which("adb")
        if adb_on_path:
            adb_path = adb_on_path
    apk_path = os.path.join(base_path, APK_FILENAME)
    return adb_path, apk_path


def _subprocess_flags() -> int:
    return getattr(subprocess, "CREATE_NO_WINDOW", 0) if os.name == "nt" else 0


def run_adb(adb_path: str, args: list[str], timeout: int = 30) -> tuple[int, str]:
    cmd = [adb_path, *args]
    try:
        proc = subprocess.run(
            cmd,
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            timeout=timeout,
            creationflags=_subprocess_flags(),
        )
        return proc.returncode, (proc.stdout or "").strip()
    except subprocess.TimeoutExpired:
        return 124, f"Timed out after {timeout}s running: adb {' '.join(args)}"
    except FileNotFoundError:
        return 127, f"ADB executable not found at: {adb_path}"
    except Exception as exc:
        return 1, f"Failed to execute ADB ({' '.join(args)}): {exc}"


def parse_adb_devices(output: str) -> list[tuple[str, str]]:
    devices: list[tuple[str, str]] = []
    for raw_line in output.splitlines():
        line = raw_line.strip()
        if not line or line.startswith("List of devices") or line.startswith("*"):
            continue
        parts = re.split(r"\s+", line)
        if len(parts) >= 2:
            devices.append((parts[0], parts[1]))
    return devices


def find_or_connect_device(
    adb_path: str,
    custom_target: str = "",
    log=lambda _msg: None,
) -> tuple[str | None, list[tuple[str, str]], str]:
    log("Starting ADB server...")
    run_adb(adb_path, ["start-server"], timeout=20)

    _, out = run_adb(adb_path, ["devices"], timeout=15)
    devices = parse_adb_devices(out)
    online = [serial for serial, state in devices if state == "device"]

    targets_to_try: list[str] = []
    cleaned_custom = custom_target.strip()
    if cleaned_custom:
        targets_to_try.append(cleaned_custom)
    if not online:
        for candidate in DEFAULT_ADB_TARGETS:
            if candidate not in targets_to_try:
                targets_to_try.append(candidate)

    for target in targets_to_try:
        log(f"Checking Android ADB target {target}...")
        rc, conn_out = run_adb(adb_path, ["connect", target], timeout=8)
        if rc == 0 and ("connected" in conn_out.lower() or "already connected" in conn_out.lower()):
            log(f"Connected to {target}")
            break

    _, out = run_adb(adb_path, ["devices"], timeout=15)
    devices = parse_adb_devices(out)
    online = [serial for serial, state in devices if state == "device"]

    if cleaned_custom and cleaned_custom in online:
        return cleaned_custom, devices, ""
    if online:
        return online[0], devices, ""

    unauthorized = [serial for serial, state in devices if state == "unauthorized"]
    if unauthorized:
        return (
            None,
            devices,
            (
                f"Device {unauthorized[0]} is unauthorized. Please accept the 'Allow USB/ADB debugging' "
                "prompt on your Android device or emulator, then click Retry."
            ),
        )

    offline = [serial for serial, state in devices if state == "offline"]
    if offline:
        return (
            None,
            devices,
            (
                f"Device {offline[0]} is offline. Restart ADB or your Android emulator/WSA and click Retry."
            ),
        )

    return (
        None,
        devices,
        (
            "No active Android device or Windows Android runtime found.\n\n"
            "Start one of the following before launching:\n"
            "• Windows Subsystem for Android (Developer Mode ON, default 127.0.0.1:58526)\n"
            "• Android Emulator / BlueStacks (ADB enabled on 127.0.0.1:5555)\n"
            "• Physical Android phone via USB (with USB Debugging enabled)\n\n"
            "Or enter a custom ADB IP:Port above or click 'Save APK...' to copy SAT-Messenger.apk."
        ),
    )


def install_and_launch(
    adb_path: str,
    apk_path: str,
    serial: str,
    log=lambda _msg: None,
    confirm_reinstall=None,
) -> tuple[bool, str]:
    if not os.path.isfile(apk_path):
        return False, f"Bundled APK not found at: {apk_path}"

    log(f"Installing SAT Messenger onto {serial}...")
    rc, install_out = run_adb(adb_path, ["-s", serial, "install", "-r", apk_path], timeout=180)

    if rc != 0 and "INSTALL_FAILED_VERSION_DOWNGRADE" in install_out:
        log("Older version detected; retrying install with downgrade flag...")
        rc, install_out = run_adb(adb_path, ["-s", serial, "install", "-r", "-d", apk_path], timeout=180)

    if rc != 0 and "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in install_out:
        should_replace = confirm_reinstall() if confirm_reinstall else False
        if should_replace:
            log("Removing existing incompatible build before reinstalling...")
            run_adb(adb_path, ["-s", serial, "uninstall", APP_PACKAGE], timeout=45)
            rc, install_out = run_adb(adb_path, ["-s", serial, "install", apk_path], timeout=180)
        else:
            return (
                False,
                "An existing SAT Messenger installation has a different signing certificate.\n"
                "Uninstall the previous build on the Android device/emulator and try again.",
            )

    if rc != 0:
        return False, f"APK installation failed (exit {rc}):\n{install_out}"

    log("Launching SAT Messenger...")
    component = f"{APP_PACKAGE}/{MAIN_ACTIVITY}"
    rc_start, start_out = run_adb(
        adb_path,
        [
            "-s",
            serial,
            "shell",
            "am",
            "start",
            "-a",
            "android.intent.action.MAIN",
            "-c",
            "android.intent.category.LAUNCHER",
            "-n",
            component,
        ],
        timeout=20,
    )
    if rc_start != 0 or "error:" in start_out.lower():
        rc_monkey, monkey_out = run_adb(
            adb_path,
            [
                "-s",
                serial,
                "shell",
                "monkey",
                "-p",
                APP_PACKAGE,
                "-c",
                "android.intent.category.LAUNCHER",
                "1",
            ],
            timeout=20,
        )
        if rc_monkey != 0:
            return False, f"Installed APK, but launch failed:\n{start_out}\n{monkey_out}".strip()

    log(f"SAT Messenger launched on {serial}.")
    return True, f"SAT Messenger is running on {serial}."


def extract_apk_to(destination: str) -> str:
    _, apk_path = resolve_bundled_paths()
    if not os.path.isfile(apk_path):
        raise FileNotFoundError(f"Bundled APK not found: {apk_path}")
    dest_dir = os.path.dirname(os.path.abspath(destination))
    if dest_dir:
        os.makedirs(dest_dir, exist_ok=True)
    shutil.copy2(apk_path, destination)
    return os.path.abspath(destination)


def run_headless(target: str = "") -> int:
    adb_path, apk_path = resolve_bundled_paths()
    if not os.path.isfile(adb_path):
        print(f"Error: ADB binary not found at {adb_path}", file=sys.stderr)
        return 1
    if not os.path.isfile(apk_path):
        print(f"Error: Bundled APK not found at {apk_path}", file=sys.stderr)
        return 1

    serial, _, err = find_or_connect_device(adb_path, custom_target=target, log=print)
    if not serial:
        print(err, file=sys.stderr)
        return 2

    ok, message = install_and_launch(adb_path, apk_path, serial, log=print)
    print(message, file=sys.stdout if ok else sys.stderr)
    return 0 if ok else 3


def run_gui(initial_target: str = "") -> int:
    try:
        import tkinter as tk
        from tkinter import filedialog, messagebox
    except Exception:
        return run_headless(target=initial_target)

    adb_path, apk_path = resolve_bundled_paths()

    root = tk.Tk()
    root.title("SAT Messenger — Windows Launcher")
    root.geometry("520x390")
    root.minsize(460, 340)
    root.configure(bg="#0A1424")

    header = tk.Frame(root, bg="#0A1424", padx=18, pady=14)
    header.pack(fill=tk.X)

    tk.Label(
        header,
        text="SAT Messenger",
        fg="#FFFFFF",
        bg="#0A1424",
        font=("Segoe UI", 16, "bold"),
    ).pack(anchor=tk.W)
    tk.Label(
        header,
        text="Installs and launches SAT Messenger on WSA, an Android emulator, or USB device.",
        fg="#94A3B8",
        bg="#0A1424",
        font=("Segoe UI", 9),
    ).pack(anchor=tk.W, pady=(2, 0))

    target_row = tk.Frame(root, bg="#0A1424", padx=18)
    target_row.pack(fill=tk.X, pady=(0, 8))

    tk.Label(
        target_row,
        text="ADB Target (optional IP:Port):",
        fg="#CBD5E1",
        bg="#0A1424",
        font=("Segoe UI", 9),
    ).pack(side=tk.LEFT)

    target_var = tk.StringVar(value=initial_target)
    target_entry = tk.Entry(
        target_row,
        textvariable=target_var,
        bg="#132238",
        fg="#FFFFFF",
        insertbackground="#00BFA5",
        relief=tk.FLAT,
        font=("Consolas", 10),
    )
    target_entry.pack(side=tk.LEFT, fill=tk.X, expand=True, padx=(10, 0), ipady=4)

    status_var = tk.StringVar(value="Preparing launcher...")
    status_label = tk.Label(
        root,
        textvariable=status_var,
        fg="#00BFA5",
        bg="#0A1424",
        font=("Segoe UI", 10, "bold"),
        anchor=tk.W,
        padx=18,
    )
    status_label.pack(fill=tk.X, pady=(4, 6))

    log_box = tk.Text(
        root,
        bg="#0E1B2E",
        fg="#E2E8F0",
        relief=tk.FLAT,
        font=("Consolas", 9),
        wrap=tk.WORD,
        height=10,
        padx=10,
        pady=8,
        state=tk.DISABLED,
    )
    log_box.pack(fill=tk.BOTH, expand=True, padx=18, pady=(0, 12))

    button_row = tk.Frame(root, bg="#0A1424", padx=18, pady=12)
    button_row.pack(fill=tk.X)

    worker_running = False
    auto_close_job = None

    def append_log(line: str) -> None:
        def _update() -> None:
            log_box.configure(state=tk.NORMAL)
            log_box.insert(tk.END, line + "\n")
            log_box.see(tk.END)
            log_box.configure(state=tk.DISABLED)

        root.after(0, _update)

    def set_status(text: str, color: str = "#00BFA5") -> None:
        def _update() -> None:
            status_var.set(text)
            status_label.configure(fg=color)

        root.after(0, _update)

    def ask_reinstall() -> bool:
        done = threading.Event()
        result = [False]

        def _prompt() -> None:
            result[0] = messagebox.askyesno(
                "Replace Existing App?",
                "An existing installation of SAT Messenger has a different signature.\n"
                "Uninstall it and install the bundled APK instead? (Local app cache will be cleared.)",
                parent=root,
            )
            done.set()

        root.after(0, _prompt)
        done.wait()
        return result[0]

    def set_buttons_enabled(enabled: bool) -> None:
        state = tk.NORMAL if enabled else tk.DISABLED
        retry_btn.configure(state=state)
        save_btn.configure(state=state)

    def start_launch_sequence() -> None:
        nonlocal worker_running, auto_close_job
        if worker_running:
            return
        if auto_close_job is not None:
            root.after_cancel(auto_close_job)
            auto_close_job = None

        worker_running = True
        set_buttons_enabled(False)
        log_box.configure(state=tk.NORMAL)
        log_box.delete("1.0", tk.END)
        log_box.configure(state=tk.DISABLED)
        set_status("Connecting to Android runtime...", "#00BFA5")

        chosen_target = target_var.get().strip()

        def _worker() -> None:
            nonlocal worker_running, auto_close_job
            try:
                if not os.path.isfile(adb_path):
                    set_status("ADB executable missing", "#EF4444")
                    append_log(f"Error: ADB not found at {adb_path}")
                    return
                if not os.path.isfile(apk_path):
                    set_status("Bundled APK missing", "#EF4444")
                    append_log(f"Error: {APK_FILENAME} not found at {apk_path}")
                    return

                serial, _, err = find_or_connect_device(
                    adb_path,
                    custom_target=chosen_target,
                    log=append_log,
                )
                if not serial:
                    set_status("No Android device/emulator detected", "#F59E0B")
                    append_log(err)
                    return

                set_status(f"Installing APK on {serial}...", "#00BFA5")
                ok, msg = install_and_launch(
                    adb_path,
                    apk_path,
                    serial,
                    log=append_log,
                    confirm_reinstall=ask_reinstall,
                )
                if ok:
                    set_status(f"Launched on {serial}! Closing window...", "#10B981")
                    append_log(msg)

                    def _schedule_close() -> None:
                        nonlocal auto_close_job
                        auto_close_job = root.after(2200, root.destroy)

                    root.after(0, _schedule_close)
                else:
                    set_status("Install/launch failed", "#EF4444")
                    append_log(msg)
            finally:
                worker_running = False
                root.after(0, lambda: set_buttons_enabled(True))

        threading.Thread(target=_worker, daemon=True).start()

    def save_apk_dialog() -> None:
        nonlocal auto_close_job
        if auto_close_job is not None:
            root.after_cancel(auto_close_job)
            auto_close_job = None
        dest = filedialog.asksaveasfilename(
            parent=root,
            title="Save SAT Messenger APK",
            initialfile=APK_FILENAME,
            defaultextension=".apk",
            filetypes=[("Android Package (*.apk)", "*.apk")],
        )
        if not dest:
            return
        try:
            saved = extract_apk_to(dest)
            append_log(f"Saved APK to: {saved}")
            set_status("APK extracted successfully", "#10B981")
        except Exception as exc:
            messagebox.showerror("Save APK Failed", str(exc), parent=root)

    retry_btn = tk.Button(
        button_row,
        text="Connect & Launch",
        command=start_launch_sequence,
        bg="#00BFA5",
        fg="#052E2B",
        activebackground="#14D8BE",
        relief=tk.FLAT,
        font=("Segoe UI", 9, "bold"),
        padx=14,
        pady=6,
    )
    retry_btn.pack(side=tk.LEFT)

    save_btn = tk.Button(
        button_row,
        text="Save APK...",
        command=save_apk_dialog,
        bg="#1E293B",
        fg="#FFFFFF",
        activebackground="#334155",
        relief=tk.FLAT,
        font=("Segoe UI", 9),
        padx=12,
        pady=6,
    )
    save_btn.pack(side=tk.LEFT, padx=(8, 0))

    close_btn = tk.Button(
        button_row,
        text="Close",
        command=root.destroy,
        bg="#1E293B",
        fg="#CBD5E1",
        activebackground="#334155",
        relief=tk.FLAT,
        font=("Segoe UI", 9),
        padx=12,
        pady=6,
    )
    close_btn.pack(side=tk.RIGHT)

    root.after(150, start_launch_sequence)
    root.mainloop()
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="SAT Messenger Windows APK Launcher")
    parser.add_argument("--headless", action="store_true", help="Run without opening GUI window")
    parser.add_argument("--target", default="", help="Optional ADB target host:port or serial")
    parser.add_argument(
        "--extract-apk",
        default="",
        help="Extract bundled SAT-Messenger.apk to the specified path and exit",
    )
    args = parser.parse_args(argv)

    if args.extract_apk:
        try:
            out = extract_apk_to(args.extract_apk)
            print(out)
            return 0
        except Exception as exc:
            print(f"Error extracting APK: {exc}", file=sys.stderr)
            return 1

    if args.headless:
        return run_headless(target=args.target)
    return run_gui(initial_target=args.target)


if __name__ == "__main__":
    raise SystemExit(main())
