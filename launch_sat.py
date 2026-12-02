import argparse
import json
import os
import sys

from windows_app import APP_NAME
from windows_app.config import load_firebase_config, read_app_version
from windows_app.ui import run_desktop_app


def run_smoke_test(output_file: str) -> int:
    config = load_firebase_config()
    if not config.project_id or not config.api_key or not config.database_id:
        return 2
    payload = {
        "app": APP_NAME,
        "version": read_app_version(),
        "project_id": config.project_id,
        "database_id": config.database_id,
        "has_api_key": bool(config.api_key),
    }
    parent = os.path.dirname(os.path.abspath(output_file))
    if parent:
        os.makedirs(parent, exist_ok=True)
    with open(output_file, "w", encoding="utf-8") as fh:
        json.dump(payload, fh, indent=2)
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="SAT Messenger for Windows")
    parser.add_argument("--version", action="store_true", help="Print version and exit")
    parser.add_argument(
        "--smoke-test",
        default="",
        help="Verify bundled Firebase config & desktop modules and write marker JSON",
    )
    args = parser.parse_args(argv)

    if args.version:
        print(f"{APP_NAME} v{read_app_version()}")
        return 0

    if args.smoke_test:
        return run_smoke_test(args.smoke_test)

    return run_desktop_app()


if __name__ == "__main__":
    raise SystemExit(main())
