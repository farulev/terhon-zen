import Foundation
import TerhonZenCore

final class LlamaRuntime {
    static let shared = LlamaRuntime()
    private var process: Process?
    private var port: Int = 0
    private var loadedModelPath: String?

    var isAvailable: Bool {
        resolvedModelURL() != nil && AssetStore.llamaServerURL() != nil
    }

    func resolvedModelURL() -> URL? {
        if let bundled = AssetStore.bundledModelURL() { return bundled }
        if let custom = UserDefaults.standard.string(forKey: "customGGUFPath") {
            let url = URL(fileURLWithPath: custom)
            if FileManager.default.fileExists(atPath: url.path) { return url }
        }
        return nil
    }

    func answer(query: String, history: [ChatTurn]) async -> String {
        let ru = VipassanaKnowledgeBase.isRussian(query)
        if VipassanaKnowledgeBase.search(query: query, maxResults: 1).isEmpty && VipassanaKnowledgeBase.isSimpleGreeting(query) {
            return VipassanaKnowledgeBase.greetingReply(ru: ru)
        }
        guard let model = resolvedModelURL(), let server = AssetStore.llamaServerURL() else {
            return ChatEngine.fallbackAnswer(query: query)
        }
        do {
            let base = try await ensureStarted(server: server, model: model)
            let prompt = ChatEngine.qwenPrompt(userMessage: query, history: history)
            var request = URLRequest(url: URL(string: "\(base)/completion")!)
            request.httpMethod = "POST"
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            let body: [String: Any] = [
                "prompt": prompt,
                "n_predict": 220,
                "temperature": 0.42,
                "top_p": 0.85,
                "top_k": 32,
                "stop": ["<|im_end|>", "<|im_start|>"]
            ]
            request.httpBody = try JSONSerialization.data(withJSONObject: body)
            let (data, _) = try await URLSession.shared.data(for: request)
            if let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
               let content = json["content"] as? String {
                let cleaned = ChatEngine.cleanResponse(content)
                if cleaned.count >= 12 { return cleaned }
            }
        } catch {
            NSLog("Offline AI fallback: \(error)")
        }
        return ChatEngine.fallbackAnswer(query: query)
    }

    func stop() {
        process?.terminate()
        process = nil
        port = 0
    }

    private func ensureStarted(server: URL, model: URL) async throws -> String {
        if let process, process.isRunning, loadedModelPath == model.path, port > 0 {
            return "http://127.0.0.1:\(port)"
        }
        stop()
        let chosen = try findPort()
        let proc = Process()
        proc.executableURL = server
        #if arch(arm64)
        let gpuLayers = "99"
        #else
        let gpuLayers = "0"
        #endif
        proc.arguments = [
            "-m", model.path,
            "--host", "127.0.0.1",
            "--port", "\(chosen)",
            "--ctx-size", "2048",
            "--threads", "\(max(2, min(6, ProcessInfo.processInfo.processorCount / 2)))",
            "--n-gpu-layers", gpuLayers,
            "--no-webui"
        ]
        proc.standardOutput = FileHandle.nullDevice
        proc.standardError = FileHandle.nullDevice
        try proc.run()
        process = proc
        port = chosen
        loadedModelPath = model.path
        let deadline = Date().addingTimeInterval(35)
        while Date() < deadline {
            if !proc.isRunning { throw NSError(domain: "TerhonZen", code: 2) }
            if await healthy(port: chosen) {
                return "http://127.0.0.1:\(chosen)"
            }
            try await Task.sleep(nanoseconds: 250_000_000)
        }
        stop()
        throw NSError(domain: "TerhonZen", code: 3)
    }

    private func healthy(port: Int) async -> Bool {
        guard let url = URL(string: "http://127.0.0.1:\(port)/health") else { return false }
        do {
            let (_, response) = try await URLSession.shared.data(from: url)
            return (response as? HTTPURLResponse)?.statusCode == 200
        } catch {
            return false
        }
    }

    private func findPort() throws -> Int {
        for port in [18765, 18766, 18767, 0] {
            if port == 0 { return 18768 }
            // Best-effort: llama-server will fail if occupied and we retry higher ports.
            _ = port
        }
        return 18765
    }
}
