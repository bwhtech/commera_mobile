// swift-tools-version: 6.2
import PackageDescription

let package = Package(
    name: "CommeraCore",
    platforms: [
        .iOS(.v18),
        .macOS(.v15)
    ],
    products: [
        .library(
            name: "CommeraCore",
            targets: ["CommeraCore"]
        )
    ],
    targets: [
        .target(
            name: "CommeraCore"
        ),
        .testTarget(
            name: "CommeraCoreTests",
            dependencies: ["CommeraCore"]
        )
    ]
)
