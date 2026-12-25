import Foundation

public enum ScienceDSPMode: Int, CaseIterable, Sendable {
    case organism = 0
    case theta6Hz = 13
    case alpha10Hz = 14
    case gamma40Hz = 15
    case pink1f = 16
    case brown1f2 = 17
    case breath478 = 19
    case breathBox = 20
    case delta2Hz = 21
    case drone432Hz = 22
    case solfeggio528Hz = 23
    case om136Hz = 24
    case anapanaBreath = 30
    case schumann783Hz = 31
    case isochronicTheta55Hz = 32
    case grounding174Hz = 33
    case release396Hz = 34
    case proSMR14Hz = 35
    case proDeepTheta45Hz = 36
    case proEpsilon05Hz = 37
    case proGammaPink = 38
    case pro285Hz = 39
    case pro852Hz = 40
    case vipassanaBodyScan = 58
    case mettaBhavana = 59
    case zenCounting = 60
    case coherentBreath = 61
    case vipassanaBell5m = 66
    case nadiShodhana = 67
    case physSigh = 68
    case walkingMed = 70
    case gamma40Pulse = 71
    case alpha10Iso = 72

    public var binaural: Bool {
        switch self {
        case .theta6Hz, .alpha10Hz, .gamma40Hz, .delta2Hz, .schumann783Hz,
             .proSMR14Hz, .proDeepTheta45Hz, .proEpsilon05Hz, .proGammaPink:
            return true
        default:
            return false
        }
    }

    public var isBreathPacer: Bool {
        switch self {
        case .breath478, .breathBox, .anapanaBreath, .vipassanaBodyScan, .mettaBhavana,
             .zenCounting, .coherentBreath, .vipassanaBell5m, .nadiShodhana, .physSigh, .walkingMed:
            return true
        default:
            return false
        }
    }

    public static func fromScape(_ index: Int) -> ScienceDSPMode? {
        ScienceDSPMode(rawValue: index)
    }
}

public struct DSPFrame: Sendable {
    public var left: Float
    public var right: Float
    public var breathLevel: Float
    public var breathLabelEn: String
    public var breathLabelRu: String
    public var playBell: Bool
    public var bellGain: Float
}

/// Real-time stereo 44.1 kHz DSP synthesizer matching Android ScienceAudioEngine.
public final class ScienceDSPVoice {
    public static let sampleRate = 44100.0
    public let mode: ScienceDSPMode
    public private(set) var sampleIndex: Int64 = 0

    private var rng: UInt64
    private var lastBellSlot = -1
    private var pb0L = 0.0, pb1L = 0.0, pb2L = 0.0, pb3L = 0.0, pb4L = 0.0, pb5L = 0.0, pb6L = 0.0
    private var pb0R = 0.0, pb1R = 0.0, pb2R = 0.0, pb3R = 0.0, pb4R = 0.0, pb5R = 0.0, pb6R = 0.0
    private var brownL = 0.0, brownR = 0.0

    public init(mode: ScienceDSPMode, seed: UInt64 = 0xC0FFEE) {
        self.mode = mode
        self.rng = seed == 0 ? 0xC0FFEE : seed
    }

    public func render(frames: Int, ru: Bool = false) -> (left: [Float], right: [Float], last: DSPFrame) {
        var left = [Float](repeating: 0, count: frames)
        var right = [Float](repeating: 0, count: frames)
        var last = DSPFrame(left: 0, right: 0, breathLevel: 0, breathLabelEn: "", breathLabelRu: "", playBell: false, bellGain: 0.72)
        for i in 0..<frames {
            last = next(ru: ru)
            left[i] = last.left
            right[i] = last.right
        }
        return (left, right, last)
    }

