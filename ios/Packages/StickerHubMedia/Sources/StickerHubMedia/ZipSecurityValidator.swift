import Foundation
import StickerHubCore
import ZIPFoundation

public struct ExtractedEntry: Sendable {
    public let label: String
    public let stagedURL: URL
}

/// Hardened ZIP validator enforcing Section 17 budgets on iOS:
/// Max 500 entries, 250 MB decompressed cap, 100:1 ratio, no path traversal, no nested ZIPs.
public enum ZipSecurityValidator {
    public static func extractSafely(archiveURL: URL, stagingDirectory: URL) throws -> [ExtractedEntry] {
        guard let archive = Archive(url: archiveURL, accessMode: .read) else {
            throw StickerHubErrorCode.ERR_CORRUPT_MEDIA
        }
        let fm = FileManager.default
        try fm.createDirectory(at: stagingDirectory, withIntermediateDirectories: true)
        let basePath = stagingDirectory.standardizedFileURL.path

        var entryCount = 0
        var totalBytes: Int64 = 0
        var extracted: [ExtractedEntry] = []

        for entry in archive {
            if entry.type == .directory { continue }
            if entry.type == .symlink {
                throw StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL
            }
            entryCount += 1
            if entryCount > ResourceBudgets.maxZipEntries {
                throw StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT
            }

            let rawPath = entry.path
            if rawPath.hasPrefix("/") || rawPath.hasPrefix("\\") || rawPath.split(whereSeparator: { $0 == "/" || $0 == "\\" }).contains("..") {
                throw StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL
            }
            if rawPath.lowercased().hasSuffix(".zip") {
                throw StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT
            }

            let compressed = Int64(entry.compressedSize)
            let uncompressed = Int64(entry.uncompressedSize)
            if compressed > 0 && (Double(uncompressed) / Double(compressed)) > ResourceBudgets.maxZipCompressionRatio {
                throw StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT
            }
            totalBytes += uncompressed
            if totalBytes > ResourceBudgets.maxZipDecompressedBytes {
                throw StickerHubErrorCode.ERR_ARCHIVE_BOMB_LIMIT
            }

            let destURL = stagingDirectory.appendingPathComponent("\(UUID().uuidString).tmp").standardizedFileURL
            guard destURL.path.hasPrefix(basePath + "/") else {
                throw StickerHubErrorCode.ERR_ARCHIVE_PATH_TRAVERSAL
            }
            _ = try archive.extract(entry, to: destURL)
            let safeLabel = URL(fileURLWithPath: rawPath).lastPathComponent
            extracted.append(ExtractedEntry(label: safeLabel, stagedURL: destURL))
        }
        return extracted
    }
}
