#!/usr/bin/env python3
"""Validate the percentage-based panel hit-area manifest."""

import json
import math
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
MAP = ROOT / "app" / "src" / "main" / "assets" / "ui" / "panel-map.json"
EXPECTED_WIDTH = 1780
EXPECTED_HEIGHT = 421
EXPECTED_CONTROLS = 78


def main() -> int:
    data = json.loads(MAP.read_text(encoding="utf-8"))
    if (data.get("naturalWidth"), data.get("naturalHeight")) != (
        EXPECTED_WIDTH,
        EXPECTED_HEIGHT,
    ):
        raise SystemExit("Panel-map natural dimensions do not match panel_ui.png")
    if data.get("coordinateUnit") != "percent":
        raise SystemExit("Panel-map coordinates must use percentages")

    controls = data.get("controls")
    if not isinstance(controls, list) or len(controls) != EXPECTED_CONTROLS:
        raise SystemExit(f"Expected {EXPECTED_CONTROLS} physical hit areas")

    ids = set()
    anchors = set()
    numbers = set()
    for control in controls:
        control_id = control.get("id")
        if not isinstance(control_id, str) or not control_id or control_id in ids:
            raise SystemExit(f"Missing or duplicate panel-map id: {control_id!r}")
        ids.add(control_id)

        number = control.get("number")
        if not isinstance(number, int) or not 1 <= number <= 55:
            raise SystemExit(f"Invalid reference button number for {control_id}")
        numbers.add(number)

        anchor = control.get("anchor")
        bounds = control.get("boundsPercent")
        if not isinstance(anchor, list) or len(anchor) != 2 or not all(
            isinstance(value, int) for value in anchor
        ):
            raise SystemExit(f"Invalid legacy action anchor for {control_id}")
        if tuple(anchor) in anchors:
            raise SystemExit(f"Duplicate action anchor for {control_id}")
        anchors.add(tuple(anchor))
        if not isinstance(bounds, list) or len(bounds) != 4:
            raise SystemExit(f"Invalid percentage bounds for {control_id}")
        x, y, width, height = bounds
        if not all(isinstance(value, (int, float)) and math.isfinite(value) for value in bounds):
            raise SystemExit(f"Non-finite percentage bounds for {control_id}")
        if width <= 0 or height <= 0 or x - width / 2 < 0 or x + width / 2 > 100:
            raise SystemExit(f"Horizontal bounds escape the panel for {control_id}")
        if y - height / 2 < 0 or y + height / 2 > 100:
            raise SystemExit(f"Vertical bounds escape the panel for {control_id}")
        if abs(x - anchor[0] / EXPECTED_WIDTH * 100) > 0.0001:
            raise SystemExit(f"X percentage does not match the panel anchor for {control_id}")
        if abs(y - anchor[1] / EXPECTED_HEIGHT * 100) > 0.0001:
            raise SystemExit(f"Y percentage does not match the panel anchor for {control_id}")
        if not isinstance(control.get("action"), str) or not control["action"]:
            raise SystemExit(f"Missing action binding for {control_id}")

    if numbers != set(range(1, 56)):
        raise SystemExit("Panel map must cover reference button numbers 1 through 55")
    print(f"Panel map verified: {len(controls)} unique controls across 55 reference numbers")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
