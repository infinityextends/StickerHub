// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "StickerHubCore",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(name: "StickerHubCore", targets: ["StickerHubCore"])
    ],
    dependencies: [
        .package(url: "https://github.com/groue/GRDB.swift.git", exact: "7.0.0")
    ],
    targets: [
        .target(
            name: "StickerHubCore",
            dependencies: [
                .product(name: "GRDB", package: "GRDB.swift")
            ]
        ),
        .testTarget(
            name: "StickerHubCoreTests",
            dependencies: ["StickerHubCore"]
        )
    ]
)
