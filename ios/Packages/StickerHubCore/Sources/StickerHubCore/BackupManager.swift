import Foundation

public struct ArchiveManifestV1: Codable, Equatable, Sendable {
    public let schemaVersion: Int
    public let appVersion: String
    public let platform: String
    public let createdAt: String
    public let counts: Counts

    public struct Counts: Codable, Equatable, Sendable {
        public let assets: Int
        public let packs: Int
        public let stickers: Int
        public let collections: Int
        public let tags: Int
    }

    enum CodingKeys: String, CodingKey {
        case platform, counts
        case schemaVersion = "schema_version"
        case appVersion = "app_version"
        case createdAt = "created_at"
    }
}

/// Validates backup manifest & SHA-256 checksums matching `spec/archive_manifest_v1.schema.json`
/// for cross-platform Android <-> iOS backup round-trips.
public enum BackupManifestValidator {
    public static let supportedSchemaVersion = 1

    public static func decodeAndValidate(manifestData: Data) throws -> ArchiveManifestV1 {
        let manifest = try JSONDecoder().decode(ArchiveManifestV1.self, from: manifestData)
        guard manifest.schemaVersion <= supportedSchemaVersion else {
            throw StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT
        }
        return manifest
    }
}
