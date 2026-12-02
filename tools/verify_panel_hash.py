#!/usr/bin/env python3
"""Fail when the read-only SX900 panel artwork changes."""

import hashlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PANEL = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "panel_ui.png"
EXPECTED_SHA256 = "ed6c9614e4305fed0c940ddbe3b14347c9efb89bbe3c7b14ce7a3a38e693721a"


def main() -> int:
    if not PANEL.is_file():
        raise SystemExit(f"Protected panel image is missing: {PANEL}")
    actual = hashlib.sha256(PANEL.read_bytes()).hexdigest()
    if actual != EXPECTED_SHA256:
        raise SystemExit(
            "Protected panel image changed: "
            f"expected SHA-256 {EXPECTED_SHA256}, got {actual}"
        )
    print(f"Protected panel image SHA-256 verified: {actual}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
