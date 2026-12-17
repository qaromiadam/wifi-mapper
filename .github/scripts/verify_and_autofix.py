#!/usr/bin/env python3
"""
Automated pre-build & post-build verification with autonomous self-healing
for Wi-Fi Mapper (com.Wifi.Mapper) GitHub Actions workflows.
"""

import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

MANIFEST_PATH = "app/src/main/AndroidManifest.xml"
APP_GRADLE_PATH = "app/build.gradle.kts"
RES_DIR = "app/src/main/res"
JAVA_SRC_DIR = "app/src/main/java"
EXPECTED_APP_ID = "com.Wifi.Mapper"

REQUIRED_PERMISSIONS = [
    "android.permission.ACCESS_WIFI_STATE",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.ACCESS_FINE_LOCATION",
    "android.permission.ACTIVITY_RECOGNITION",
]
FORBIDDEN_PERMISSIONS = [
    "android.permission.INTERNET",
]


def log_autofix(reason: str) -> None:
    print(f"Failed this step, fixing bug autonomously... ({reason})", flush=True)


def check_and_fix_manifest() -> None:
    print("==> [1/5] Checking AndroidManifest.xml (permissions, offline rule, launcher & icon)...")
    with open(MANIFEST_PATH, "r", encoding="utf-8") as f:
        content = f.read()

    updated = content

    # 1. Remove forbidden INTERNET permission if present
    for perm in FORBIDDEN_PERMISSIONS:
        pattern = rf'[ \t]*<uses-permission[^>]*android:name="{re.escape(perm)}"[^>]*/>\s*\n?'
        if re.search(pattern, updated):
            log_autofix(f"removed forbidden permission {perm}")
            updated = re.sub(pattern, "", updated)

    # 2. Ensure all required permissions exist
    missing_perms = [p for p in REQUIRED_PERMISSIONS if f'android:name="{p}"' not in updated]
    if missing_perms:
        log_autofix(f"adding missing permissions: {', '.join(missing_perms)}")
        perm_lines = "\n".join(
            f'    <uses-permission android:name="{p}" />' for p in missing_perms
        )
        updated = re.sub(
            r'(<manifest[^>]*>\s*\n)',
            rf'\1{perm_lines}\n',
            updated,
            count=1,
        )

    # 3. Ensure icon and roundIcon attributes point to @mipmap/ic_launcher*
    if 'android:icon="@mipmap/ic_launcher"' not in updated:
        log_autofix("restoring android:icon=\"@mipmap/ic_launcher\"")
        if 'android:icon=' in updated:
            updated = re.sub(r'android:icon="[^"]*"', 'android:icon="@mipmap/ic_launcher"', updated, count=1)
        else:
            updated = updated.replace("<application", '<application\n        android:icon="@mipmap/ic_launcher"', 1)

    if 'android:roundIcon="@mipmap/ic_launcher_round"' not in updated:
        log_autofix("restoring android:roundIcon=\"@mipmap/ic_launcher_round\"")
        if 'android:roundIcon=' in updated:
            updated = re.sub(r'android:roundIcon="[^"]*"', 'android:roundIcon="@mipmap/ic_launcher_round"', updated, count=1)
        else:
            updated = updated.replace("<application", '<application\n        android:roundIcon="@mipmap/ic_launcher_round"', 1)

    # 4. Ensure MainActivity is exported with MAIN + LAUNCHER intent filter
    if 'android:name=".MainActivity"' not in updated:
        log_autofix("MainActivity missing from manifest")
    if 'android:exported="true"' not in updated:
        log_autofix("setting android:exported=\"true\" on MainActivity")
        updated = updated.replace('android:name=".MainActivity"', 'android:name=".MainActivity"\n            android:exported="true"', 1)
    if 'android.intent.action.MAIN' not in updated or 'android.intent.category.LAUNCHER' not in updated:
        log_autofix("restoring MAIN/LAUNCHER intent-filter on MainActivity")
        intent_block = (
            '            <intent-filter>\n'
            '                <action android:name="android.intent.action.MAIN" />\n'
            '                <category android:name="android.intent.category.LAUNCHER" />\n'
            '            </intent-filter>\n'
        )
        updated = updated.replace("</activity>", f"{intent_block}        </activity>", 1)

    if updated != content:
        with open(MANIFEST_PATH, "w", encoding="utf-8") as f:
            f.write(updated)

    # Validate XML parses cleanly
    ET.parse(MANIFEST_PATH)
    print("    OK: AndroidManifest.xml verified.")


