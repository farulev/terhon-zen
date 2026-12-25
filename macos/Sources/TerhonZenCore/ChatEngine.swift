import Foundation

public struct ChatTurn: Equatable, Sendable {
    public var user: Bool
    public var text: String
    public init(user: Bool, text: String) {
        self.user = user
        self.text = text
    }
}

public enum ChatEngine {
    public static func fallbackAnswer(query: String) -> String {
        let ru = VipassanaKnowledgeBase.isRussian(query)
        let hits = VipassanaKnowledgeBase.search(query: query, maxResults: 2)
        if hits.isEmpty && VipassanaKnowledgeBase.isSimpleGreeting(query) {
            return VipassanaKnowledgeBase.greetingReply(ru: ru)
        }
        return VipassanaKnowledgeBase.directKbReply(query: query, ru: ru, hits: hits)
    }

    public static func qwenPrompt(userMessage: String, history: [ChatTurn], companionMode: String = "brain") -> String {
        let ru = VipassanaKnowledgeBase.isRussian(userMessage)
        let hits = VipassanaKnowledgeBase.search(query: userMessage, maxResults: 2)
        let sys = VipassanaKnowledgeBase.buildSystemPrompt(ru: ru, kbHits: hits, companionMode: companionMode)
        var prompt = "<|im_start|>system\n\(sys)<|im_end|>\n"
        for turn in history.suffix(6) {
            let role = turn.user ? "user" : "assistant"
            prompt += "<|im_start|>\(role)\n\(String(turn.text.prefix(240)))<|im_end|>\n"
        }
        prompt += "<|im_start|>user\n\(String(userMessage.prefix(500)))<|im_end|>\n"
        prompt += "<|im_start|>assistant\n"
        return prompt
    }

    public static func cleanResponse(_ raw: String) -> String {
        var s = raw
            .replacingOccurrences(of: "<|im_end|>", with: "")
            .replacingOccurrences(of: "<|im_start|>", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if let range = s.range(of: "assistant\n") {
            s = String(s[range.upperBound...]).trimmingCharacters(in: .whitespacesAndNewlines)
        }
        return s
    }
}
