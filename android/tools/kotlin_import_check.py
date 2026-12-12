#!/usr/bin/env python3
"""Heuristic checks beyond syntax: icon/material/import usage and symbol sanity."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

MATERIAL3_NAMES = [
    "AlertDialog", "Button", "Card", "CardDefaults", "Checkbox", "Divider", "Icon", "IconButton",
    "MaterialTheme", "NavigationBar", "NavigationBarItem", "NavigationBarItemDefaults",
    "OutlinedButton", "OutlinedTextField", "OutlinedTextFieldDefaults", "Scaffold", "Shapes",
    "Slider", "SliderDefaults", "Surface", "Switch", "Text", "TextButton", "darkColorScheme",
]

ANIM_NAMES = ["Crossfade", "Animatable", "animateFloatAsState", "FastOutSlowInEasing",
              "LinearEasing", "LinearOutSlowInEasing", "RepeatMode", "animateFloat",
              "infiniteRepeatable", "rememberInfiniteTransition", "tween"]


def check_file(path: Path):
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines()
    imports = [l for l in lines if l.startswith("import ")]
    import_names = set()
    for imp in imports:
        tail = imp[len("import "):].strip()
        if tail.endswith(".*"):
            import_names.add(".*" + tail.split(".")[-2])
            continue
        import_names.add(tail.split(".")[-1])
    problems = []

    used_icons = set(re.findall(r"Icons\.(?:Filled|Default|Outlined|Rounded)\.(\w+)", text))
    for icon in sorted(used_icons):
        if icon not in import_names:
            problems.append(f"icon '{icon}' used but not imported")

    for name in MATERIAL3_NAMES:
        if re.search(rf"(?<![\w.]){name}\s*\(", text) and name not in import_names:
            problems.append(f"material3 '{name}' used but not imported")

    for name in ANIM_NAMES:
        if re.search(rf"(?<![\w.]){name}\s*\(", text) and name not in import_names:
            problems.append(f"animation '{name}' used but not imported")

    # referenced androidx imports should exist as declarations somewhere in the module? skip
    return problems


def main():
    files = sorted((ROOT / "app/src").rglob("*.kt"))
    failures = 0
    for path in files:
        problems = check_file(path)
        rel = path.relative_to(ROOT)
        if problems:
            failures += 1
            print(f"FAIL {rel}")
            for problem in problems:
                print(f"  - {problem}")
    print(f"\nchecked {len(files)} files, {failures} with problems")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