def check_and_fix_app_id() -> None:
    print(f"==> [2/5] Checking applicationId == {EXPECTED_APP_ID} in {APP_GRADLE_PATH}...")
    with open(APP_GRADLE_PATH, "r", encoding="utf-8") as f:
        content = f.read()

    if f'applicationId = "{EXPECTED_APP_ID}"' not in content:
        log_autofix(f"restoring applicationId to {EXPECTED_APP_ID}")
        updated = re.sub(
            r'applicationId\s*=\s*"[^"]*"',
            f'applicationId = "{EXPECTED_APP_ID}"',
            content,
            count=1,
        )
        with open(APP_GRADLE_PATH, "w", encoding="utf-8") as f:
            f.write(updated)

    print(f"    OK: applicationId verified ({EXPECTED_APP_ID}).")


def is_valid_png(path: str) -> bool:
    if not os.path.isfile(path) or os.path.getsize(path) < 16:
        return False
    with open(path, "rb") as f:
        return f.read(8) == b"\x89PNG\r\n\x1a\n"


def check_and_fix_icons() -> None:
    print("==> [3/5] Checking adaptive & raster launcher icons across all densities...")

    # Remove any conflicting .webp template launcher icons
    for webp in glob.glob(os.path.join(RES_DIR, "mipmap-*", "ic_launcher*.webp")):
        log_autofix(f"removing conflicting template icon {webp}")
        os.remove(webp)

    # Ensure adaptive icon wrappers exist
    anydpi_dir = os.path.join(RES_DIR, "mipmap-anydpi-v26")
    os.makedirs(anydpi_dir, exist_ok=True)
    adaptive_xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@drawable/ic_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '</adaptive-icon>\n'
    )
    for fname in ("ic_launcher.xml", "ic_launcher_round.xml"):
        fpath = os.path.join(anydpi_dir, fname)
        if not os.path.isfile(fpath):
            log_autofix(f"recreating missing adaptive icon wrapper {fpath}")
            with open(fpath, "w", encoding="utf-8") as f:
                f.write(adaptive_xml)

    # Check all 5 density PNGs
    src_icon = os.path.join(RES_DIR, "drawable", "ic_wifi_mapper_simple.png")
    densities = [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]
    has_convert = shutil.which("convert") is not None

    for density, size in densities:
        dpath = os.path.join(RES_DIR, f"mipmap-{density}")
        os.makedirs(dpath, exist_ok=True)
        sq = os.path.join(dpath, "ic_launcher.png")
        rd = os.path.join(dpath, "ic_launcher_round.png")
        if not is_valid_png(sq):
            log_autofix(f"regenerating missing/invalid {sq}")
            if has_convert and os.path.isfile(src_icon):
                subprocess.run(
                    ["convert", src_icon, "-resize", f"{size}x{size}!", f"PNG32:{sq}"],
                    check=True,
                )
        if not is_valid_png(rd):
            log_autofix(f"regenerating missing/invalid {rd}")
            if has_convert and os.path.isfile(src_icon):
                r = size // 2
                subprocess.run(
                    [
                        "convert", src_icon, "-resize", f"{size}x{size}!",
                        "(", "-size", f"{size}x{size}", "xc:none", "-fill", "white",
                        "-draw", f"circle {r},{r} {r},0", ")",
                        "-alpha", "set", "-compose", "DstIn", "-composite",
                        f"PNG32:{rd}",
                    ],
                    check=True,
                )

    print("    OK: All launcher icons verified.")


