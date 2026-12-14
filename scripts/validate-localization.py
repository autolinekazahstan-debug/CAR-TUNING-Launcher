#!/usr/bin/env python3
"""Validate that default, Russian, and Kazakh Android string resources stay in sync."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/res"
FILES = {
    "default": ROOT / "values/strings.xml",
    "ru": ROOT / "values-ru/strings.xml",
    "kk": ROOT / "values-kk/strings.xml",
}

def read_keys(path: Path) -> set[str]:
    if not path.is_file():
        raise SystemExit(f"Missing resource file: {path}")
    root = ET.parse(path).getroot()
    keys = [node.attrib.get("name", "") for node in root.findall("string")]
    if any(not key for key in keys):
        raise SystemExit(f"Unnamed <string> resource in {path}")
    duplicates = sorted({key for key in keys if keys.count(key) > 1})
    if duplicates:
        raise SystemExit(f"Duplicate string keys in {path}: {', '.join(duplicates)}")
    return set(keys)

key_sets = {locale: read_keys(path) for locale, path in FILES.items()}
baseline = key_sets["default"]
failed = False
for locale in ("ru", "kk"):
    missing = sorted(baseline - key_sets[locale])
    extra = sorted(key_sets[locale] - baseline)
    if missing or extra:
        failed = True
        print(f"{locale}: missing={missing}; extra={extra}")
if failed:
    sys.exit(1)
print(f"Localization resource check passed: {len(baseline)} keys in default, ru, and kk.")