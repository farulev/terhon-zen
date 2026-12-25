import SwiftUI
import TerhonZenCore

@main
struct TerhonZenApp: App {
    @StateObject private var model = AppModel()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(model)
                .preferredColorScheme(.dark)
        }
        .windowStyle(.hiddenTitleBar)
        .windowResizability(.contentMinSize)
        .commands {
            CommandGroup(replacing: .newItem) {}
            CommandMenu("Meditation") {
                Button(model.playing ? "Pause" : "Play") { model.togglePlayback() }
                    .keyboardShortcut(.space, modifiers: [])
                Button("Next Sound") { model.stepSound(forward: true) }
                    .keyboardShortcut(.rightArrow, modifiers: [])
                Button("Previous Sound") { model.stepSound(forward: false) }
                    .keyboardShortcut(.leftArrow, modifiers: [])
                Button("Sounds & Scenes") { model.menuOpen.toggle() }
                    .keyboardShortcut("s", modifiers: [])
                Divider()
                Button("No Sound") { model.selectSilent() }
                    .keyboardShortcut("m", modifiers: [])
            }
            CommandMenu("Offline AI") {
                Button("Load Local GGUF…") { model.loadLocalGGUF() }
            }
        }
    }
}
