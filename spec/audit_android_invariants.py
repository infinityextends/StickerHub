"""Static security, architecture, and design-token audit for Android modules."""
import json
import os
import re

ROOT = os.path.dirname(os.path.dirname(__file__))
ANDROID = os.path.join(ROOT, "android")


def audit_manifest_and_file_paths() -> None:
    manifest = open(os.path.join(ANDROID, "app/src/main/AndroidManifest.xml"), encoding="utf-8").read()
    assert "<uses-permission" not in manifest, "Unexpected <uses-permission> declaration in AndroidManifest.xml"
    assert 'android:allowBackup="false"' in manifest
    assert 'android:exported="false"' in manifest
    assert 'android:permission="android.permission.BIND_INPUT_METHOD"' in manifest

    import xml.etree.ElementTree as ET
    fp_tree = ET.parse(os.path.join(ANDROID, "keyboard-ime/src/main/res/xml/file_paths.xml")).getroot()
    paths = [elem.attrib.get("path", "") for elem in fp_tree]
    assert paths == ["stickerhub/renditions/"], f"Unexpected FileProvider paths: {paths}"
    print("[PASS] AndroidManifest & FileProvider scope audit.")


def audit_domain_purity() -> None:
    domain_src = os.path.join(ANDROID, "core-domain/src/main")
    for dirpath, _, filenames in os.walk(domain_src):
        for fn in filenames:
            if fn.endswith(".kt"):
                text = open(os.path.join(dirpath, fn), encoding="utf-8").read()
                assert "import android." not in text and "import androidx." not in text, f"Android import in core-domain: {fn}"
    print("[PASS] core-domain purity audit (zero Android imports).")


def audit_error_codes() -> None:
    errors = json.load(open(os.path.join(ROOT, "spec/error_codes.json"), encoding="utf-8"))["errors"]
    models = open(os.path.join(ANDROID, "core-domain/src/main/kotlin/com/stickerhub/core/domain/model/Models.kt"), encoding="utf-8").read()
    for e in errors:
        assert e["code"] in models, f"Missing error code in Kotlin: {e['code']}"
    print("[PASS] All 8 canonical error codes present in core-domain.")


def audit_design_tokens() -> None:
    theme = open(os.path.join(ANDROID, "feature-library/src/main/kotlin/com/stickerhub/feature/library/theme/StickerHubTheme.kt"), encoding="utf-8").read()
    for hex_val in (
        "FFFAF9F6", "FFFFFFFF", "FFF2EFE9", "FFE6E2D8",
        "FF1F1E1C", "FF5C5852", "FF8A847C",
        "FFC86A4B", "FFB85A3B", "FFF6E8E2", "FF5B6B8A",
        "FF2E7D5B", "FFB26A00", "FFC0392B"
    ):
        assert hex_val in theme, f"Missing design token: {hex_val}"
    print("[PASS] All 14 Section 9.1 design tokens verified.")


def audit_sdk_targets() -> None:
    app_gradle = open(os.path.join(ANDROID, "app/build.gradle.kts"), encoding="utf-8").read()
    assert "compileSdk = 36" in app_gradle
    assert "targetSdk = 36" in app_gradle
    assert "minSdk = 26" in app_gradle
    print("[PASS] SDK targets (minSdk=26, compileSdk=36, targetSdk=36) verified.")


if __name__ == "__main__":
    audit_manifest_and_file_paths()
    audit_domain_purity()
    audit_error_codes()
    audit_design_tokens()
    audit_sdk_targets()
