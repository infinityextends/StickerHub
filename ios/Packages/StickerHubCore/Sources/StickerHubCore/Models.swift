import Foundation

public enum StickerHubErrorCode: String, Error, Codable, Sendable {
    case ERR_UNSUPPORTED_FORMAT
    case ERR_CORRUPT_MEDIA
    case ERR_ARCHIVE_PATH_TRAVERSAL
    case ERR_ARCHIVE_BOMB_LIMIT
    case ERR_ARCHIVE_ENCRYPTED
    case ERR_EXCEEDS_RESOURCE_BUDGET
    case ERR_STORAGE_FULL
    case ERR_PERMISSION_REVOKED

    public var isRetryable: Bool {
        switch self {
        case .ERR_STORAGE_FULL, .ERR_PERMISSION_REVOKED: return true
        default: return false
        }
    }
}

public enum MediaFormat: String, Codable, Sendable {
    case png = "image/png"
    case webp = "image/webp"
    case jpeg = "image/jpeg"
    case gif = "image/gif"

    public var fileExtension: String {
        switch self {
        case .png: return "png"
        case .webp: return "webp"
        case .jpeg: return "jpg"
        case .gif: return "gif"
        }
    }
}

public enum ResourceBudgets {
    public static let maxPngBytes: Int64 = 15 * 1024 * 1024
    public static let maxWebpBytes: Int64 = 15 * 1024 * 1024
    public static let maxJpegBytes: Int64 = 15 * 1024 * 1024
    public static let maxGifBytes: Int64 = 20 * 1024 * 1024
    public static let maxStaticDimensionPx = 4096
    public static let maxGifDimensionPx = 2048
    public static let maxAnimatedFrames = 300
    public static let maxZipEntries = 500
    public static let maxZipDecompressedBytes: Int64 = 250 * 1024 * 1024
    public static let maxZipCompressionRatio: Double = 100.0
    public static let thumbnailSizePx = 256
    public static let extensionImageCacheLimitBytes = 15 * 1024 * 1024
}

public struct AssetRecord: Codable, Equatable, Sendable {
    public let id: String
    public let sha256: String
    public let internalPath: String
    public let mimeType: String
    public let fileSize: Int64
    public let width: Int
    public let height: Int
    public let isAnimated: Bool
    public let frameCount: Int
    public let durationMs: Int
    public let createdAt: String

    enum CodingKeys: String, CodingKey {
        case id, sha256, width, height
        case internalPath = "internal_path"
        case mimeType = "mime_type"
        case fileSize = "file_size"
        case isAnimated = "is_animated"
        case frameCount = "frame_count"
        case durationMs = "duration_ms"
        case createdAt = "created_at"
    }
}

public struct StickerPackRecord: Codable, Equatable, Sendable {
    public let id: String
    public let name: String
    public let sourcePlatform: String
    public let sourceIdentifier: String?
    public let publisher: String?
    public let coverStickerId: String?
    public let createdAt: String
    public let updatedAt: String

    enum CodingKeys: String, CodingKey {
        case id, name, publisher
        case sourcePlatform = "source_platform"
        case sourceIdentifier = "source_identifier"
        case coverStickerId = "cover_sticker_id"
        case createdAt = "created_at"
        case updatedAt = "updated_at"
    }
}

public struct StickerRecord: Codable, Equatable, Sendable {
    public let id: String
    public let assetId: String
    public let packId: String?
    public var displayName: String
    public var isFavourite: Bool
    public var isDeleted: Bool
    public var usageCount: Int
    public var lastUsedAt: String?
    public let createdAt: String
    public var updatedAt: String

    enum CodingKeys: String, CodingKey {
        case id
        case assetId = "asset_id"
        case packId = "pack_id"
        case displayName = "display_name"
        case isFavourite = "is_favourite"
        case isDeleted = "is_deleted"
        case usageCount = "usage_count"
        case lastUsedAt = "last_used_at"
        case createdAt = "created_at"
        case updatedAt = "updated_at"
    }
}

public struct CollectionRecord: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let name: String
    public let description: String?
    public let createdAt: String
    public let updatedAt: String

    enum CodingKeys: String, CodingKey {
        case id, name, description
        case createdAt = "created_at"
        case updatedAt = "updated_at"
    }
}

public struct StickerWithAsset: Identifiable, Equatable, Sendable {
    public var id: String { sticker.id }
    public let sticker: StickerRecord
    public let asset: AssetRecord
    public let thumbnailRelativePath: String?
    public let keyboardPreviewRelativePath: String?
}