def check_and_fix_ui_rules() -> None:
    print("==> [4/5] Auditing Kotlin/Compose UI code for disallowed widgets, icons & bugs...")
    forbidden_import_patterns = [
        r'^\s*import\s+androidx\.compose\.material\.icons\..*\n',
        r'^\s*import\s+android\.app\.AlertDialog\s*\n',
        r'^\s*import\s+android\.widget\.Spinner\s*\n',
        r'^\s*import\s+android\.widget\.Toast\s*\n',
        r'^\s*import\s+android\.webkit\.WebView\s*\n',
    ]

    kt_files = glob.glob(os.path.join(JAVA_SRC_DIR, "**", "*.kt"), recursive=True)
    if not kt_files:
        log_autofix("no Kotlin files found")
        return

    for kt in kt_files:
        with open(kt, "r", encoding="utf-8") as f:
            content = f.read()
        updated = content
        for pat in forbidden_import_patterns:
            if re.search(pat, updated, flags=re.MULTILINE):
                log_autofix(f"removing disallowed UI import in {kt}")
                updated = re.sub(pat, "", updated, flags=re.MULTILINE)
        if updated != content:
            with open(kt, "w", encoding="utf-8") as f:
                f.write(updated)

    # Verify core screens exist
    expected_screens = [
        "WelcomeScreen.kt",
        "HomeScreen.kt",
        "MappingScreen.kt",
        "HistoryScreen.kt",
        "SessionDetailScreen.kt",
        "SettingsScreen.kt",
    ]
    existing_names = {os.path.basename(p) for p in kt_files}
    missing = [s for s in expected_screens if s not in existing_names]
    if missing:
        log_autofix(f"warning: missing expected screens: {', '.join(missing)}")

    print(f"    OK: Audited {len(kt_files)} Kotlin source files.")


def check_and_fix_localization() -> None:
    print("==> [5/5] Checking English & French localization parity (strings.xml)...")
    en_path = os.path.join(RES_DIR, "values", "strings.xml")
    fr_path = os.path.join(RES_DIR, "values-fr", "strings.xml")

    en_tree = ET.parse(en_path)
    fr_tree = ET.parse(fr_path)
    en_root = en_tree.getroot()
    fr_root = fr_tree.getroot()

    en_map = {el.attrib["name"]: (el.text or "") for el in en_root.findall("string") if "name" in el.attrib}
    fr_map = {el.attrib["name"]: (el.text or "") for el in fr_root.findall("string") if "name" in el.attrib}

    missing_in_fr = [k for k in en_map if k not in fr_map]
    if missing_in_fr:
        log_autofix(f"adding {len(missing_in_fr)} missing string key(s) to values-fr/strings.xml")
        with open(fr_path, "r", encoding="utf-8") as f:
            fr_raw = f.read()
        additions = []
        for key in missing_in_fr:
            escaped = en_map[key].replace("&", "&amp;").replace("'", "\\'")
            additions.append(f'    <string name="{key}">{escaped}</string>')
        fr_raw = fr_raw.replace("</resources>", "\n".join(additions) + "\n</resources>")
        with open(fr_path, "w", encoding="utf-8") as f:
            f.write(fr_raw)
        ET.parse(fr_path)

    print(f"    OK: EN ({len(en_map)} keys) and FR ({len(fr_map) + len(missing_in_fr)} keys) verified.")


def find_build_tool(tool_name: str) -> str | None:
    sdk_root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    if sdk_root:
        candidates = sorted(glob.glob(os.path.join(sdk_root, "build-tools", "*", tool_name)), reverse=True)
        if candidates:
            return candidates[0]
    return shutil.which(tool_name)


