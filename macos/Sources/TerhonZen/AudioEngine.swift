import AVFoundation
import Foundation
import TerhonZenCore

final class LoopClip {
    let sampleRate: Double
    let left: [Float]
    let right: [Float]
    var frameCount: Int { left.count }

    init(url: URL) throws {
        let file = try AVAudioFile(forReading: url)
        let format = file.processingFormat
        let frames = AVAudioFrameCount(file.length)
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frames) else {
            throw NSError(domain: "TerhonZen", code: 1)
        }
        try file.read(into: buffer)
        sampleRate = format.sampleRate
        let n = Int(buffer.frameLength)
        var l = [Float](repeating: 0, count: n)
        var r = [Float](repeating: 0, count: n)
        if let channels = buffer.floatChannelData {
            let ch0 = channels[0]
            let ch1 = format.channelCount > 1 ? channels[1] : channels[0]
            for i in 0..<n {
                l[i] = ch0[i]
                r[i] = ch1[i]
            }
        }
        left = l
        right = r
    }
}

final class EqualPowerLoopPlayer {
    private let clip: LoopClip
    private let outputRate: Double
    private var playheadA: Double = 0
    private var playheadB: Double = 0
    private var usingB = false
    private var xfadeProgress: Double = 1
    private var xfadeFrames: Double
    private var fading = false
    var gain: Float = 1

    init(clip: LoopClip, outputRate: Double) {
        self.clip = clip
        self.outputRate = outputRate
        let durationMs = Int64((Double(clip.frameCount) / clip.sampleRate) * 1000.0)
        let xfadeMs = CrossfadeMath.computeLoopCrossfadeMs(durationMs: durationMs)
        self.xfadeFrames = max(1, Double(xfadeMs) / 1000.0 * outputRate)
        self.playheadA = 0
        self.playheadB = 0
    }

    func render(frames: Int, mixL: inout [Float], mixR: inout [Float]) {
        let step = clip.sampleRate / outputRate
        let total = Double(max(clip.frameCount, 1))
        let startCrossfadeAt = max(0, total - (xfadeFrames * clip.sampleRate / outputRate))

        for i in 0..<frames {
            if !fading && !usingB && playheadA >= startCrossfadeAt && clip.frameCount > 8 {
                fading = true
                xfadeProgress = 0
                playheadB = 0
            } else if !fading && usingB && playheadB >= startCrossfadeAt && clip.frameCount > 8 {
                fading = true
                xfadeProgress = 0
                playheadA = 0
            }

            let sampleA = sample(at: playheadA)
            let sampleB = sample(at: playheadB)
            var outL: Float
            var outR: Float
            if fading {
                let p = Float(min(1, xfadeProgress / xfadeFrames))
                let (outG, inG) = CrossfadeMath.equalPowerGains(progress: p)
                if usingB {
                    outL = sampleB.0 * outG + sampleA.0 * inG
                    outR = sampleB.1 * outG + sampleA.1 * inG
                } else {
                    outL = sampleA.0 * outG + sampleB.0 * inG
                    outR = sampleA.1 * outG + sampleB.1 * inG
                }
                xfadeProgress += 1
                if xfadeProgress >= xfadeFrames {
                    fading = false
                    usingB.toggle()
                }
            } else if usingB {
                outL = sampleB.0
                outR = sampleB.1
            } else {
                outL = sampleA.0
                outR = sampleA.1
            }

            mixL[i] += outL * gain
            mixR[i] += outR * gain
            playheadA += step
            playheadB += step
            if playheadA >= total { playheadA -= total }
            if playheadB >= total { playheadB -= total }
        }
    }

    private func sample(at playhead: Double) -> (Float, Float) {
        let n = clip.frameCount
        if n == 0 { return (0, 0) }
        let idx = min(n - 1, max(0, Int(playhead)))
        let next = min(n - 1, idx + 1)
        let frac = Float(playhead - Double(idx))
        let l = clip.left[idx] + (clip.left[next] - clip.left[idx]) * frac
        let r = clip.right[idx] + (clip.right[next] - clip.right[idx]) * frac
        return (l, r)
    }
}

