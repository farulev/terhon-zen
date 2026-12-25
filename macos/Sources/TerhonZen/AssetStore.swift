import Foundation
import AppKit

enum AssetStore {
    static var resourcesRoot: URL {
        if let bundled = Bundle.main.resourceURL {
            let scenes = bundled.appendingPathComponent("Scenes")
            if FileManager.default.fileExists(atPath: scenes.path) {
                return bundled
            }
        }
        // Developer fallback: walk up to the repo and use converted/copied assets if present.
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<8 {
            url.deleteLastPathComponent()
            let candidate = url.appendingPathComponent("macos/Resources")
            if FileManager.default.fileExists(atPath: candidate.path) {
                return candidate
            }
        }
        return Bundle.main.resourceURL ?? URL(fileURLWithPath: FileManager.default.currentDirectoryPath)
    }

    static func sceneURL(_ name: String) -> URL? {
        let root = resourcesRoot
        let candidates = [
            root.appendingPathComponent("Scenes/\(name).webp"),
            root.appendingPathComponent("Scenes/\(name).jpg"),
            root.appendingPathComponent("\(name).webp")
        ]
        return candidates.first { FileManager.default.fileExists(atPath: $0.path) }
    }

    static func loopURL(_ name: String) -> URL? {
        let root = resourcesRoot
        let candidates = [
            root.appendingPathComponent("Audio/\(name).caf"),
            root.appendingPathComponent("Audio/\(name).m4a"),
            root.appendingPathComponent("Audio/\(name).wav"),
            root.appendingPathComponent("Audio/\(name).ogg")
        ]
        return candidates.first { FileManager.default.fileExists(atPath: $0.path) }
    }

    static func bellURL() -> URL? {
        loopURL("ambient_bell")
    }

    static func bundledModelURL() -> URL? {
        let url = resourcesRoot.appendingPathComponent("models/terhon-zen-offline.gguf")
        return FileManager.default.fileExists(atPath: url.path) ? url : nil
    }

    static func llamaServerURL() -> URL? {
        let candidates = [
            Bundle.main.bundleURL.appendingPathComponent("Contents/MacOS/llama-server"),
            resourcesRoot.appendingPathComponent("runtime/llama-server")
        ]
        return candidates.first { FileManager.default.isExecutableFile(atPath: $0.path) }
    }

    static func loadImage(_ name: String) -> NSImage? {
        guard let url = sceneURL(name) else { return nil }
        return NSImage(contentsOf: url)
    }
}
