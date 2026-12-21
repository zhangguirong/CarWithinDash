#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate android-update.json from the exact release APK. No upload is performed.

Version fields default to `android/app/build.gradle.kts`; override via CLI when
needed (e.g. CI artifacts already stamped). releaseTag follows the single
dual-platform tag convention (vX.Y.Z); pass --tag android-vX.Y.Z for Android-only
releases. The JSON is committed to `updates/android-update.json` alongside the
Release asset with identical content.
"""
import argparse
import hashlib
import json
import re
from pathlib import Path

GRADLE = Path(__file__).resolve().parents[1] / "android/app/build.gradle.kts"


def read_gradle(field: str) -> str:
    text = GRADLE.read_text(encoding="utf-8")
    match = re.search(rf"{field}\s*=\s*(\d+|\"[^\"]+\")", text)
    if not match:
        raise SystemExit(f"cannot find {field} in {GRADLE}")
    value = match.group(1)
    return value.strip('"')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--notes", required=True, help="UTF-8 update summary")
    parser.add_argument("--version-name", help="default: versionName from build.gradle.kts")
    parser.add_argument("--version-code", type=int, help="default: versionCode from build.gradle.kts")
    parser.add_argument("--min-sdk", type=int, help="default: minSdk from build.gradle.kts")
    parser.add_argument("--tag", help="default: v<version-name> (dual-platform tag)")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.apk.resolve() == args.output.resolve():
        parser.error("output must not overwrite the APK")
    version = args.version_name or read_gradle("versionName")
    build = args.version_code or int(read_gradle("versionCode"))
    min_sdk = args.min_sdk or int(read_gradle("minSdk"))
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
        parser.error("version must have three numeric components")
    if build <= 0:
        parser.error("versionCode must be a positive integer")
    if min_sdk < 26:
        parser.error("minSdk must be >= 26 (client hard-checks it)")
    tag = args.tag or ("v" + version)
    if tag.startswith("android-"):
        expected = "android-v" + version
    else:
        expected = "v" + version
    if tag != expected:
        parser.error(f"tag {tag!r} must equal {expected!r}")
    notes = args.notes.strip()
    if not notes:
        parser.error("notes must not be empty")
    digest = hashlib.sha256()
    with args.apk.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    metadata = dict(schemaVersion=1, product="CarWithin", platform="android",
                    versionName=version, versionCode=build, minSdk=min_sdk,
                    releaseTag=tag, apkName=args.apk.name,
                    size=args.apk.stat().st_size, sha256=digest.hexdigest(),
                    notes=notes)
    args.output.write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