final class TerhonAudioEngine {
    static let shared = TerhonAudioEngine()

    private let engine = AVAudioEngine()
    private var sourceNode: AVAudioSourceNode?
    private let lock = NSLock()
    private var loopPlayer: EqualPowerLoopPlayer?
    private var fadingLoop: EqualPowerLoopPlayer?
    private var dspVoice: ScienceDSPVoice?
    private var fadingDSP: ScienceDSPVoice?
    private var loopGain: Float = 0
    private var dspGain: Float = 0
    private var fadeLoopTarget: Float = 0
    private var fadeDSPTarget: Float = 0
    private var master: Float = SoundCatalog.defaultVolume
    private var bellSamplesL: [Float] = []
    private var bellSamplesR: [Float] = []
    private var bellIndex = 0
    private var bellGain: Float = 0.72
    private var started = false
    var breathLevel: Float = 0
    var breathLabelEn = ""
    var breathLabelRu = ""
    var onBell: (() -> Void)?

    private init() {}

    func startIfNeeded() {
        guard !started else { return }
        let format = AVAudioFormat(standardFormatWithSampleRate: ScienceDSPVoice.sampleRate, channels: 2)!
        let node = AVAudioSourceNode { [weak self] _, _, frameCount, audioBufferList -> OSStatus in
            self?.render(frameCount: Int(frameCount), audioBufferList: audioBufferList)
            return noErr
        }
        engine.attach(node)
        engine.connect(node, to: engine.mainMixerNode, format: format)
        sourceNode = node
        do {
            try engine.start()
            started = true
        } catch {
            NSLog("Terhon audio engine failed: \(error)")
        }
        loadBell()
    }

    func play(sceneIndex: Int, fadeInMs: Int64 = CrossfadeMath.defaultFadeInMs) {
        startIfNeeded()
        let sound = SoundCatalog.sound(at: sceneIndex)
        lock.lock()
        defer { lock.unlock() }
        if sound.isDsp, let mode = ScienceDSPMode.fromScape(sceneIndex) {
            fadingLoop = loopPlayer
            loopPlayer = nil
            fadeLoopTarget = 0
            fadingDSP = dspVoice
            dspVoice = ScienceDSPVoice(mode: mode)
            dspGain = 0
            fadeDSPTarget = 1
        } else if let file = sound.recordedFile, let url = AssetStore.loopURL(file), let clip = try? LoopClip(url: url) {
            fadingDSP = dspVoice
            dspVoice = nil
            fadeDSPTarget = 0
            fadingLoop = loopPlayer
            loopPlayer = EqualPowerLoopPlayer(clip: clip, outputRate: ScienceDSPVoice.sampleRate)
            loopGain = 0
            fadeLoopTarget = 1
        }
        _ = fadeInMs
    }

    func stop(fadeOutMs: Int64 = CrossfadeMath.defaultFadeOutMs) {
        lock.lock()
        fadeLoopTarget = 0
        fadeDSPTarget = 0
        lock.unlock()
        _ = fadeOutMs
    }

    func playBell(gain: Float = 0.72) {
        startIfNeeded()
        lock.lock()
        bellIndex = 0
        bellGain = gain
        lock.unlock()
        onBell?()
    }

    private func loadBell() {
        guard let url = AssetStore.bellURL(), let clip = try? LoopClip(url: url) else {
            // DSP fallback interval bell, ~4 seconds.
            let frames = Int(ScienceDSPVoice.sampleRate * 4)
            var l = [Float](repeating: 0, count: frames)
            var r = [Float](repeating: 0, count: frames)
            for i in 0..<frames {
                let t = Double(i) / ScienceDSPVoice.sampleRate
                let sample = ScienceDSPVoice.intervalBellSample(t: t, gain: 0.9)
                l[i] = Float(sample.0)
                r[i] = Float(sample.1)
            }
            bellSamplesL = l
            bellSamplesR = r
            return
        }
        bellSamplesL = clip.left
        bellSamplesR = clip.right
    }

