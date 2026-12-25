import Foundation

public struct KbEntry: Equatable, Sendable {
    public let id: String
    public let tradition: String
    public let titleEn: String
    public let titleRu: String
    public let tags: [String]
    public let ru: String
    public let en: String
}

public enum VipassanaKnowledgeBase {
    public static let version = "1.0.19"
    public static let entries: [KbEntry] = generatedEntries

    private static let stopWords: Set<String> = [
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "how", "what", "why", "can", "you",
        "hello", "hey", "doing", "today", "good", "thanks", "thank",
        "привет", "приве", "здравствуй", "здрав", "здравствуйте", "как", "дела", "что", "это", "для", "или", "при", "про", "мне", "меня", "тебя", "хорошо", "спасибо"
    ]

    private static let indexed: (
        docTermFreqs: [[String: Int]],
        docLengths: [Int],
        avgDocLen: Double,
        idf: [String: Double]
    ) = buildIndex()

    public static func search(
        query: String,
        maxResults: Int = 2,
        relevanceThreshold: Double = 2.2
    ) -> [KbEntry] {
        if query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || maxResults <= 0 {
            return []
        }
        let qLower = stripGreetingPhrases(query.lowercased())
        if qLower.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return [] }
        let qTokens = Array(Set(tokenize(qLower)))
        let k1 = 1.5
        let b = 0.75
        var scored: [(KbEntry, Double)] = []

        for i in entries.indices {
            let entry = entries[i]
            var score = 0.0
            for tag in entry.tags {
                if tag.count >= 3 && qLower.contains(tag) {
                    score += tag.contains(" ") ? 6.0 : 3.5
                }
            }
            let tfMap = indexed.docTermFreqs[i]
            let dl = Double(indexed.docLengths[i])
            for tok in qTokens {
                guard let tf = tfMap[tok] else { continue }
                let idfVal = indexed.idf[tok] ?? 0.5
                let num = Double(tf) * (k1 + 1.0)
                let den = Double(tf) + k1 * (1.0 - b + b * (dl / indexed.avgDocLen))
                score += idfVal * (num / den)
            }
            if score >= relevanceThreshold {
                scored.append((entry, score))
            }
        }

