import Foundation

public enum SoundCategory: String, CaseIterable, Sendable {
    case VIPASSANA_BREATH
    case BINAURAL
    case SCIENCE_MEDITATION
    case NATURE

    public func label(ru: Bool) -> String {
        switch self {
        case .VIPASSANA_BREATH: return ru ? "Випассана и дыхание" : "Vipassana & Breathing"
        case .BINAURAL: return ru ? "Бинауральные" : "Binaural"
        case .SCIENCE_MEDITATION: return ru ? "Наука и медитация" : "Meditation & Science"
        case .NATURE: return ru ? "Природа" : "Nature"
        }
    }
}

public struct SoundDefinition: Equatable, Sendable {
    public let index: Int
    public let group: String
    public let nameEn: String
    public let nameRu: String
    public let category: SoundCategory
    public let binaural: Bool
    public let requiresHeadphones: Bool
    public let isProOnly: Bool
    public let noteEn: String
    public let noteRu: String
    public let recordedFile: String?
    public let isDsp: Bool
    public let sceneFile: String

    public func name(ru: Bool) -> String { ru ? nameRu : nameEn }
    public func note(ru: Bool) -> String { ru ? noteRu : noteEn }
}

public enum SoundCatalog {
    public static let defaultVolume: Float = 0.85
    public static let defaultSoundIndex = 13
    public static let silentSceneFile = "scene_zen_tea"
    public static let sounds: [SoundDefinition] = generatedSounds
    public static let strip: [Int] = generatedStrip

    public static func sound(at index: Int) -> SoundDefinition {
        sounds[max(0, min(index, sounds.count - 1))]
    }

    public static func indices(for category: SoundCategory) -> [Int] {
        strip.filter { sounds[$0].category == category }
    }

    public static func stripStep(current: Int, forward: Bool, isPro: Bool = true) -> Int {
        let pool = isPro ? strip : strip.filter { !sounds[$0].isProOnly }
        let pos = pool.firstIndex(of: current) ?? 0
        let next = (pos + (forward ? 1 : -1) + pool.count) % pool.count
        return pool[next]
    }

    public static func sceneFile(scapeIndex: Int, silent: Bool) -> String {
        silent ? silentSceneFile : sound(at: scapeIndex).sceneFile
    }
}
