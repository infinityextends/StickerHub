"""Verify Gate 0 spec contracts: SQLite schema, JSON manifest schema, error codes, and corpus."""
import json
import os
import re
import sqlite3
import tempfile
import zipfile

SPEC_DIR = os.path.dirname(__file__)


def verify_sqlite_schema() -> None:
    schema_path = os.path.join(SPEC_DIR, "schema_v1.sql")
    with open(schema_path, "r", encoding="utf-8") as f:
        sql = f.read()
    with tempfile.TemporaryDirectory() as tmp:
        db_path = os.path.join(tmp, "test.sqlite")
        conn = sqlite3.connect(db_path)
        conn.executescript(sql)
        # Verify ON DELETE RESTRICT on stickers.asset_id
        conn.execute(
            "INSERT INTO assets VALUES ('a1','aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa','aa/aa.png','image/png',100,64,64,0,1,0,'2026-12-13T00:00:00Z')"
        )
        conn.execute(
            "INSERT INTO stickers VALUES ('s1','a1',NULL,'Cat',0,0,0,NULL,'2026-12-13T00:00:00Z','2026-12-13T00:00:00Z')"
        )
        try:
            conn.execute("DELETE FROM assets WHERE id='a1'")
            raise AssertionError("Expected FOREIGN KEY RESTRICT failure")
        except sqlite3.IntegrityError:
            pass
        # Verify FTS5 query works
        conn.execute("INSERT INTO sticker_fts(sticker_id, display_name, pack_name, tags, collections) VALUES ('s1','Cat Laugh','Cozy Cats','cat funny','Favs')")
        rows = conn.execute("SELECT sticker_id FROM sticker_fts WHERE sticker_fts MATCH 'cat*'").fetchall()
        assert rows == [("s1",)], f"Unexpected FTS5 result: {rows}"
        conn.close()
    print("[PASS] schema_v1.sql loaded, ON DELETE RESTRICT & FTS5 verified.")


def verify_manifest_schema() -> None:
    with open(os.path.join(SPEC_DIR, "archive_manifest_v1.schema.json"), "r", encoding="utf-8") as f:
        schema = json.load(f)
    with open(os.path.join(SPEC_DIR, "sample_manifest_v1.json"), "r", encoding="utf-8") as f:
        sample = json.load(f)
    for req in schema["required"]:
        assert req in sample, f"Missing required field: {req}"
    assert sample["schema_version"] == 1
    assert sample["platform"] in ("android", "ios")
    assert re.match(schema["properties"]["created_at"]["pattern"], sample["created_at"])
    for req in schema["properties"]["counts"]["required"]:
        assert isinstance(sample["counts"][req], int) and sample["counts"][req] >= 0
    print("[PASS] archive_manifest_v1.schema.json & sample_manifest_v1.json verified.")


def verify_error_codes() -> None:
    with open(os.path.join(SPEC_DIR, "error_codes.json"), "r", encoding="utf-8") as f:
        data = json.load(f)
    expected = {
        "ERR_UNSUPPORTED_FORMAT",
        "ERR_CORRUPT_MEDIA",
        "ERR_ARCHIVE_PATH_TRAVERSAL",
        "ERR_ARCHIVE_BOMB_LIMIT",
        "ERR_ARCHIVE_ENCRYPTED",
        "ERR_EXCEEDS_RESOURCE_BUDGET",
        "ERR_STORAGE_FULL",
        "ERR_PERMISSION_REVOKED",
    }
    actual = {e["code"] for e in data["errors"]}
    assert actual == expected, f"Error code mismatch: {actual ^ expected}"
    print("[PASS] error_codes.json verified (all 8 canonical codes present).")


def verify_corpus() -> None:
    corpus_dir = os.path.join(SPEC_DIR, "test_corpus")
    expected_files = [
        "valid_static.png",
        "valid_static.webp",
        "valid_animated.webp",
        "valid_photo.jpg",
        "valid_animated.gif",
        "valid_pack.zip",
        "corrupt_header.png",
        "truncated_file.png",
        "zip_slip.zip",
        "zip_bomb.zip",
        "encrypted.zip",
        "pixel_flood_10000x10000.png",
    ]
    for name in expected_files:
        p = os.path.join(corpus_dir, name)
        assert os.path.isfile(p) and os.path.getsize(p) > 0, f"Missing/empty fixture: {name}"
    with zipfile.ZipFile(os.path.join(corpus_dir, "zip_slip.zip"), "r") as zf:
        assert any(".." in n for n in zf.namelist()), "zip_slip.zip missing traversal entry"
    print(f"[PASS] test_corpus/ verified ({len(expected_files)} fixtures).")


if __name__ == "__main__":
    verify_sqlite_schema()
    verify_manifest_schema()
    verify_error_codes()
    verify_corpus()