    public func next(ru: Bool = false) -> DSPFrame {
        let t = Double(sampleIndex) / ScienceDSPVoice.sampleRate
        sampleIndex += 1
        var left = 0.0
        var right = 0.0
        var breathLevel: Float = 0
        var labelEn = ""
        var labelRu = ""
        var playBell = false
        var bellGain: Float = 0.72

        switch mode {
        case .organism:
            let breath1 = 0.72 + 0.28 * sin(2.0 * .pi * 0.11 * t)
            let breath2 = 0.74 + 0.26 * sin(2.0 * .pi * 0.13 * t + 1.4)
            let breath3 = 0.72 + 0.28 * sin(2.0 * .pi * 0.17 * t + 2.8)
            let pulse = 0.88 + 0.12 * (0.5 - 0.5 * cos(2.0 * .pi * 0.55 * t))
            let lobeC = breath1 * (0.20 * sin(2.0 * .pi * 65.41 * t) + 0.11 * sin(2.0 * .pi * 130.81 * t + 0.2) + 0.04 * sin(2.0 * .pi * 196.23 * t))
            let lobeG = breath2 * (0.18 * sin(2.0 * .pi * 98.00 * t + 0.5) + 0.10 * sin(2.0 * .pi * 196.18 * t) + 0.035 * sin(2.0 * .pi * 294.00 * t))
            let lobeD = breath3 * (0.15 * sin(2.0 * .pi * 146.83 * t + 1.1) + 0.08 * sin(2.0 * .pi * 293.84 * t) + 0.03 * sin(2.0 * .pi * 440.49 * t))
            let shimmerEnv = 0.5 + 0.5 * sin(2.0 * .pi * 0.045 * t)
            let shimmerL = 0.028 * shimmerEnv * sin(2.0 * .pi * 392.00 * t)
            let shimmerR = 0.028 * (1.0 - 0.4 * shimmerEnv) * sin(2.0 * .pi * 440.00 * t + 0.9)
            left = pulse * (lobeC * 0.85 + lobeG * 0.65 + lobeD * 0.35) + shimmerL
            right = pulse * (lobeC * 0.35 + lobeG * 0.65 + lobeD * 0.85) + shimmerR
        case .delta2Hz:
            let bed = 0.06 * sin(2.0 * .pi * 68.05 * t) * (0.85 + 0.15 * sin(2.0 * .pi * 0.06 * t))
            left = 0.30 * sin(2.0 * .pi * 136.1 * t) + bed
            right = 0.30 * sin(2.0 * .pi * 138.1 * t) + bed
        case .theta6Hz:
            let bed = 0.06 * sin(2.0 * .pi * 87.0 * t) * (0.85 + 0.15 * sin(2.0 * .pi * 0.07 * t))
            left = 0.30 * sin(2.0 * .pi * 174.0 * t) + bed
            right = 0.30 * sin(2.0 * .pi * 180.0 * t) + bed
        case .alpha10Hz:
            let bed = 0.05 * sin(2.0 * .pi * 108.0 * t) * (0.88 + 0.12 * sin(2.0 * .pi * 0.08 * t))
            left = 0.28 * sin(2.0 * .pi * 216.0 * t) + bed
            right = 0.28 * sin(2.0 * .pi * 226.0 * t) + bed
        case .gamma40Hz:
            let bed = 0.05 * sin(2.0 * .pi * 128.0 * t)
            left = 0.24 * sin(2.0 * .pi * 256.0 * t) + bed
            right = 0.24 * sin(2.0 * .pi * 296.0 * t) + bed
        case .drone432Hz:
            let breath = 0.86 + 0.14 * sin(2.0 * .pi * 0.055 * t)
            let shimmerL = 0.88 + 0.12 * sin(2.0 * .pi * 0.19 * t)
            let shimmerR = 0.88 + 0.12 * sin(2.0 * .pi * 0.23 * t + 0.7)
            let base = 0.18 * sin(2.0 * .pi * 108.0 * t) + 0.16 * sin(2.0 * .pi * 216.0 * t)
            left = breath * (base + 0.12 * shimmerL * sin(2.0 * .pi * 432.0 * t) + 0.04 * sin(2.0 * .pi * 648.0 * t))
            right = breath * (base + 0.12 * shimmerR * sin(2.0 * .pi * 432.4 * t) + 0.04 * sin(2.0 * .pi * 648.3 * t))
        case .solfeggio528Hz:
            let swell = 0.85 + 0.15 * sin(2.0 * .pi * 0.06 * t)
            let pad = 0.15 * sin(2.0 * .pi * 132.0 * t) + 0.15 * sin(2.0 * .pi * 264.0 * t)
            let bellCycle = t.truncatingRemainder(dividingBy: 14.0)
            let chime = min(1.0, bellCycle / 0.04) * exp(-0.42 * bellCycle) * 0.12
            left = swell * (pad + 0.11 * sin(2.0 * .pi * 528.0 * t)) + chime * sin(2.0 * .pi * 528.0 * t)
            right = swell * (pad + 0.11 * sin(2.0 * .pi * 528.5 * t)) + chime * sin(2.0 * .pi * 528.3 * t + 0.3)
        case .om136Hz:
            let cycle = 0.84 + 0.16 * sin(2.0 * .pi * 0.045 * t)
            let p = t.truncatingRemainder(dividingBy: 6.0)
            let pluck = min(1.0, p / 0.12) * exp(-0.45 * p)
            let f0 = 136.1
            let droneL = 0.22 * sin(2.0 * .pi * f0 * t) + 0.11 * sin(2.0 * .pi * (f0 * 1.5) * t) + 0.09 * sin(2.0 * .pi * (f0 * 2.0) * t) + 0.05 * pluck * sin(2.0 * .pi * (f0 * 3.0) * t)
            let droneR = 0.22 * sin(2.0 * .pi * (f0 + 0.25) * t) + 0.11 * sin(2.0 * .pi * (f0 * 1.5 - 0.2) * t) + 0.09 * sin(2.0 * .pi * (f0 * 2.0 + 0.3) * t) + 0.05 * pluck * sin(2.0 * .pi * (f0 * 3.0 + 0.4) * t)
            left = cycle * droneL
            right = cycle * droneR
        case .pink1f:
            left = pinkSample(isLeft: true)
            right = pinkSample(isLeft: false)
        case .brown1f2:
            brownL = (brownL + nextSigned() * 0.025) * 0.996
            brownR = (brownR + nextSigned() * 0.025) * 0.996
            left = min(0.85, max(-0.85, brownL)) * 0.55
            right = min(0.85, max(-0.85, brownR)) * 0.55
        case .breath478:
            let c = t.truncatingRemainder(dividingBy: 19.0)
            let level: Double
            if c < 4.0 { level = 0.5 - 0.5 * cos(.pi * c / 4.0) }
            else if c < 11.0 { level = 1.0 }
            else { level = 0.5 + 0.5 * cos(.pi * (c - 11.0) / 8.0) }
            breathLevel = Float(level)
            if c < 4.0 {
                let rem = max(1, min(4, 4 - Int(c)))
                labelEn = "Inhale · \(rem)"; labelRu = "Вдох · \(rem)"
            } else if c < 11.0 {
                let rem = max(1, min(7, 11 - Int(c)))
                labelEn = "Hold · \(rem)"; labelRu = "Задержка · \(rem)"
            } else {
                let rem = max(1, min(8, 19 - Int(c)))
                labelEn = "Exhale · \(rem)"; labelRu = "Выдох · \(rem)"
            }
            brownL = (brownL + nextSigned() * 0.020) * 0.992
            brownR = (brownR + nextSigned() * 0.020) * 0.992
            let freq: Double
            if c < 4.0 { freq = 108.0 + 44.0 * level }
            else if c < 11.0 { freq = 152.0 }
            else { freq = 98.0 + 54.0 * level }
            let holdShimmer = (c >= 4.0 && c <= 11.0) ? 0.055 * (0.65 + 0.35 * sin(2.0 * .pi * 0.6 * (c - 4.0))) * sin(2.0 * .pi * 304.0 * t) : 0.0
            let airAmp: Double
            if c < 4.0 { airAmp = 0.14 + 0.28 * level }
            else if c < 11.0 { airAmp = 0.04 }
            else { airAmp = 0.10 + 0.34 * level }
            var cueDt = -1.0
            if c < 0.35 { cueDt = c }
            else if c >= 4.0 && c <= 4.35 { cueDt = c - 4.0 }
            else if c >= 11.0 && c <= 11.35 { cueDt = c - 11.0 }
            let cue: Double
            if cueDt >= 0 {
                let cf = c < 4.0 ? 320.0 : (c < 11.0 ? 390.0 : 260.0)
                cue = 0.16 * exp(-cueDt * 18.0) * (0.7 * sin(2.0 * .pi * cf * cueDt) + 0.3 * sin(2.0 * .pi * (cf * 2.1) * cueDt))
            } else { cue = 0 }
            let padAmp = 0.09 + 0.15 * level
            left = padAmp * (0.68 * sin(2.0 * .pi * freq * t) + 0.22 * sin(2.0 * .pi * (freq * 1.5) * t) + 0.10 * sin(2.0 * .pi * (freq * 0.5) * t)) + holdShimmer + brownL * airAmp + cue
            right = padAmp * (0.68 * sin(2.0 * .pi * (freq + 0.45) * t) + 0.22 * sin(2.0 * .pi * (freq * 1.5 + 0.3) * t) + 0.10 * sin(2.0 * .pi * (freq * 0.5) * t)) + holdShimmer + brownR * airAmp + cue
        case .breathBox:
            let c = t.truncatingRemainder(dividingBy: 16.0)
            let corner = min(3, max(0, Int(c / 4.0)))
            let inCorner = c - Double(corner) * 4.0
            let level: Double
            switch corner {
            case 0: level = 0.5 - 0.5 * cos(.pi * inCorner / 4.0)
            case 1: level = 1.0
            case 2: level = 0.5 + 0.5 * cos(.pi * inCorner / 4.0)
            default: level = 0.0
            }
            breathLevel = Float(level)
            let rem = max(1, min(4, 4 - Int(inCorner)))
            switch corner {
            case 0: labelEn = "Inhale · \(rem)"; labelRu = "Вдох · \(rem)"
            case 1: labelEn = "Hold · \(rem)"; labelRu = "Пауза · \(rem)"
            case 2: labelEn = "Exhale · \(rem)"; labelRu = "Выдох · \(rem)"
            default: labelEn = "Hold · \(rem)"; labelRu = "Пауза · \(rem)"
            }
            let chimeFreq = [261.63, 392.00, 329.63, 261.63][corner]
            let chime = inCorner < 1.8 ? 0.17 * exp(-inCorner * 2.8) * (0.65 * sin(2.0 * .pi * chimeFreq * inCorner) + 0.25 * sin(2.0 * .pi * (chimeFreq * 2.756) * inCorner) + 0.10 * sin(2.0 * .pi * (chimeFreq * 2.0) * inCorner)) : 0.0
            let secFrac = inCorner - Double(Int(inCorner))
            let tick = (inCorner >= 0.9 && secFrac < 0.06) ? 0.035 * exp(-secFrac * 65.0) * sin(2.0 * .pi * 740.0 * secFrac) : 0.0
            let fluteFreq = 220.0 + 41.6 * level
            let fluteAmp = corner == 3 ? 0.025 : (0.045 + 0.10 * level)
            left = fluteAmp * sin(2.0 * .pi * fluteFreq * t) + chime + tick
            right = fluteAmp * sin(2.0 * .pi * (fluteFreq + 0.8) * t) + chime * 0.94 + tick
        case .anapanaBreath:
            let c = t.truncatingRemainder(dividingBy: 10.0)
            let level = c < 5.0 ? 0.5 - 0.5 * cos(.pi * c / 5.0) : 0.5 + 0.5 * cos(.pi * (c - 5.0) / 5.0)
            breathLevel = Float(level)
            if c < 5.0 {
                let rem = max(1, min(5, 5 - Int(c)))
                labelEn = "Anapana · Inhale · \(rem)"; labelRu = "Анапана · Вдох · \(rem)"
            } else {
                let rem = max(1, min(5, 10 - Int(c)))
                labelEn = "Anapana · Exhale · \(rem)"; labelRu = "Анапана · Выдох · \(rem)"
            }
            brownL = (brownL + nextSigned() * 0.022) * 0.992
            brownR = (brownR + nextSigned() * 0.022) * 0.992
            let airAmp = 0.12 + 0.38 * level
            let tone = (0.04 + 0.06 * level) * sin(2.0 * .pi * (136.1 + 18.0 * level) * t)
            left = brownL * airAmp + tone
            right = brownR * airAmp + tone
        case .schumann783Hz:
            let bed = 0.07 * sin(2.0 * .pi * 72.0 * t) * (0.85 + 0.15 * sin(2.0 * .pi * 0.05 * t))
            left = 0.28 * sin(2.0 * .pi * 144.0 * t) + bed
            right = 0.28 * sin(2.0 * .pi * 151.83 * t) + bed
        case .isochronicTheta55Hz:
            let pulse = 0.32 + 0.68 * (0.5 + 0.5 * sin(2.0 * .pi * 5.5 * t))
            left = pulse * (0.20 * sin(2.0 * .pi * 174.0 * t) + 0.10 * sin(2.0 * .pi * 261.0 * t))
            right = pulse * (0.20 * sin(2.0 * .pi * 174.3 * t) + 0.10 * sin(2.0 * .pi * 261.4 * t))
        case .grounding174Hz:
            let breath = 0.85 + 0.15 * sin(2.0 * .pi * 0.05 * t)
            let sub = 0.16 * sin(2.0 * .pi * 87.0 * t)
            left = breath * (sub + 0.18 * sin(2.0 * .pi * 174.0 * t) + 0.06 * sin(2.0 * .pi * 348.0 * t))
            right = breath * (sub + 0.18 * sin(2.0 * .pi * 174.35 * t) + 0.06 * sin(2.0 * .pi * 348.5 * t))
        case .release396Hz:
            let breath = 0.85 + 0.15 * sin(2.0 * .pi * 0.055 * t)
            let base = 0.16 * sin(2.0 * .pi * 198.0 * t)
            left = breath * (base + 0.15 * sin(2.0 * .pi * 396.0 * t) + 0.05 * sin(2.0 * .pi * 594.0 * t))
            right = breath * (base + 0.15 * sin(2.0 * .pi * 396.4 * t) + 0.05 * sin(2.0 * .pi * 594.5 * t))
        case .proSMR14Hz:
            brownL = (brownL + nextSigned() * 0.015) * 0.996
            brownR = (brownR + nextSigned() * 0.015) * 0.996
            let bed = 0.05 * sin(2.0 * .pi * 110.0 * t)
            left = 0.26 * sin(2.0 * .pi * 220.0 * t) + bed + brownL * 0.14
            right = 0.26 * sin(2.0 * .pi * 234.0 * t) + bed + brownR * 0.14
        case .proDeepTheta45Hz:
            let shimmer = 0.86 + 0.14 * sin(2.0 * .pi * 0.045 * t)
            let sub = 0.06 * sin(2.0 * .pi * 80.0 * t)
            left = shimmer * (0.28 * sin(2.0 * .pi * 160.0 * t) + 0.04 * sin(2.0 * .pi * 320.0 * t)) + sub
            right = shimmer * (0.28 * sin(2.0 * .pi * 164.5 * t) + 0.04 * sin(2.0 * .pi * 329.0 * t)) + sub
        case .proEpsilon05Hz:
            let warmth = 0.88 + 0.12 * sin(2.0 * .pi * 0.03 * t)
            let sub = 0.09 * sin(2.0 * .pi * 60.0 * t)
            left = warmth * (0.27 * sin(2.0 * .pi * 120.0 * t) + sub)
            right = warmth * (0.27 * sin(2.0 * .pi * 120.5 * t) + sub)
        case .proGammaPink:
            let wL = nextSigned()
            pb0L = 0.99886 * pb0L + wL * 0.0555179
            pb1L = 0.99332 * pb1L + wL * 0.0750759
            pb2L = 0.96900 * pb2L + wL * 0.1538520
            let pL = (pb0L + pb1L + pb2L + wL * 0.25) * 0.042
            let wR = nextSigned()
            pb0R = 0.99886 * pb0R + wR * 0.0555179
            pb1R = 0.99332 * pb1R + wR * 0.0750759
            pb2R = 0.96900 * pb2R + wR * 0.1538520
            let pR = (pb0R + pb1R + pb2R + wR * 0.25) * 0.042
            left = 0.20 * sin(2.0 * .pi * 200.0 * t) + pL
            right = 0.20 * sin(2.0 * .pi * 240.0 * t) + pR
        case .pro285Hz:
            let breath = 0.84 + 0.16 * sin(2.0 * .pi * 0.05 * t)
            let sub = 0.14 * sin(2.0 * .pi * 142.5 * t)
            left = breath * (sub + 0.18 * sin(2.0 * .pi * 285.0 * t) + 0.07 * sin(2.0 * .pi * 427.5 * t))
            right = breath * (sub + 0.18 * sin(2.0 * .pi * 285.3 * t) + 0.07 * sin(2.0 * .pi * 427.9 * t))
        case .pro852Hz:
            let swell = 0.85 + 0.15 * sin(2.0 * .pi * 0.045 * t)
            left = swell * (0.16 * sin(2.0 * .pi * 213.0 * t) + 0.12 * sin(2.0 * .pi * 426.0 * t) + 0.065 * sin(2.0 * .pi * 852.0 * t))
            right = swell * (0.16 * sin(2.0 * .pi * 213.25 * t) + 0.12 * sin(2.0 * .pi * 426.4 * t) + 0.065 * sin(2.0 * .pi * 852.5 * t))
        case .vipassanaBodyScan:
            let regionSec = 18.0
            let regionIdx = Int(t / regionSec) % 7
            let inRegion = t.truncatingRemainder(dividingBy: regionSec)
            let slowBreath = 0.5 - 0.5 * cos(2.0 * .pi * t / 10.0)
            breathLevel = Float(slowBreath)
            let rem = max(1, min(18, 18 - Int(inRegion)))
            let namesEn = ["Crown", "Face", "Shoulders", "Arms", "Torso", "Legs", "Whole Body"]
            let namesRu = ["Макушка", "Лицо", "Плечи", "Руки", "Торс", "Ноги", "Всё тело"]
            labelEn = "\(namesEn[regionIdx]) · \(rem)"
            labelRu = "\(namesRu[regionIdx]) · \(rem)"
            let bell = inRegion < 4.5 ? 0.18 * exp(-inRegion * 0.85) * (0.62 * sin(2.0 * .pi * 256.0 * inRegion) + 0.26 * sin(2.0 * .pi * 706.0 * inRegion) + 0.12 * sin(2.0 * .pi * 512.0 * inRegion)) : 0.0
            let drone = (0.075 + 0.035 * slowBreath) * (0.72 * sin(2.0 * .pi * 128.0 * t) + 0.28 * sin(2.0 * .pi * 192.0 * t))
            left = drone + bell
            right = drone * 0.98 + bell * 0.95
        case .mettaBhavana:
            let stepSec = 16.0
            let stepIdx = Int(t / stepSec) % 4
            let inStep = t.truncatingRemainder(dividingBy: stepSec)
            let breath = 0.5 - 0.5 * cos(2.0 * .pi * t / 11.0)
            breathLevel = Float(breath)
            let labelsEn = ["Metta · Peace to Self", "Metta · Loved Ones", "Metta · All Beings", "Metta · Boundless Kindness"]
            let labelsRu = ["Метта · Покой себе", "Метта · Доброта близким", "Метта · Мир всем существам", "Метта · Безграничная доброта"]
            labelEn = labelsEn[stepIdx]; labelRu = labelsRu[stepIdx]
            let chime = inStep < 3.5 ? 0.12 * exp(-inStep * 1.1) * sin(2.0 * .pi * 528.0 * inStep) : 0.0
            let amp = 0.09 + 0.06 * breath
            left = amp * (0.55 * sin(2.0 * .pi * 174.0 * t) + 0.30 * sin(2.0 * .pi * 261.6 * t) + 0.15 * sin(2.0 * .pi * 329.6 * t)) + chime
            right = amp * (0.55 * sin(2.0 * .pi * 174.5 * t) + 0.30 * sin(2.0 * .pi * 262.1 * t) + 0.15 * sin(2.0 * .pi * 330.0 * t)) + chime * 0.94
        case .zenCounting:
            let breathDur = 12.0
            let countNum = (Int(t / breathDur) % 10) + 1
            let c = t.truncatingRemainder(dividingBy: breathDur)
            let level: Double
            if c < 4.0 { level = 0.5 - 0.5 * cos(.pi * c / 4.0) }
            else if c < 6.0 { level = 1.0 }
            else { level = 0.5 + 0.5 * cos(.pi * (c - 6.0) / 6.0) }
            breathLevel = Float(level)
            if c < 4.0 {
                let rem = max(1, min(4, 4 - Int(c)))
                labelEn = "Breath \(countNum)/10 · Inhale · \(rem)"; labelRu = "Счёт \(countNum)/10 · Вдох · \(rem)"
            } else if c < 6.0 {
                let rem = max(1, min(2, 6 - Int(c)))
                labelEn = "Breath \(countNum)/10 · Pause · \(rem)"; labelRu = "Счёт \(countNum)/10 · Пауза · \(rem)"
            } else {
                let rem = max(1, min(6, 12 - Int(c)))
                labelEn = "Breath \(countNum)/10 · Exhale · \(rem)"; labelRu = "Счёт \(countNum)/10 · Выдох · \(rem)"
            }
            brownL = (brownL + nextSigned() * 0.018) * 0.992
            brownR = (brownR + nextSigned() * 0.018) * 0.992
            let bell = c < 1.6 ? 0.14 * exp(-c * 2.4) * sin(2.0 * .pi * (countNum == 1 ? 432.0 : 324.0) * c) : 0.0
            let freq = 136.1 + 28.0 * level
            let tone = (0.06 + 0.08 * level) * sin(2.0 * .pi * freq * t)
            left = tone + brownL * (0.08 + 0.22 * level) + bell
            right = tone + brownR * (0.08 + 0.22 * level) + bell * 0.95
        case .coherentBreath:
            let c = t.truncatingRemainder(dividingBy: 11.0)
            let level = c < 5.5 ? 0.5 - 0.5 * cos(.pi * c / 5.5) : 0.5 + 0.5 * cos(.pi * (c - 5.5) / 5.5)
            breathLevel = Float(level)
            if c < 5.5 {
                let rem = String(format: "%.1f", min(5.5, max(0.1, 5.5 - c)))
                labelEn = "Inhale · \(rem) s"; labelRu = "Вдох · \(rem) с"
            } else {
                let rem = String(format: "%.1f", min(5.5, max(0.1, 11.0 - c)))
                labelEn = "Exhale · \(rem) s"; labelRu = "Выдох · \(rem) с"
            }
            let freq = 174.0 + 43.5 * level
            let amp = 0.08 + 0.14 * level
            left = amp * (0.70 * sin(2.0 * .pi * freq * t) + 0.30 * sin(2.0 * .pi * (freq * 1.5) * t))
            right = amp * (0.70 * sin(2.0 * .pi * (freq + 0.5) * t) + 0.30 * sin(2.0 * .pi * (freq * 1.5 + 0.3) * t))
        case .vipassanaBell5m:
            let interval = 300.0
            let slot = Int(t / interval)
            let inSlot = t.truncatingRemainder(dividingBy: interval)
            if slot != lastBellSlot {
                lastBellSlot = slot
                playBell = true
            }
            breathLevel = inSlot < 6.0 ? Float(1.0 - inSlot / 6.0) : 0.12
            let remSec = max(0, min(300, Int(interval - inSlot)))
            let clock = String(format: "%d:%02d", remSec / 60, remSec % 60)
            if inSlot < 5.0 {
                labelEn = "Bell · Silent Sitting"; labelRu = "Колокол · Тихая практика"
            } else {
                labelEn = "Silence · Next bell \(clock)"; labelRu = "Тишина · до колокола \(clock)"
            }
            left = 0; right = 0
        case .nadiShodhana:
            let c = t.truncatingRemainder(dividingBy: 24.0)
            let phase = min(5, max(0, Int(c / 4.0)))
            let pT = c.truncatingRemainder(dividingBy: 4.0)
            let level: Double
            if phase == 0 || phase == 3 { level = 0.5 - 0.5 * cos(.pi * pT / 4.0) }
            else if phase == 1 || phase == 4 { level = 1.0 }
            else { level = 0.5 + 0.5 * cos(.pi * pT / 4.0) }
            let slot = Int(t / 12.0)
            if slot != lastBellSlot {
                lastBellSlot = slot
                playBell = true
                bellGain = 0.35
            }
            breathLevel = Float(level)
            let rem = max(1, min(4, 4 - Int(pT)))
            switch phase {
            case 0: labelEn = "Left Nostril · Inhale · \(rem)"; labelRu = "Левая ноздря · Вдох · \(rem)"
            case 1: labelEn = "Hold · \(rem)"; labelRu = "Задержка · \(rem)"
            case 2: labelEn = "Right Nostril · Exhale · \(rem)"; labelRu = "Правая ноздря · Выдох · \(rem)"
            case 3: labelEn = "Right Nostril · Inhale · \(rem)"; labelRu = "Правая ноздря · Вдох · \(rem)"
            case 4: labelEn = "Hold · \(rem)"; labelRu = "Задержка · \(rem)"
            default: labelEn = "Left Nostril · Exhale · \(rem)"; labelRu = "Левая ноздря · Выдох · \(rem)"
            }
            let freq = 174.0 + 36.0 * level
            let amp = 0.05 + 0.09 * level
            let panL = (phase == 0 || phase == 5) ? 1.0 : 0.72
            let panR = (phase == 2 || phase == 3) ? 1.0 : 0.72
            let tone = amp * (0.75 * sin(2.0 * .pi * freq * t) + 0.25 * sin(2.0 * .pi * freq * 1.5 * t))
            left = tone * panL
            right = tone * panR
        case .physSigh:
            let c = t.truncatingRemainder(dividingBy: 10.0)
            let level: Double
            if c < 2.5 { level = 0.72 * (0.5 - 0.5 * cos(.pi * c / 2.5)) }
            else if c < 4.0 { level = 0.72 + 0.28 * (0.5 - 0.5 * cos(.pi * (c - 2.5) / 1.5)) }
            else { level = 0.5 + 0.5 * cos(.pi * (c - 4.0) / 6.0) }
            breathLevel = Float(level)
            if c < 2.5 {
                let rem = String(format: "%.1f", min(2.5, max(0.1, 2.5 - c)))
                labelEn = "Inhale · \(rem) s"; labelRu = "Вдох · \(rem) с"
            } else if c < 4.0 {
                let rem = String(format: "%.1f", min(1.5, max(0.1, 4.0 - c)))
                labelEn = "Top-up Inhale · \(rem) s"; labelRu = "Довдох · \(rem) с"
            } else {
                let rem = String(format: "%.1f", min(6.0, max(0.1, 10.0 - c)))
                labelEn = "Long Exhale · \(rem) s"; labelRu = "Длинный выдох · \(rem) с"
            }
            let freq = 160.0 + 48.0 * level
            let amp = 0.06 + 0.11 * level
            left = amp * sin(2.0 * .pi * freq * t)
            right = amp * sin(2.0 * .pi * (freq + 0.4) * t)
        case .walkingMed:
            let c = t.truncatingRemainder(dividingBy: 6.0)
            let phase = min(2, max(0, Int(c / 2.0)))
            let pT = c.truncatingRemainder(dividingBy: 2.0)
            let level: Double
            if phase == 0 { level = 0.5 - 0.5 * cos(.pi * pT / 2.0) }
            else if phase == 1 { level = 0.85 }
            else { level = 0.5 + 0.5 * cos(.pi * pT / 2.0) }
            breathLevel = Float(level)
            switch phase {
            case 0: labelEn = "Lift Foot"; labelRu = "Подъём стопы"
            case 1: labelEn = "Move Slowly"; labelRu = "Плавный перенос"
            default: labelEn = "Place Gently"; labelRu = "Мягкая опора"
            }
            let mokugyo = (phase == 2 && pT < 0.25) ? 0.16 * exp(-pT * 22.0) * (0.7 * sin(2.0 * .pi * 310.0 * pT) + 0.3 * sin(2.0 * .pi * 625.0 * pT)) : 0.0
            left = mokugyo
            right = mokugyo * 0.96
        case .gamma40Pulse:
            let mod = 0.55 + 0.45 * sin(2.0 * .pi * 40.0 * t)
            let carrier = 0.65 * sin(2.0 * .pi * 200.0 * t) + 0.25 * sin(2.0 * .pi * 400.0 * t) + 0.10 * sin(2.0 * .pi * 300.0 * t)
            let sig = 0.16 * mod * carrier
            left = sig; right = sig
        case .alpha10Iso:
            let mod = 0.50 + 0.50 * sin(2.0 * .pi * 10.0 * t)
            let smoothMod = mod * mod
            let carrier = 0.70 * sin(2.0 * .pi * 216.0 * t) + 0.30 * sin(2.0 * .pi * 324.0 * t)
            let sig = 0.17 * (0.25 + 0.75 * smoothMod) * carrier
            left = sig; right = sig
        }

        _ = ru
        return DSPFrame(
            left: Float(left),
            right: Float(right),
            breathLevel: breathLevel,
            breathLabelEn: labelEn,
            breathLabelRu: labelRu,
            playBell: playBell,
            bellGain: bellGain
        )
    }