        return scored.sorted { $0.1 > $1.1 }.prefix(maxResults).map(\.0)
    }

    public static func isSimpleGreeting(_ query: String) -> Bool {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if q.isEmpty || q.count > 48 { return false }
        let hasGreetingCue =
            q.contains("привет") || q.contains("здравств") || q.contains("как дела") ||
            q.contains("доброе утро") || q.contains("добрый день") || q.contains("добрый вечер") ||
            q == "hi" || q.hasPrefix("hi ") || q.hasPrefix("hi,") || q.hasPrefix("hi!") ||
            q == "hello" || q.hasPrefix("hello ") || q.hasPrefix("hello,") || q.hasPrefix("hello!") ||
            q == "hey" || q.hasPrefix("hey ") || q.hasPrefix("hey,") || q.hasPrefix("hey!") ||
            q.contains("how are you") || q.contains("good morning") || q.contains("good evening") ||
            q.contains("안녕") || q.contains("你好")
        if !hasGreetingCue { return false }
        return search(query: query, maxResults: 1).isEmpty
    }

    public static func greetingReply(ru: Bool) -> String {
        if ru {
            return "Привет! Всё отлично, спасибо. Чем могу помочь с медитацией, дыханием, випассаной, буддизмом или выбором звука?"
        }
        return "Hi! I'm doing well, thank you. How can I help you with meditation, breathing, Vipassana, Buddhism, or picking a soundscape?"
    }

    public static func buildSystemPrompt(ru: Bool, kbHits: [KbEntry], companionMode: String = "brain") -> String {
        let modeHint: String
        switch companionMode {
        case "organism":
            modeHint = ru
                ? "Фокус на телесных ощущениях, естественном дыхании и спокойном присутствии."
                : "Focus on somatic presence, natural breath, and calm awareness."
        case "swarm":
            modeHint = ru
                ? "Давай ясный взгляд: практика випассаны, буддийские основы, нейронаука и бережный совет."
                : "Offer a clear perspective: Vipassana practice, Buddhist foundations, neuroscience, and gentle advice."
        default:
            modeHint = ru ? "Отвечай спокойно, точно и по делу." : "Reply calmly, accurately, and concisely."
        }

        var prompt = ""
        if ru {
            prompt += "Ты — Terhon Zen, встроенный офлайн ИИ для ответов на вопросы о медитации, випассане и буддизме. "
            prompt += modeHint
            prompt += " Отвечай на естественном, грамотном русском языке без калек и грамматических ошибок (используй нейтральный или мужской род, никогда не пиши «Мне очень рада»). "
            prompt += "На простые приветствия отвечай тепло и кратко (1-2 предложения), никогда не придумывай темы, о которых пользователь не спрашивал. "
            prompt += "На вопросы по практике и буддизму отвечай коротко (3-5 предложений), строго опираясь на справочник ниже и не смешивая традиции (Тхеравада, Махаяна, Дзен/Чань/Сон, Ваджраяна). Всегда завершай последнюю фразу."
        } else {
            prompt += "You are Terhon Zen, a built-in offline AI for answering questions about meditation, Vipassana, and Buddhism. "
            prompt += modeHint
            prompt += " For simple greetings, reply warmly in 1-2 sentences and never invent topics the user did not ask about. "
            prompt += "For practice and Buddhism questions, reply concisely in 3-5 sentences, grounded strictly in the reference below without mixing traditions (Theravada, Mahayana, Zen/Chan/Seon, Vajrayana). Always finish your final sentence."
        }
        if !kbHits.isEmpty {
            prompt += "\n\nReference:\n"
            for hit in kbHits {
                let title = ru ? hit.titleRu : hit.titleEn
                let body = ru ? hit.ru : hit.en
                prompt += "- [\(hit.tradition)] \(title): \(body)\n"
            }
        }
        return prompt
    }

    public static func directKbReply(query: String, ru: Bool, hits: [KbEntry]) -> String {
        if !hits.isEmpty {
            return hits.prefix(2).map { entry in
                let title = ru ? entry.titleRu : entry.titleEn
                let text = ru ? entry.ru : entry.en
                return "\(title)\n\(text)"
            }.joined(separator: "\n\n")
        }
        if isSimpleGreeting(query) {
            return greetingReply(ru: ru)
        }
        if ru {
            return """
            Сядьте удобно с прямой, но расслабленной спиной и закройте глаза.

            1. Сделайте 3 спокойных естественных выдоха, отпуская напряжение в плечах и челюсти.
            2. Переведите внимание к входу в ноздри и области над верхней губой (Анапана) — просто наблюдайте естественное дыхание.
            3. Когда появляются мысли или ощущения, замечайте их с уравновешенностью (Упеккха) и мягко возвращайтесь к дыханию.

            Вы можете спросить про Анапану, сканирование тела, Четыре благородные истины, Дзен, Ваджраяну, Метту, дыхание 4-7-8, позу или звуки Terhon Zen.
            """
        }
        return """
        Sit comfortably with a straight yet relaxed spine and gently close your eyes.

        1. Take 3 natural exhalations, softening your shoulders and jaw.
        2. Rest your attention at the entrance of the nostrils and upper lip (Anapana), observing the breath exactly as it is.
        3. Whenever thoughts or sensations arise, notice their impermanence (Anicca) with equanimity (Upekkha) and return calmly to the breath.

        You can ask about Anapana, Vipassana body scanning, the Four Noble Truths, Zen, Vajrayana, Metta, 4-7-8 breathing, posture, or Terhon Zen soundscapes.
        """
    }

    public static func isRussian(_ text: String) -> Bool {
        text.unicodeScalars.contains { (0x0400...0x04FF).contains($0.value) }
    }

    static func tokenize(_ text: String) -> [String] {
        var result: [String] = []
        var current = ""
        func flush() {
            if current.isEmpty { return }
            let word = current
            current = ""
            if word.count < 3 || stopWords.contains(word) { return }
            result.append(word)
            if word.count >= 6 {
                let stem = String(word.prefix(5))
                if !stopWords.contains(stem) {
                    result.append(stem)
                }
            }
        }
        for ch in text {
            if ch.isLetter || ch.isNumber || ch == "-" {
                current.append(contentsOf: String(ch).lowercased())
            } else {
                flush()
            }
        }
        flush()
        return result
    }

    private static func stripGreetingPhrases(_ qLower: String) -> String {
        qLower
            .replacingOccurrences(of: "добрый день", with: " ")
            .replacingOccurrences(of: "доброе утро", with: " ")
            .replacingOccurrences(of: "добрый вечер", with: " ")
            .replacingOccurrences(of: "good morning", with: " ")
            .replacingOccurrences(of: "good afternoon", with: " ")
            .replacingOccurrences(of: "good evening", with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func buildIndex() -> ([[String: Int]], [Int], Double, [String: Double]) {
        let n = entries.count
        var docTermFreqs: [[String: Int]] = Array(repeating: [:], count: n)
        var docLengths = Array(repeating: 0, count: n)
        var df: [String: Int] = [:]
        var totalLen = 0
        for i in 0..<n {
            let e = entries[i]
            let combined = [e.titleRu, e.titleEn, e.tradition, e.tags.joined(separator: " "), e.ru, e.en].joined(separator: " ")
            let tokens = tokenize(combined)
            var tf: [String: Int] = [:]
            for tok in tokens { tf[tok, default: 0] += 1 }
            docTermFreqs[i] = tf
            docLengths[i] = tokens.count
            totalLen += tokens.count
            for term in tf.keys { df[term, default: 0] += 1 }
        }
        let avg = n > 0 ? Double(totalLen) / Double(n) : 1.0
        var idf: [String: Double] = [:]
        let nd = Double(n)
        for (term, docFreq) in df {
            idf[term] = log(1.0 + (nd - Double(docFreq) + 0.5) / (Double(docFreq) + 0.5))
        }
        return (docTermFreqs, docLengths, avg, idf)
    }
}