    private func render(frameCount: Int, audioBufferList: UnsafeMutablePointer<AudioBufferList>) {
        var mixL = [Float](repeating: 0, count: frameCount)
        var mixR = [Float](repeating: 0, count: frameCount)
        lock.lock()
        let loop = loopPlayer
        let fadingL = fadingLoop
        let dsp = dspVoice
        let fadingD = fadingDSP
        lock.unlock()

        if let fadingL {
            fadingL.gain = loopGain
            fadingL.render(frames: frameCount, mixL: &mixL, mixR: &mixR)
        }
        if let loop {
            loop.gain = loopGain
            loop.render(frames: frameCount, mixL: &mixL, mixR: &mixR)
        }
        if let fadingD {
            mixDSP(fadingD, gain: dspGain, frames: frameCount, mixL: &mixL, mixR: &mixR, updateBreath: false)
        }
        if let dsp {
            mixDSP(dsp, gain: dspGain, frames: frameCount, mixL: &mixL, mixR: &mixR, updateBreath: true)
        }

        lock.lock()
        let step = Float(frameCount) / Float(ScienceDSPVoice.sampleRate) / 0.9
        loopGain += (fadeLoopTarget - loopGain) * min(1, step * 2)
        dspGain += (fadeDSPTarget - dspGain) * min(1, step * 2)
        if fadeLoopTarget == 0 && loopGain < 0.001 {
            loopPlayer = nil
            fadingLoop = nil
            loopGain = 0
        }
        if fadeDSPTarget == 0 && dspGain < 0.001 {
            dspVoice = nil
            fadingDSP = nil
            dspGain = 0
        }
        var bellI = bellIndex
        let bellL = bellSamplesL
        let bellR = bellSamplesR
        let gBell = bellGain * master
        lock.unlock()

        let abl = UnsafeMutableAudioBufferListPointer(audioBufferList)
        guard abl.count >= 1 else { return }
        let leftPtr: UnsafeMutablePointer<Float>
        let rightPtr: UnsafeMutablePointer<Float>
        if abl.count >= 2 {
            leftPtr = abl[0].mData!.assumingMemoryBound(to: Float.self)
            rightPtr = abl[1].mData!.assumingMemoryBound(to: Float.self)
        } else {
            leftPtr = abl[0].mData!.assumingMemoryBound(to: Float.self)
            rightPtr = leftPtr
        }

        for i in 0..<frameCount {
            var l = mixL[i]
            var r = mixR[i]
            if bellI < bellL.count {
                l += bellL[bellI] * gBell
                r += (bellI < bellR.count ? bellR[bellI] : bellL[bellI]) * gBell
                bellI += 1
            }
            let outL = tanhf(l * master) * 0.92
            let outR = tanhf(r * master) * 0.92
            leftPtr[i] = outL
            if abl.count >= 2 {
                rightPtr[i] = outR
            } else {
                leftPtr[i] = (outL + outR) * 0.5
            }
        }
        lock.lock()
        bellIndex = bellI
        lock.unlock()
    }

    private func mixDSP(_ voice: ScienceDSPVoice, gain: Float, frames: Int, mixL: inout [Float], mixR: inout [Float], updateBreath: Bool) {
        for i in 0..<frames {
            let frame = voice.next()
            mixL[i] += frame.left * gain
            mixR[i] += frame.right * gain
            if updateBreath {
                breathLevel = frame.breathLevel
                breathLabelEn = frame.breathLabelEn
                breathLabelRu = frame.breathLabelRu
                if frame.playBell {
                    // Defer bell mix to next buffers by resetting index outside the sample loop.
                    bellIndex = 0
                    bellGain = frame.bellGain
                }
            }
        }
    }
}
