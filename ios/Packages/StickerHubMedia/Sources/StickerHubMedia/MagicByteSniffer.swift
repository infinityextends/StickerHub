import Foundation
import StickerHubCore

public enum MagicByteSniffer {
    private static let pngSignature: [UInt8] = [0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]

    public static func sniff(url: URL) throws -> MediaFormat {
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }
        let data = try handle.read(upToCount: 16) ?? Data()
        return try sniff(data: data)
    }

    public static func sniff(data: Data) throws -> MediaFormat {
        guard data.count >= 3 else { throw StickerHubErrorCode.ERR_CORRUPT_MEDIA }
        let bytes = [UInt8](data)
        if bytes.count >= 8 && Array(bytes.prefix(8)) == pngSignature {
            return .png
        }
        if bytes.count >= 12 &&
            bytes[0] == 0x52 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x46 &&
            bytes[8] == 0x57 && bytes[9] == 0x45 && bytes[10] == 0x42 && bytes[11] == 0x50 {
            return .webp
        }
        if bytes[0] == 0xFF && bytes[1] == 0xD8 && bytes[2] == 0xFF {
            return .jpeg
        }
        if bytes.count >= 6 &&
            bytes[0] == 0x47 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x38 &&
            (bytes[4] == 0x37 || bytes[4] == 0x39) && bytes[5] == 0x61 {
            return .gif
        }
        throw StickerHubErrorCode.ERR_UNSUPPORTED_FORMAT
    }
}
