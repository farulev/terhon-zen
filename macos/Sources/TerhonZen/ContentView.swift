import AppKit
import SwiftUI
import TerhonZenCore

struct ContentView: View {
    @EnvironmentObject var model: AppModel
    @State private var dragStart: CGPoint?
    @FocusState private var chatFocused: Bool

    private let gold = Color(red: 0.965, green: 0.600, blue: 0.082)

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            backdrop
            vignette
            VStack(spacing: 0) {
                topBar
                Spacer(minLength: 0)
                centerStage
                Spacer(minLength: 0)
                if !model.immersive {
                    chatComposer
                }
            }
            if model.menuOpen {
                soundsMenu
            }
        }
        .background(WindowConfigurator())
        .onAppear {
            NSEvent.addLocalMonitorForEvents(matching: .keyDown) { event in
                handleKey(event) ? nil : event
            }
        }
        .gesture(dragGesture)
    }

    private var backdrop: some View {
        GeometryReader { geo in
            ZStack {
                if model.sceneOn, let image = model.backdrop {
                    Image(nsImage: image)
                        .resizable()
                        .scaledToFill()
                        .frame(width: geo.size.width, height: geo.size.height)
                        .clipped()
                        .transition(.opacity)
                }
                LinearGradient(
                    stops: [
                        .init(color: Color.black.opacity(0.78), location: 0.0),
                        .init(color: Color.black.opacity(0.19), location: 0.24),
                        .init(color: Color.black.opacity(0.13), location: 0.55),
                        .init(color: Color.black.opacity(0.80), location: 0.86),
                        .init(color: Color.black, location: 1.0)
                    ],
                    startPoint: .top,
                    endPoint: .bottom
                )
            }
            .animation(.easeInOut(duration: 0.85), value: model.sceneIndex)
            .animation(.easeInOut(duration: 0.65), value: model.sceneOn)
        }
        .ignoresSafeArea()
    }

    private var vignette: some View {
        RadialGradient(
            colors: [Color.clear, Color.black.opacity(0.24), Color.black.opacity(0.72)],
            center: .center,
            startRadius: 80,
            endRadius: 620
        )
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }

    private var topBar: some View {
        HStack {
            if !model.messages.isEmpty {
                Button(model.ru ? "← Медитация" : "← Meditate") { model.clearChat() }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(.ultraThinMaterial, in: Capsule())
            } else if model.timerMinutes > 0 && model.timerRemaining > 0 {
                Text(String(format: "%02d:%02d", model.timerRemaining / 60, model.timerRemaining % 60))
                    .foregroundStyle(gold)
                    .font(.system(size: 13, weight: .medium))
            }
            Spacer()
            if model.headphonesHint {
                Text(model.ru ? "Наденьте наушники" : "Headphones recommended")
                    .font(.system(size: 12.5, weight: .medium))
                    .padding(.horizontal, 14)
                    .padding(.vertical, 6)
                    .background(Color.black.opacity(0.6), in: Capsule())
            }
            Spacer()
            if let toast = model.toast {
                Text(toast)
                    .font(.system(size: 12.5))
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Color.black.opacity(0.55), in: Capsule())
            }
        }
        .padding(.horizontal, 18)
        .padding(.top, 10)
        .frame(height: 48)
        .opacity(model.immersive ? 0 : 1)
    }

    private var centerStage: some View {
        VStack(spacing: 12) {
            if model.messages.isEmpty {
                Button(action: { model.togglePlayback() }) {
                    TerhonLogoView(
                        playing: model.playing,
                        breath: model.breathLevel,
                        timerProgress: model.timerMinutes > 0 ? Double(model.timerRemaining) / Double(max(1, model.timerMinutes * 60)) : nil
                    )
                }
                .buttonStyle(.plain)
                if !model.breathLabel.isEmpty {
                    Text(model.breathLabel)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(.white.opacity(0.9))
                } else if !model.immersive {
                    Text(model.soundTitle)
                        .font(.system(size: 13))
                        .foregroundStyle(.white.opacity(0.72))
                }
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 10) {
                        ForEach(model.messages) { msg in
                            HStack {
                                if msg.user { Spacer() }
                                Text(msg.text)
                                    .padding(12)
                                    .background(msg.user ? gold.opacity(0.24) : Color.white.opacity(0.08), in: RoundedRectangle(cornerRadius: 16))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 16)
                                            .stroke(msg.user ? gold.opacity(0.55) : Color.white.opacity(0.14), lineWidth: 0.8)
                                    )
                                if !msg.user { Spacer() }
                            }
                        }
                        if model.thinking {
                            Text(model.ru ? "Офлайн ИИ отвечает…" : "Offline AI is answering…")
                                .foregroundStyle(.white.opacity(0.6))
                                .font(.system(size: 12))
                        }
                    }
                    .padding(.horizontal, 28)
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .contentShape(Rectangle())
        .onTapGesture {
            if model.messages.isEmpty && !model.menuOpen {
                model.immersive.toggle()
            }
        }
    }

    private var chatComposer: some View {
        HStack(spacing: 8) {
            Button("+") { model.menuOpen.toggle() }
                .buttonStyle(.plain)
                .font(.system(size: 22, weight: .light))
                .frame(width: 36, height: 36)
            TextField(model.ru ? "Спроси о медитации" : "Ask anything", text: $model.input, axis: .vertical)
                .textFieldStyle(.plain)
                .focused($chatFocused)
                .lineLimit(1...4)
                .onSubmit { model.sendChat() }
            Button(action: { model.sendChat() }) {
                Text("↑")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(model.input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? Color.white : Color.black)
                    .frame(width: 36, height: 36)
                    .background(model.input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? Color.white.opacity(0.14) : gold, in: Circle())
            }
            .buttonStyle(.plain)
            .disabled(model.input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || model.thinking)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 6)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 28))
        .overlay(RoundedRectangle(cornerRadius: 28).stroke(Color.white.opacity(0.22), lineWidth: 0.8))
        .padding(.horizontal, 16)
        .padding(.bottom, 14)
    }

    private var soundsMenu: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.48)
                .ignoresSafeArea()
                .onTapGesture { model.menuOpen = false }
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Text(model.ru ? "Звуки и сцены" : "Sounds & scenes")
                        .font(.system(size: 16, weight: .semibold))
                    Spacer()
                    Button(model.ru ? "Закрыть" : "Close") { model.menuOpen = false }
                        .buttonStyle(.plain)
                        .foregroundStyle(gold)
                }
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack {
                        categoryChip(nil, title: model.ru ? "Без звука" : "No Sound")
                        ForEach(SoundCategory.allCases, id: \.self) { cat in
                            categoryChip(cat, title: cat.label(ru: model.ru))
                        }
                    }
                }
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 6) {
                        if model.selectedCategory == nil {
                            soundRow(title: model.ru ? "Без звука" : "No Sound", subtitle: model.ru ? "Тихая медитация" : "Silent meditation", selected: model.silent) {
                                model.selectSilent()
                            }
                        } else if let cat = model.selectedCategory {
                            ForEach(SoundCatalog.indices(for: cat), id: \.self) { idx in
                                let sound = SoundCatalog.sound(at: idx)
                                soundRow(
                                    title: sound.name(ru: model.ru),
                                    subtitle: sound.note(ru: model.ru),
                                    selected: !model.silent && model.sceneIndex == idx
                                ) {
                                    model.selectSound(idx)
                                }
                            }
                        }
                    }
                }
                timerRow
                HStack {
                    Button(model.ru ? "Загрузить GGUF…" : "Load GGUF…") { model.loadLocalGGUF() }
                        .buttonStyle(.plain)
                        .foregroundStyle(.white.opacity(0.7))
                    Spacer()
                    Text(model.ru ? "Офлайн ИИ отвечает на вопросы о медитации и випассане" : "Offline AI answers questions about meditation and Vipassana")
                        .font(.system(size: 11))
                        .foregroundStyle(.white.opacity(0.45))
                }
            }
            .padding(22)
            .frame(maxWidth: 720)
            .frame(maxHeight: 520)
            .background(Color(red: 0.04, green: 0.04, blue: 0.05).opacity(0.94), in: RoundedRectangle(cornerRadius: 28))
            .padding(.bottom, 18)
        }
    }

    private var timerRow: some View {
        HStack {
            Text(model.ru ? "Таймер" : "Timer")
            ForEach([0, 5, 10, 15, 30, 60], id: \.self) { mins in
                Button(mins == 0 ? "∞" : "\(mins)") { model.applyTimer(mins) }
                    .buttonStyle(.plain)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(model.timerMinutes == mins ? gold.opacity(0.3) : Color.white.opacity(0.08), in: Capsule())
            }
            Toggle(model.ru ? "Колокол" : "Bell", isOn: $model.bellEnabled)
                .toggleStyle(.switch)
        }
        .font(.system(size: 12))
    }

    private func categoryChip(_ category: SoundCategory?, title: String) -> some View {
        Button(title) { model.selectedCategory = category }
            .buttonStyle(.plain)
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background((model.selectedCategory == category) ? gold.opacity(0.28) : Color.white.opacity(0.08), in: Capsule())
    }

    private func soundRow(title: String, subtitle: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(title).foregroundStyle(.white)
                    Text(subtitle).font(.system(size: 11)).foregroundStyle(.white.opacity(0.55))
                }
                Spacer()
                if selected { Circle().fill(gold).frame(width: 8, height: 8) }
            }
            .padding(10)
            .background(selected ? Color.white.opacity(0.08) : Color.clear, in: RoundedRectangle(cornerRadius: 12))
        }
        .buttonStyle(.plain)
    }

    private var dragGesture: some Gesture {
        DragGesture(minimumDistance: 24)
            .onEnded { value in
                guard model.messages.isEmpty && !model.menuOpen else { return }
                let dx = value.translation.width
                let dy = value.translation.height
                if abs(dx) > 64 && abs(dx) > abs(dy) * 1.35 {
                    model.stepSound(forward: dx < 0)
                } else if dy < -80 && abs(dy) > abs(dx) * 1.4 {
                    if !model.sceneOn {
                        model.sceneOn = true
                        model.persist()
                    } else {
                        model.immersive = false
                        model.menuOpen = true
                    }
                } else if dy > 80 && abs(dy) > abs(dx) * 1.4 {
                    model.sceneOn = false
                    model.persist()
                }
            }
    }

    private func handleKey(_ event: NSEvent) -> Bool {
        if chatFocused {
            if event.keyCode == 53 { // Esc
                chatFocused = false
                if model.menuOpen { model.menuOpen = false }
                return true
            }
            return false
        }
        switch event.keyCode {
        case 49: // Space
            model.togglePlayback(); return true
        case 124: // Right
            model.stepSound(forward: true); return true
        case 123: // Left
            model.stepSound(forward: false); return true
        case 1: // S
            model.menuOpen.toggle(); return true
        case 53: // Esc
            if model.menuOpen { model.menuOpen = false; return true }
            if !model.messages.isEmpty { model.clearChat(); return true }
            if model.immersive { model.immersive = false; return true }
            return false
        case 46: // M
            if model.playing { model.togglePlayback() } else { model.selectSilent() }
            return true
        default:
            return false
        }
    }
}

struct WindowConfigurator: NSViewRepresentable {
    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        DispatchQueue.main.async {
            if let window = view.window {
                window.title = "Terhon Zen"
                window.titlebarAppearsTransparent = true
                window.isMovableByWindowBackground = true
                window.backgroundColor = .black
                window.isOpaque = true
                window.minSize = NSSize(width: 760, height: 540)
                window.setContentSize(NSSize(width: 1180, height: 760))
                window.appearance = NSAppearance(named: .darkAqua)
            }
        }
        return view
    }

    func updateNSView(_ nsView: NSView, context: Context) {}
}
