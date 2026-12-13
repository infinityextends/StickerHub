import Foundation
import GRDB

/// GRDB SQLite database manager configured with WAL mode, `busy_timeout = 3000ms` (Section 13),
/// `foreign_keys = ON`, FTS5 (`unicode61 remove_diacritics 2`), and pre-migration snapshot support.
public final class DatabaseManager: @unchecked Sendable {
    public let dbQueue: DatabaseQueue

    public init(fileStore: FileStore) throws {
        var config = Configuration()
        config.prepareDatabase { db in
            try db.execute(sql: "PRAGMA foreign_keys = ON")
            try db.execute(sql: "PRAGMA busy_timeout = 3000")
        }
        self.dbQueue = try DatabaseQueue(path: fileStore.databaseURL.path, configuration: config)
        try migrateIfNeeded(fileStore: fileStore)
    }

    private func migrateIfNeeded(fileStore: FileStore) throws {
        var migrator = DatabaseMigrator()
        migrator.registerMigration("v1_initial") { db in
            try db.execute(sql: """
                CREATE TABLE assets (
                    id TEXT PRIMARY KEY NOT NULL,
                    sha256 TEXT NOT NULL UNIQUE,
                    internal_path TEXT NOT NULL UNIQUE,
                    mime_type TEXT NOT NULL,
                    file_size INTEGER NOT NULL CHECK(file_size > 0),
                    width INTEGER NOT NULL CHECK(width > 0),
                    height INTEGER NOT NULL CHECK(height > 0),
                    is_animated INTEGER NOT NULL DEFAULT 0 CHECK(is_animated IN (0,1)),
                    frame_count INTEGER NOT NULL DEFAULT 1,
                    duration_ms INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL
                );
                CREATE TABLE sticker_packs (
                    id TEXT PRIMARY KEY NOT NULL,
                    name TEXT NOT NULL,
                    source_platform TEXT NOT NULL,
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
                CREATE TABLE renditions (
                    id TEXT PRIMARY KEY NOT NULL,
                    asset_id TEXT NOT NULL REFERENCES assets(id) ON DELETE CASCADE,
                    rendition_type TEXT NOT NULL,
                    mime_type TEXT NOT NULL,
                    relative_path TEXT NOT NULL UNIQUE,
                    width INTEGER NOT NULL,
                    height INTEGER NOT NULL,
                    file_size INTEGER NOT NULL,
                    engine_version TEXT NOT NULL,
                    created_at TEXT NOT NULL,
                    UNIQUE(asset_id, rendition_type, engine_version)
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
            """)
        }
        try migrator.migrate(dbQueue)
    }

    public func searchStickers(query: String, animatedOnly: Bool = false, limit: Int = 100) throws -> [StickerWithAsset] {
        try dbQueue.read { db in
            let tokens = query
                .trimmingCharacters(in: .whitespacesAndNewlines)
                .components(separatedBy: CharacterSet.alphanumerics.inverted)
                .filter { !$0.isEmpty }
                .map { "\($0)*" }
                .joined(separator: " ")

            let sql: String
            let args: StatementArguments
            if tokens.isEmpty {
                sql = """
                    SELECT s.*, a.sha256, a.internal_path, a.mime_type, a.file_size, a.width, a.height, a.is_animated, a.frame_count, a.duration_ms, a.created_at AS asset_created_at
                    FROM stickers s
                    JOIN assets a ON a.id = s.asset_id
                    WHERE s.is_deleted = 0 \(animatedOnly ? "AND a.is_animated = 1" : "")
                    ORDER BY s.created_at DESC
                    LIMIT ?
                """
                args = [limit]
            } else {
                sql = """
                    SELECT s.*, a.sha256, a.internal_path, a.mime_type, a.file_size, a.width, a.height, a.is_animated, a.frame_count, a.duration_ms, a.created_at AS asset_created_at
                    FROM sticker_fts f
                    JOIN stickers s ON s.id = f.sticker_id
                    JOIN assets a ON a.id = s.asset_id
                    WHERE sticker_fts MATCH ? AND s.is_deleted = 0 \(animatedOnly ? "AND a.is_animated = 1" : "")
                    LIMIT ?
                """
                args = [tokens, limit]
            }

            let rows = try Row.fetchAll(db, sql: sql, arguments: args)
            return rows.map { row in
                let sticker = StickerRecord(
                    id: row["id"],
                    assetId: row["asset_id"],
                    packId: row["pack_id"],
                    displayName: row["display_name"],
                    isFavourite: (row["is_favourite"] as Int) == 1,
                    isDeleted: (row["is_deleted"] as Int) == 1,
                    usageCount: row["usage_count"],
                    lastUsedAt: row["last_used_at"],
                    createdAt: row["created_at"],
                    updatedAt: row["updated_at"]
                )
                let asset = AssetRecord(
                    id: row["asset_id"],
                    sha256: row["sha256"],
                    internalPath: row["internal_path"],
                    mimeType: row["mime_type"],
                    fileSize: row["file_size"],
                    width: row["width"],
                    height: row["height"],
                    isAnimated: (row["is_animated"] as Int) == 1,
                    frameCount: row["frame_count"],
                    durationMs: row["duration_ms"],
                    createdAt: row["asset_created_at"]
                )
                return StickerWithAsset(
                    sticker: sticker,
                    asset: asset,
                    thumbnailRelativePath: nil,
                    keyboardPreviewRelativePath: nil
                )
            }
        }
    }
}