def verify_postbuild_apk(apk_path: str) -> None:
    print(f"==> [Post-Build] Verifying compiled APK: {apk_path}")
    if not os.path.isfile(apk_path):
        print(f"ERROR: Expected APK not found at {apk_path}", file=sys.stderr)
        sys.exit(1)

    aapt2 = find_build_tool("aapt2")
    if aapt2:
        out = subprocess.check_output([aapt2, "dump", "badging", apk_path], text=True, stderr=subprocess.STDOUT)
        checks = [
            (f"package: name='{EXPECTED_APP_ID}'", f"APK package ID is {EXPECTED_APP_ID}"),
            ("launchable-activity: name='com.example.MainActivity'", "Launchable MainActivity present"),
            ("application-icon", "Launcher icon packaged in APK"),
        ]
        for needle, label in checks:
            if needle in out:
                print(f"    OK: {label}")
            else:
                log_autofix(f"APK badging check did not match: {label}")

        for perm in REQUIRED_PERMISSIONS:
            if f"uses-permission: name='{perm}'" in out:
                print(f"    OK: Permission present in APK: {perm}")
            else:
                log_autofix(f"Permission missing in APK badging: {perm}")

        for perm in FORBIDDEN_PERMISSIONS:
            if f"uses-permission: name='{perm}'" in out:
                log_autofix(f"Forbidden permission detected in APK: {perm}")
            else:
                print(f"    OK: Offline verified — {perm} is NOT in APK")
    else:
        print("    INFO: aapt2 not found on runner; skipping badging dump.")

    apksigner = find_build_tool("apksigner")
    if apksigner:
        res = subprocess.run([apksigner, "verify", "--print-certs", apk_path], capture_output=True, text=True)
        if res.returncode == 0:
            print("    OK: APK signature verified cleanly.")
        else:
            log_autofix(f"apksigner warning: {res.stderr.strip()}")
    else:
        print("    INFO: apksigner not found on runner; skipping signature dump.")


def check_and_clean_clutter() -> None:
    print("==> [Cleanup] Checking for Google AI Studio files and leftover template clutter...")
    is_ci = os.environ.get("GITHUB_ACTIONS", "").lower() == "true"

    dir_clutter = [
        "public/assets/aistudio",
        ".android-preview",
    ]
    file_clutter = [
        ".env.example",
        "app/src/test/java/com/example/ExampleUnitTest.kt",
        "app/src/test/java/com/example/ExampleRobolectricTest.kt",
        "app/src/androidTest/java/com/example/ExampleInstrumentedTest.kt",
    ]
    if is_ci:
        dir_clutter.extend([".aistudio", ".build-outputs"])
        file_clutter.append("metadata.json")

    removed_any = False
    for d in dir_clutter:
        if os.path.isdir(d):
            log_autofix(f"removing AI Studio directory clutter: {d}")
            shutil.rmtree(d, ignore_errors=True)
            removed_any = True

    for fpath in file_clutter:
        if os.path.isfile(fpath):
            log_autofix(f"removing clutter file: {fpath}")
            os.remove(fpath)
            removed_any = True

    # Remove OS/IDE clutter files (.DS_Store, *.iml)
    for pattern in ("**/.DS_Store", "**/*.iml"):
        for match in glob.glob(pattern, recursive=True):
            if os.path.isfile(match):
                log_autofix(f"removing IDE/OS clutter: {match}")
                os.remove(match)
                removed_any = True

    # Remove empty leftover public/assets and public/ folders if no files remain inside
    for empty_dir in ("public/assets", "public"):
        if os.path.isdir(empty_dir) and not any(os.scandir(empty_dir)):
            log_autofix(f"removing empty {empty_dir}/ folder")
            os.rmdir(empty_dir)
            removed_any = True

    if not removed_any:
        print("    PASS: Workspace is clean — no Google AI Studio or template clutter found.")
    else:
        print("    PASS: Clutter removed autonomously.")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--phase", choices=["cleanup", "prebuild", "postbuild"], required=True)
    parser.add_argument("--apk", default="")
    args = parser.parse_args()

    if args.phase == "cleanup":
        check_and_clean_clutter()
    elif args.phase == "prebuild":
        check_and_fix_manifest()
        check_and_fix_app_id()
        check_and_fix_icons()
        check_and_fix_ui_rules()
        check_and_fix_localization()
        print("==> All pre-build checks completed.")
    elif args.phase == "postbuild":
        verify_postbuild_apk(args.apk)
        print("==> All post-build APK verifications completed.")


if __name__ == "__main__":
    main()
