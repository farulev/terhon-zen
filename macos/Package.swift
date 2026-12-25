// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "TerhonZen",
    platforms: [
        .macOS(.v13)
    ],
    products: [
        .executable(name: "TerhonZen", targets: ["TerhonZen"]),
        .library(name: "TerhonZenCore", targets: ["TerhonZenCore"])
    ],
    targets: [
        .target(
            name: "TerhonZenCore",
            path: "Sources/TerhonZenCore"
        ),
        .executableTarget(
            name: "TerhonZen",
            dependencies: ["TerhonZenCore"],
            path: "Sources/TerhonZen"
        ),
        .testTarget(
            name: "TerhonZenCoreTests",
            dependencies: ["TerhonZenCore"],
            path: "Tests/TerhonZenCoreTests"
        )
    ]
)
