import XCTest
@testable import TerhonZenCore

final class CoreTests: XCTestCase {
    func testCatalogHas95SoundsAndUniquePhotos() {
        XCTAssertEqual(SoundCatalog.sounds.count, 95)
        XCTAssertEqual(SoundCatalog.sounds.filter { !$0.isProOnly }.count, 81)
        XCTAssertEqual(SoundCatalog.sounds.filter(\.isProOnly).count, 14)
        XCTAssertEqual(SoundCatalog.sounds.filter(\.isDsp).count, 33)
        XCTAssertEqual(SoundCatalog.sounds.filter { $0.recordedFile != nil }.count, 62)
        XCTAssertEqual(ScienceDSPMode.allCases.count, 33)
        XCTAssertEqual(SoundCatalog.defaultVolume, 0.85, accuracy: 0.0001)
        XCTAssertGreaterThanOrEqual(SoundCatalog.defaultVolume, 0.80)
        XCTAssertLessThanOrEqual(SoundCatalog.defaultVolume, 0.90)

        for i in 0..<35 { XCTAssertFalse(SoundCatalog.sounds[i].isProOnly) }
        for i in 50..<95 { XCTAssertFalse(SoundCatalog.sounds[i].isProOnly) }
        for i in 36..<50 { XCTAssertTrue(SoundCatalog.sounds[i].isProOnly) }

        let photos = SoundCatalog.sounds.map(\.sceneFile) + [SoundCatalog.silentSceneFile]
        XCTAssertEqual(photos.count, 96)
        XCTAssertEqual(Set(photos).count, 96)

        for sound in SoundCatalog.sounds {
            XCTAssertEqual(sound.isDsp, sound.recordedFile == nil)
            XCTAssertFalse(sound.nameEn.isEmpty)
            XCTAssertFalse(sound.nameRu.isEmpty)
        }
        XCTAssertEqual(Set(SoundCatalog.strip), Set(0..<95))
    }

    func testBinauralHeadphonesFlags() {
        let expected: Set<String> = [
            "Theta 6 Hz", "Alpha 10 Hz", "Gamma 40 Hz", "Delta 2 Hz", "Schumann 7.83 Hz",
            "SMR 14 Hz Focus", "Deep Theta 4.5 Hz", "Epsilon 0.5 Hz", "40 Hz + Pink Mask"
        ]
        for sound in SoundCatalog.sounds {
            if expected.contains(sound.nameEn) {
                XCTAssertTrue(sound.requiresHeadphones, sound.nameEn)
            } else {
                XCTAssertFalse(sound.requiresHeadphones, sound.nameEn)
            }
        }
    }

    func testSceneCatalogMatchesAndroidAssets() throws {
        let repo = try repoRoot()
        let rawDir = repo.appendingPathComponent("app/src/main/res/raw")
        let photoDir = repo.appendingPathComponent("app/src/main/res/drawable-nodpi")
        for sound in SoundCatalog.sounds {
            let photo = photoDir.appendingPathComponent("\(sound.sceneFile).webp")
            XCTAssertTrue(FileManager.default.fileExists(atPath: photo.path), "missing photo \(sound.sceneFile)")
            if let recorded = sound.recordedFile {
                let ogg = rawDir.appendingPathComponent("\(recorded).ogg")
                XCTAssertTrue(FileManager.default.fileExists(atPath: ogg.path), "missing loop \(recorded)")
            } else {
                XCTAssertNotNil(ScienceDSPMode.fromScape(sound.index), "DSP mode missing for \(sound.index)")
            }
        }
        let silent = photoDir.appendingPathComponent("\(SoundCatalog.silentSceneFile).webp")
        XCTAssertTrue(FileManager.default.fileExists(atPath: silent.path))
        XCTAssertTrue(FileManager.default.fileExists(atPath: rawDir.appendingPathComponent("ambient_bell.ogg").path))
    }

    func testEqualPowerCrossfadeMath() {
        for step in 0...100 {
            let p = Float(step) / 100
            let (outG, inG) = CrossfadeMath.equalPowerGains(progress: p)
            XCTAssertGreaterThanOrEqual(outG, 0)
            XCTAssertLessThanOrEqual(outG, 1)
            XCTAssertGreaterThanOrEqual(inG, 0)
            XCTAssertLessThanOrEqual(inG, 1)
            XCTAssertEqual(outG * outG + inG * inG, 1.0, accuracy: 1e-4)
        }
        let (out0, in0) = CrossfadeMath.equalPowerGains(progress: 0)
        XCTAssertEqual(out0, 1, accuracy: 1e-5)
        XCTAssertEqual(in0, 0, accuracy: 1e-5)
        let half = Float(2.0.squareRoot() / 2.0)
        let (outMid, inMid) = CrossfadeMath.equalPowerGains(progress: 0.5)
        XCTAssertEqual(outMid, half, accuracy: 1e-4)
        XCTAssertEqual(inMid, half, accuracy: 1e-4)
        let (outNeg, inNeg) = CrossfadeMath.equalPowerGains(progress: -0.5)
        XCTAssertEqual(outNeg, 1, accuracy: 1e-5)
        XCTAssertEqual(inNeg, 0, accuracy: 1e-5)
        XCTAssertEqual(CrossfadeMath.computeLoopCrossfadeMs(durationMs: 0), 0)
        XCTAssertEqual(CrossfadeMath.computeLoopCrossfadeMs(durationMs: 400), 0)
        XCTAssertEqual(CrossfadeMath.computeLoopCrossfadeMs(durationMs: 9000), 2250)
        XCTAssertEqual(CrossfadeMath.computeLoopCrossfadeMs(durationMs: 25750), 3500)
        XCTAssertEqual(CrossfadeMath.computeLoopCrossfadeMs(durationMs: 60000), 3500)
    }

