import CryptoKit
import Foundation

/// Canonical App Group local storage layout (Section 15):
/// <AppGroup>/StickerHub/{db/, assets/original/, renditions/, thumbnails/, temp/, backups/}
public final class FileStore: Sendable {
    public static let appGroupId = "group.com.stickerhub.app"

    public let rootURL: URL
    public var dbDirectory: URL { rootURL.appendingPathComponent("db", isDirectory: true) }
    public var originalsDirectory: URL { rootURL.appendingPathComponent("assets/original", isDirectory: true) }
    public var renditionsDirectory: URL { rootURL.appendingPathComponent("renditions", isDirectory: true) }
    public var thumbnailsDirectory: URL { rootURL.appendingPathComponent("thumbnails", isDirectory: true) }
    public var tempDirectory: URL { rootURL.appendingPathComponent("temp", isDirectory: true) }
    public var backupsDirectory: URL { rootURL.appendingPathComponent("backups", isDirectory: true) }
    public var databaseURL: URL { dbDirectory.appendingPathComponent("stickerhub.sqlite") }

    public init(rootURL: URL? = nil) {
        if let rootURL {
            self.rootURL = rootURL
        } else if let groupURL = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: Self.appGroupId) {
            self.rootURL = groupURL.appendingPathComponent("StickerHub", isDirectory: true)
        } else {
            let docs = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
            self.rootURL = docs.appendingPathComponent("StickerHub", isDirectory: true)
        }
        ensureLayout()
    }

    public func ensureLayout() {
        let fm = FileManager.default
        for dir in [dbDirectory, originalsDirectory, renditionsDirectory, thumbnailsDirectory, tempDirectory, backupsDirectory] {
            try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        }
    }

    public func originalRelativePath(sha256: String, ext: String) -> String {
        let clean = sha256.lowercased()
        let prefix = String(clean.prefix(2))
        return "\(prefix)/\(clean).\(ext.lowercased())"
    }

    public func promoteToOriginal(stagedURL: URL, sha256: String, ext: String) throws -> String {
        let rel = originalRelativePath(sha256: sha256, ext: ext)
        let dest = originalsDirectory.appendingPathComponent(rel)
        let fm = FileManager.default
        try fm.createDirectory(at: dest.deletingLastPathComponent(), withIntermediateDirectories: true)
        if !fm.fileExists(atPath: dest.path) {
            try fm.copyItem(at: stagedURL, to: dest)
        }
        return rel
    }

    /// Allowlist-only cache cleanup (never touches `assets/original/` or `db/`).
    public func clearRegenerableCaches() {
        let fm = FileManager.default
        for dir in [thumbnailsDirectory, renditionsDirectory] {
            if let items = try? fm.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil) {
                for item in items { try? fm.removeItem(at: item) }
            }
        }
    }

    public static func sha256Hex(of fileURL: URL) throws -> String {
        let data = try Data(contentsOf: fileURL, options: .mappedIfSafe)
        let digest = SHA256.hash(data: data)
        return digest.map { String(format: "%02x", $0) }.joined()
    }
}
