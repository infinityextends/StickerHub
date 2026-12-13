import XCTest
@testable import StickerHubMedia
@testable import StickerHubCore

final class StickerHubMediaTests: XCTestCase {
    func testMagicByteSnifferRecognizesCoreFormats() throws {
        let png = Data([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00])
        XCTAssertEqual(try MagicByteSniffer.sniff(data: png), .png)

        let jpg = Data([0xFF, 0xD8, 0xFF, 0xE0])
        XCTAssertEqual(try MagicByteSniffer.sniff(data: jpg), .jpeg)

        let gif = Data("GIF89a".utf8)
        XCTAssertEqual(try MagicByteSniffer.sniff(data: gif), .gif)

        XCTAssertThrowsError(try MagicByteSniffer.sniff(data: Data("BAD!".utf8)))
    }
}