    public static func intervalBellSample(t: Double, gain: Double = 1.0) -> (Double, Double) {
        let partials = [216.0, 588.0, 1084.0, 1692.0]
        let amps = [0.45, 0.25, 0.14, 0.08]
        let decays = [0.85, 1.35, 2.0, 2.9]
        let attack = min(1.0, t / 0.018)
        var l = 0.0
        var r = 0.0
        for p in partials.indices {
            let env = attack * exp(-decays[p] * t) * amps[p] * gain
            let w = 2.0 * .pi * partials[p] * t
            let beat = 1.0 + 0.08 * sin(2.0 * .pi * (1.2 + Double(p) * 0.4) * t)
            l += env * beat * sin(w)
            r += env * beat * sin(w + 0.18 * Double(p))
        }
        return (l, r)
    }

    private func pinkSample(isLeft: Bool) -> Double {
        let w = nextSigned()
        if isLeft {
            pb0L = 0.99886 * pb0L + w * 0.0555179
            pb1L = 0.99332 * pb1L + w * 0.0750759
            pb2L = 0.96900 * pb2L + w * 0.1538520
            pb3L = 0.86650 * pb3L + w * 0.3104856
            pb4L = 0.55000 * pb4L + w * 0.5329522
            pb5L = -0.7616 * pb5L - w * 0.0168980
            let p = (pb0L + pb1L + pb2L + pb3L + pb4L + pb5L + pb6L + w * 0.5362) * 0.055
            pb6L = w * 0.115926
            return p
        } else {
            pb0R = 0.99886 * pb0R + w * 0.0555179
            pb1R = 0.99332 * pb1R + w * 0.0750759
            pb2R = 0.96900 * pb2R + w * 0.1538520
            pb3R = 0.86650 * pb3R + w * 0.3104856
            pb4R = 0.55000 * pb4R + w * 0.5329522
            pb5R = -0.7616 * pb5R - w * 0.0168980
            let p = (pb0R + pb1R + pb2R + pb3R + pb4R + pb5R + pb6R + w * 0.5362) * 0.055
            pb6R = w * 0.115926
            return p
        }
    }

    private func nextSigned() -> Double {
        rng = rng &* 6364136223846793005 &+ 1
        let v = Double(rng >> 11) / Double(1 << 53)
        return v * 2.0 - 1.0
    }
}
