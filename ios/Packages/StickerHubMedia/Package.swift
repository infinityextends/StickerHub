// swift-tools-version: 6.0
import PackageDescription

let package = Package(
    name: "StickerHubMedia",
    platforms: [
        .iOS(.v17),
        .macOS(.v14)
    ],
    products: [
        .library(name: "StickerHubMedia", targets: ["StickerHubMedia"])
    ],
    dependencies: [
        .package(path: "../StickerHubCore"),
        .package(url: "https://github.com/weichsel/ZIPFoundation.git", exact: "0.9.19")
    ],
    targets: [
        .target(
            name: "StickerHubMedia",
            dependencies: [
                "StickerHubCore",
                .product(name: "ZIPFoundation", package: "ZIPFoundation")
            ]
        ),
        .testTarget(
            name: "StickerHubMediaTests",
            dependencies: ["StickerHubMedia", "StickerHubCore"]
        )
    ]
)
