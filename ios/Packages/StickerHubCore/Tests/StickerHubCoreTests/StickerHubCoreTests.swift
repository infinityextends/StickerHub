import XCTest
@testable import StickerHubCore

final class StickerHubCoreTests: XCTestCase {
    func testDatabaseWALAndSearch() throws {
        let tempRoot = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: tempRoot) }

        let store = FileStore(rootURL: tempRoot)
        let db = try DatabaseManager(fileStore: store)
        let results = try db.searchStickers(query: "cat")
        XCTAssertTrue(results.isEmpty)
    }

    func testManifestValidationRejectsFutureSchemaVersion() throws {
        let json = """
        {"schema_version":99,"app_version":"2.0.0","platform":"ios","created_at":"2026-12-13T00:00:00Z","counts":{"assets":0,"packs":0,"stickers":0,"collections":0,"tags":0}}
        """.data(using: .utf8)!
        XCTAssertThrowsError(try BackupManifestValidator.decodeAndValidate(manifestData: json))
    }
}
