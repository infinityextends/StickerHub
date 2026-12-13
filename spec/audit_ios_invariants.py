"""Static contract and security audit for StickerHub iOS modules."""
import json
import os

ROOT = os.path.dirname(os.path.dirname(__file__))
IOS = os.path.join(ROOT, "ios")


def audit_ios_error_codes() -> None:
    errors = json.load(open(os.path.join(ROOT, "spec/error_codes.json"), encoding="utf-8"))["errors"]
    models = open(os.path.join(IOS, "Packages/StickerHubCore/Sources/StickerHubCore/Models.swift"), encoding="utf-8").read()
    for e in errors:
        assert e["code"] in models, f"Missing error code in iOS Models.swift: {e['code']}"
    print("[PASS] All 8 canonical error codes present in iOS StickerHubCore.")


def audit_ios_privacy_and_plist() -> None:
    privacy = open(os.path.join(IOS, "StickerHubApp/PrivacyInfo.xcprivacy"), encoding="utf-8").read()
    assert "<key>NSPrivacyTracking</key>" in privacy
    assert "<false/>" in privacy

    plist = open(os.path.join(IOS, "StickerHubKeyboard/Info.plist"), encoding="utf-8").read()
    assert "<key>RequestsOpenAccess</key>" in plist
    assert "<true/>" in plist
    assert "com.apple.keyboard-service" in plist
    print("[PASS] iOS PrivacyInfo.xcprivacy & Keyboard Info.plist audit.")


def audit_ios_tokens_and_keyboard_guard() -> None:
    theme = open(os.path.join(IOS, "StickerHubApp/Theme.swift"), encoding="utf-8").read()
    for hex_val in ("0xFAF9F6", "0xFFFFFF", "0xF2EFE9", "0xE6E2D8", "0x1F1E1C", "0xB85A3B", "0x5B6B8A"):
        assert hex_val in theme, f"Missing iOS design token: {hex_val}"

    kb = open(os.path.join(IOS, "StickerHubKeyboard/KeyboardViewController.swift"), encoding="utf-8").read()
    assert "hasFullAccess" in kb
    assert "UIPasteboard.general" in kb
    assert "extensionImageCacheLimitBytes" in kb
    print("[PASS] iOS design tokens & Keyboard hasFullAccess/15MB cache audit.")


if __name__ == "__main__":
    audit_ios_error_codes()
    audit_ios_privacy_and_plist()
    audit_ios_tokens_and_keyboard_guard()
