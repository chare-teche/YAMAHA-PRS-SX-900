#!/usr/bin/env python3
"""Fail when the read-only SX900 panel artwork changes."""

import hashlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PANEL = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "panel_ui.png"
EXPECTED_SHA256 = "ed6c9614e4305fed0c940ddbe3b14347c9efb89bbe3c7b14ce7a3a38e693721a"
SLIDER_PANEL = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "panel_slider_mode.jpg"
SLIDER_EXPECTED_SHA256 = "c380920b8e75578571ca1ba699e4e0da0667571e55e3f67731e19b0b0b454e24"


def main() -> int:
    for path, expected in (
        (PANEL, EXPECTED_SHA256),
        (SLIDER_PANEL, SLIDER_EXPECTED_SHA256),
    ):
        if not path.is_file():
            raise SystemExit(f"Protected panel image is missing: {path}")
        actual = hashlib.sha256(path.read_bytes()).hexdigest()
        if actual != expected:
            raise SystemExit(
                f"Protected panel image changed: {path.name} "
                f"expected SHA-256 {expected}, got {actual}"
            )
        print(f"Protected panel image SHA-256 verified: {path.name} {actual}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