    func testBinauralDSPGeneration() {
        let theta = ScienceDSPVoice(mode: .theta6Hz, seed: 1)
        let rendered = theta.render(frames: 44100)
        XCTAssertEqual(rendered.left.count, 44100)
        let leftEnergy = rendered.left.reduce(0) { $0 + abs($1) }
        let rightEnergy = rendered.right.reduce(0) { $0 + abs($1) }
        XCTAssertGreaterThan(leftEnergy, 100)
        XCTAssertGreaterThan(rightEnergy, 100)
        var diff: Float = 0
        for i in 0..<rendered.left.count {
            diff += abs(rendered.left[i] - rendered.right[i])
        }
        XCTAssertGreaterThan(diff, 50, "binaural carriers must differ between ears")

        let alpha = ScienceDSPVoice(mode: .alpha10Iso, seed: 2).render(frames: 2048)
        var isoDiff: Float = 0
        for i in 0..<alpha.left.count { isoDiff += abs(alpha.left[i] - alpha.right[i]) }
        XCTAssertEqual(isoDiff, 0, accuracy: 0.0001)

        for mode in ScienceDSPMode.allCases {
            let sample = ScienceDSPVoice(mode: mode, seed: 7).render(frames: 512)
            XCTAssertEqual(sample.left.count, 512)
            XCTAssertTrue(sample.left.allSatisfy { $0.isFinite })
            XCTAssertTrue(sample.right.allSatisfy { $0.isFinite })
        }
    }

    func testKnowledgeBaseLoads24Topics() {
        XCTAssertEqual(VipassanaKnowledgeBase.entries.count, 24)
        XCTAssertEqual(Set(VipassanaKnowledgeBase.entries.map(\.id)).count, 24)
        for entry in VipassanaKnowledgeBase.entries {
            XCTAssertFalse(entry.id.isEmpty)
            XCTAssertFalse(entry.tradition.isEmpty)
            XCTAssertFalse(entry.titleRu.isEmpty)
            XCTAssertFalse(entry.titleEn.isEmpty)
            XCTAssertGreaterThanOrEqual(entry.ru.count, 80)
            XCTAssertGreaterThanOrEqual(entry.en.count, 80)
            XCTAssertFalse(entry.tags.isEmpty)
        }
    }

    func testBM25RetrievesExpectedTopics() {
        let cases: [(String, String)] = [
            ("Как делать сканирование тела в випассане?", "vipassana_body_scan"),
            ("Как начать практику анапаны и наблюдения дыхания у ноздрей?", "anapana"),
            ("Что такое Четыре благородные истины в буддизме?", "four_noble_truths"),
            ("Расскажи про Дзен, дзадзэн и коаны", "zen_chan_seon"),
            ("Что такое Ваджраяна и тибетский буддизм?", "vajrayana_tibetan"),
            ("Как практиковать метта-бхавану и любящую доброту?", "brahma_viharas_metta"),
            ("Как правильно сидеть если болят колени и спина?", "posture_pain"),
            ("Какие бинауральные ритмы и звуки есть в Terhon Zen?", "sound_binaural_terhon")
        ]
        for (query, expected) in cases {
            let hits = VipassanaKnowledgeBase.search(query: query, maxResults: 3)
            XCTAssertTrue(hits.contains { $0.id == expected }, "Expected \(expected) for \(query), got \(hits.map(\.id))")
            XCTAssertEqual(hits.first?.id, expected, "Expected \(expected) as top-1 for \(query), got \(hits.map(\.id))")
        }
    }

    func testGreetingIsolationAndPromptBranding() {
        let greetings = ["Привет, как дела?", "Привет", "Здравствуйте", "Добрый день!", "Hi", "Hello, how are you?"]
        for g in greetings {
            XCTAssertTrue(VipassanaKnowledgeBase.search(query: g, maxResults: 2).isEmpty, g)
            XCTAssertTrue(VipassanaKnowledgeBase.isSimpleGreeting(g), g)
        }
        let ruReply = VipassanaKnowledgeBase.greetingReply(ru: true)
        XCTAssertFalse(ruReply.contains("рада"))
        XCTAssertFalse(ruReply.contains("обучение"))

        let mixed = "Привет, расскажи про випассану"
        let hits = VipassanaKnowledgeBase.search(query: mixed, maxResults: 2)
        XCTAssertFalse(hits.isEmpty)
        XCTAssertEqual(hits.first?.id, "vipassana_body_scan")
        XCTAssertFalse(VipassanaKnowledgeBase.isSimpleGreeting(mixed))

        let emptyPrompt = VipassanaKnowledgeBase.buildSystemPrompt(ru: true, kbHits: [])
        XCTAssertTrue(emptyPrompt.contains("офлайн ИИ"))
        XCTAssertFalse(emptyPrompt.contains("ИИ-проводник"))
        XCTAssertFalse(emptyPrompt.contains("AI guide"))
        XCTAssertFalse(emptyPrompt.contains("Reference:"))

        let groundedHits = VipassanaKnowledgeBase.search(query: "Четыре благородные истины", maxResults: 1)
        let grounded = VipassanaKnowledgeBase.buildSystemPrompt(ru: true, kbHits: groundedHits)
        XCTAssertTrue(grounded.contains("Reference:"))
        XCTAssertTrue(grounded.contains("Четыре благородные истины"))
    }

    private func repoRoot() throws -> URL {
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<8 {
            url.deleteLastPathComponent()
            let marker = url.appendingPathComponent("app/src/main/res/raw")
            if FileManager.default.fileExists(atPath: marker.path) {
                return url
            }
        }
        throw XCTSkip("Could not locate repository root from \(#filePath)")
    }
}
