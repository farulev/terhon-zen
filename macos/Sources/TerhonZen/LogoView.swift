import AppKit
import SwiftUI

struct TerhonLogoView: View {
    var playing: Bool
    var breath: Float
    var timerProgress: Double?

    var body: some View {
        let scale = 0.92 + 0.14 * CGFloat(breath)
        ZStack {
            if let timerProgress {
                Circle()
                    .trim(from: 0, to: timerProgress)
                    .stroke(Color(red: 0.965, green: 0.600, blue: 0.082).opacity(0.55), style: StrokeStyle(lineWidth: 2.5, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .frame(width: 152, height: 152)
            }
            Circle()
                .fill(Color.black)
                .frame(width: 132, height: 132)
                .overlay(
                    Image(nsImage: logoImage)
                        .resizable()
                        .scaledToFit()
                        .padding(22)
                )
                .shadow(color: Color(red: 0.965, green: 0.600, blue: 0.082).opacity(playing ? 0.35 : 0.12), radius: playing ? 18 : 8)
        }
        .frame(width: 152, height: 152)
        .scaleEffect(scale)
        .animation(.easeInOut(duration: 0.9), value: breath)
        .accessibilityLabel("Terhon")
    }

    private var logoImage: NSImage {
        if let url = Bundle.main.url(forResource: "terhon-logo", withExtension: "png"),
           let image = NSImage(contentsOf: url) {
            return image
        }
        if let url = AssetStore.resourcesRoot.appendingPathComponent("terhon-logo.png") as URL?,
           let image = NSImage(contentsOf: url) {
            return image
        }
        return NSImage(size: NSSize(width: 128, height: 128))
    }
}
