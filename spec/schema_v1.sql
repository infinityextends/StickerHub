PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;

CREATE TABLE assets (
    id TEXT PRIMARY KEY NOT NULL,              -- UUIDv4
    sha256 TEXT NOT NULL UNIQUE,               -- Lowercase hex, 64 chars
    internal_path TEXT NOT NULL UNIQUE,        -- Relative to assets/original/
    mime_type TEXT NOT NULL,
    file_size INTEGER NOT NULL CHECK(file_size > 0),
    width INTEGER NOT NULL CHECK(width > 0),
    height INTEGER NOT NULL CHECK(height > 0),
    is_animated INTEGER NOT NULL DEFAULT 0 CHECK(is_animated IN (0,1)),
    frame_count INTEGER NOT NULL DEFAULT 1,
    duration_ms INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL                   -- ISO-8601 UTC (YYYY-MM-DDTHH:MM:SSZ)
);

CREATE TABLE sticker_packs (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    source_platform TEXT NOT NULL,             -- 'gallery','zip','files','whatsapp','telegram','share'
    source_identifier TEXT,
    publisher TEXT,
    cover_sticker_id TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE stickers (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE RESTRICT,
    pack_id TEXT REFERENCES sticker_packs(id) ON DELETE SET NULL,
    display_name TEXT NOT NULL,
    is_favourite INTEGER NOT NULL DEFAULT 0 CHECK(is_favourite IN (0,1)),
    is_deleted INTEGER NOT NULL DEFAULT 0 CHECK(is_deleted IN (0,1)),
    usage_count INTEGER NOT NULL DEFAULT 0,
    last_used_at TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE collections (
    id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    description TEXT,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE collection_items (
    collection_id TEXT NOT NULL REFERENCES collections(id) ON DELETE CASCADE,
    sticker_id TEXT NOT NULL REFERENCES stickers(id) ON DELETE CASCADE,
    position INTEGER NOT NULL DEFAULT 0,
    added_at TEXT NOT NULL,
    PRIMARY KEY (collection_id, sticker_id)
);

CREATE TABLE sticker_tags (
    sticker_id TEXT NOT NULL REFERENCES stickers(id) ON DELETE CASCADE,
    tag TEXT NOT NULL,
    PRIMARY KEY (sticker_id, tag)
);

CREATE TABLE asset_sources (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE CASCADE,
    source_type TEXT NOT NULL,
    source_name TEXT,
    imported_at TEXT NOT NULL
);

CREATE TABLE renditions (
    id TEXT PRIMARY KEY NOT NULL,
    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE CASCADE,
    rendition_type TEXT NOT NULL,              -- 'thumbnail','keyboard_preview','static_fallback','whatsapp_static'
    mime_type TEXT NOT NULL,
    relative_path TEXT NOT NULL UNIQUE,
    width INTEGER NOT NULL,
    height INTEGER NOT NULL,
    file_size INTEGER NOT NULL,
    engine_version TEXT NOT NULL,
    created_at TEXT NOT NULL,
    UNIQUE(asset_id, rendition_type, engine_version)
);

CREATE TABLE import_jobs (
    id TEXT PRIMARY KEY NOT NULL,
    source_type TEXT NOT NULL,
    status TEXT NOT NULL CHECK(status IN ('QUEUED','RUNNING','PAUSED_RECOVERABLE','COMPLETED','PARTIAL','FAILED','CANCELLED')),
    total_items INTEGER NOT NULL DEFAULT 0,
    processed_items INTEGER NOT NULL DEFAULT 0,
    failed_items INTEGER NOT NULL DEFAULT 0,
    created_at TEXT NOT NULL,
    completed_at TEXT
);

CREATE TABLE import_job_items (
    id TEXT PRIMARY KEY NOT NULL,
    job_id TEXT NOT NULL REFERENCES import_jobs(id) ON DELETE CASCADE,
    source_label TEXT NOT NULL,                -- Sanitized filename, never raw sensitive path
    status TEXT NOT NULL,
    error_code TEXT,
    asset_id TEXT REFERENCES assets(id) ON DELETE SET NULL
);

CREATE VIRTUAL TABLE sticker_fts USING fts5(
    sticker_id UNINDEXED,
    display_name,
    pack_name,
    tags,
    collections,
    tokenize='unicode61 remove_diacritics 2'
);

CREATE INDEX idx_stickers_asset ON stickers(asset_id);
CREATE INDEX idx_stickers_pack ON stickers(pack_id);
CREATE INDEX idx_stickers_fav_used ON stickers(is_deleted, is_favourite, last_used_at DESC);
CREATE INDEX idx_tags_tag ON sticker_tags(tag);
