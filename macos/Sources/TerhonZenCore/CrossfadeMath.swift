import Foundation

public enum CrossfadeMath {
    public static let defaultFadeInMs: Int64 = 800
    public static let defaultFadeOutMs: Int64 = 700
    public static let crossfadeInMs: Int64 = 900
    public static let crossfadeOutMs: Int64 = 1050
    public static let loopCrossfadeMaxMs: Int64 = 3500
    public static let loopMinDurationForCrossfadeMs: Int64 = 400

    /// Equal-power crossfade gains (outGain, inGain) where outGain^2 + inGain^2 == 1.
    public static func equalPowerGains(progress: Float) -> (Float, Float) {
        let p = min(1, max(0, progress))
        let angle = Double(p) * (.pi / 2.0)
        return (Float(cos(angle)), Float(sin(angle)))
    }

    /// Safe equal-power loop crossfade window: min(3500 ms, duration / 4), or 0 for very short clips.
    public static func computeLoopCrossfadeMs(durationMs: Int64) -> Int64 {
        if durationMs <= loopMinDurationForCrossfadeMs { return 0 }
        return min(loopCrossfadeMaxMs, durationMs / 4)
    }

    public static func cosineFadeIn(progress: Double) -> Double {
        let p = min(1, max(0, progress))
        return 0.5 - 0.5 * cos(.pi * p)
    }

    public static func cosineFadeOut(progress: Double) -> Double {
        let p = min(1, max(0, progress))
        return 0.5 + 0.5 * cos(.pi * p)
    }
}
