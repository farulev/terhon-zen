import AppKit
import Combine
import Foundation
import SwiftUI
import TerhonZenCore

struct ChatMessage: Identifiable, Equatable {
    let id = UUID()
    let user: Bool
    let text: String
}

@MainActor
final class AppModel: ObservableObject {
    @Published var sceneIndex: Int
    @Published var silent = false
    @Published var playing = false
    @Published var sceneOn = true
    @Published var menuOpen = false
    @Published var immersive = false
    @Published var ru: Bool
    @Published var messages: [ChatMessage] = []
    @Published var input = ""
    @Published var thinking = false
    @Published var toast: String?
    @Published var headphonesHint = false
    @Published var breathLabel = ""
    @Published var breathLevel: Float = 0.15
    @Published var timerMinutes = 0
    @Published var timerRemaining = 0
    @Published var bellEnabled = true
    @Published var selectedCategory: SoundCategory? = .BINAURAL
    @Published var backdrop: NSImage?
    @Published var pulse = false

    private var toastTask: Task<Void, Never>?
    private var hintTask: Task<Void, Never>?
    private var timerTask: Task<Void, Never>?
    private var breathTask: Task<Void, Never>?

    init() {
        let defaults = UserDefaults.standard
        sceneIndex = defaults.object(forKey: "sound_v3") as? Int ?? SoundCatalog.defaultSoundIndex
        silent = defaults.bool(forKey: "silent_mode_v5")
        sceneOn = defaults.object(forKey: "scene") as? Bool ?? true
        ru = Locale.preferredLanguages.first?.lowercased().hasPrefix("ru") == true
        refreshBackdrop()
        startBreathPump()
    }

    var currentSound: SoundDefinition { SoundCatalog.sound(at: sceneIndex) }

    var soundTitle: String {
        if silent { return ru ? "Без звука" : "No Sound" }
        return currentSound.name(ru: ru)
    }

    func persist() {
        let d = UserDefaults.standard
        d.set(sceneIndex, forKey: "sound_v3")
        d.set(silent, forKey: "silent_mode_v5")
        d.set(sceneOn, forKey: "scene")
    }

    func refreshBackdrop() {
        let name = SoundCatalog.sceneFile(scapeIndex: sceneIndex, silent: silent)
        backdrop = AssetStore.loadImage(name)
    }

    func togglePlayback() {
        if silent {
            silent = false
        }
        playing.toggle()
        pulse.toggle()
        if playing {
            TerhonAudioEngine.shared.play(sceneIndex: sceneIndex)
            showToast(soundTitle)
        } else {
            TerhonAudioEngine.shared.stop()
            showToast(ru ? "Звук выключен" : "Sound off")
        }
        persist()
        updateHeadphonesHint()
    }

    func stepSound(forward: Bool) {
        silent = false
        sceneIndex = SoundCatalog.stripStep(current: sceneIndex, forward: forward, isPro: true)
        refreshBackdrop()
        persist()
        if playing {
            TerhonAudioEngine.shared.play(sceneIndex: sceneIndex, fadeInMs: CrossfadeMath.crossfadeInMs)
        }
        showToast(soundTitle)
        updateHeadphonesHint()
    }

    func selectSound(_ index: Int) {
        silent = false
        sceneIndex = index
        refreshBackdrop()
        persist()
        playing = true
        TerhonAudioEngine.shared.play(sceneIndex: sceneIndex)
        menuOpen = false
        showToast(soundTitle)
        updateHeadphonesHint()
    }

    func selectSilent() {
        silent = true
        playing = false
        TerhonAudioEngine.shared.stop()
        refreshBackdrop()
        persist()
        menuOpen = false
        showToast(ru ? "Без звука" : "No Sound")
    }

    func applyTimer(_ minutes: Int) {
        timerMinutes = minutes
        timerRemaining = minutes * 60
        timerTask?.cancel()
        if minutes > 0 && bellEnabled {
            TerhonAudioEngine.shared.playBell()
        }
        guard minutes > 0 else { return }
        timerTask = Task { [weak self] in
            while let self, self.timerRemaining > 0, !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 1_000_000_000)
                if Task.isCancelled { return }
                self.timerRemaining -= 1
                if self.timerRemaining == 0 {
                    self.playing = false
                    TerhonAudioEngine.shared.stop()
                    if self.bellEnabled { TerhonAudioEngine.shared.playBell() }
                    self.timerMinutes = 0
                }
            }
        }
    }

    func sendChat() {
        let text = input.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, !thinking else { return }
        input = ""
        messages.append(ChatMessage(user: true, text: text))
        thinking = true
        let history = messages.map { ChatTurn(user: $0.user, text: $0.text) }
        Task {
            let reply = await LlamaRuntime.shared.answer(query: text, history: history)
            await MainActor.run {
                self.messages.append(ChatMessage(user: false, text: reply))
                self.thinking = false
            }
        }
    }

    func clearChat() {
        messages = []
        thinking = false
    }

    func closeMenus() {
        menuOpen = false
        if !messages.isEmpty {
            // keep chat; Esc first closes menus
        }
    }

    func showToast(_ text: String) {
        toast = text
        toastTask?.cancel()
        toastTask = Task {
            try? await Task.sleep(nanoseconds: 1_800_000_000)
            if !Task.isCancelled { toast = nil }
        }
    }

    func updateHeadphonesHint() {
        hintTask?.cancel()
        guard !silent && currentSound.requiresHeadphones else {
            headphonesHint = false
            return
        }
        headphonesHint = true
        hintTask = Task {
            try? await Task.sleep(nanoseconds: 3_500_000_000)
            if !Task.isCancelled { headphonesHint = false }
        }
    }

    func loadLocalGGUF() {
        let panel = NSOpenPanel()
        panel.allowedFileTypes = ["gguf"]
        panel.allowsMultipleSelection = false
        panel.canChooseDirectories = false
        panel.message = ru
            ? "Выберите локальный GGUF файл для офлайн ИИ"
            : "Choose a local GGUF file for the offline AI"
        if panel.runModal() == .OK, let url = panel.url {
            UserDefaults.standard.set(url.path, forKey: "customGGUFPath")
            showToast(ru ? "Локальная модель загружена" : "Local model loaded")
        }
    }

    private func startBreathPump() {
        breathTask = Task { [weak self] in
            while let self, !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 50_000_000)
                let engine = TerhonAudioEngine.shared
                if self.playing, ScienceDSPMode.fromScape(self.sceneIndex)?.isBreathPacer == true {
                    self.breathLevel = engine.breathLevel
                    self.breathLabel = self.ru ? engine.breathLabelRu : engine.breathLabelEn
                } else if self.playing {
                    self.breathLevel = 0.55 + 0.45 * Float((sin(Date().timeIntervalSince1970 * 1.5) + 1) / 2)
                    self.breathLabel = ""
                } else {
                    self.breathLevel = 0.15
                    self.breathLabel = ""
                }
            }
        }
    }
}
