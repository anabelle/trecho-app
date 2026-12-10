import SwiftUI

/// Trecho's signature 2.5D illustrated trail scene, using the exact same daily artwork & palette
/// grammar as Trecho Android, responsive across iPhone portrait, landscape, and iPad.
struct TrailSceneView: View {
    let spec: DailySceneSpec
    let progress: Double
    var showBottomScrim: Bool = true
    var showTopScrim: Bool = false

    @State private var gentleFloat = false

    private var clampedProgress: Double {
        min(1.0, max(0.0, progress))
    }

    var body: some View {
        GeometryReader { geo in
            let isWide = geo.size.width > geo.size.height * 1.1
            let worldName = spec.biome.worldAssetName(isWide: isWide)
            let frameName = isWide ? "z_fg_frame_wide" : "z_fg_frame"
            let crestV = isWide ? spec.biome.crestImgVWide : spec.biome.crestImgVPort

            ZStack {
                // 1. Illustrated world backdrop
                if let worldImg = TrechoArtwork.uiImage(named: worldName) {
                    Image(uiImage: worldImg)
                        .resizable()
                        .scaledToFill()
                        .frame(width: geo.size.width, height: geo.size.height)
                        .clipped()
                        .colorMultiply(worldMultiplyColor(for: spec.palette))
                        .saturation(worldSaturation(for: spec.palette))
                        .brightness(worldBrightness(for: spec.palette))
                } else {
                    LinearGradient(
                        colors: [Color(hex: 0x66D1CA), Color(hex: 0xEFEAE0)],
                        startPoint: .top,
                        endPoint: .bottom
                    )
                }

                // 2. Atmospheric sky tint
                skyTintColor(for: spec.palette)
                    .allowsHitTesting(false)

                // 3. Offline lunar phase & subtle stars on clear twilight/night scenes
                if spec.details.contains(.moonAndStars) {
                    CelestialSkyOverlay(
                        moonPhase: spec.moonPhaseFraction,
                        isWaxing: spec.isMoonWaxing,
                        seed: spec.seed
                    )
                    .allowsHitTesting(false)
                }

                // 4. Walker positioned along the Z-axis perspective trail (bottom -> horizon crest)
                if let walkerImg = TrechoArtwork.uiImage(named: spec.outfit.assetName) {
                    let t = clampedProgress
                    // Perspective easing: smaller & higher as the walker approaches the crest
                    let startY = geo.size.height * (isWide ? 0.88 : 0.84)
                    let endY = geo.size.height * (crestV + 0.04)
                    let walkerY = startY + (endY - startY) * pow(t, 0.85)
                    let baseHeight = min(geo.size.width, geo.size.height) * (isWide ? 0.30 : 0.28)
                    let scale = 1.0 - 0.54 * pow(t, 0.85)
                    let bob: CGFloat = gentleFloat ? -3.0 : 2.0

                    Image(uiImage: walkerImg)
                        .resizable()
                        .scaledToFit()
                        .frame(height: baseHeight * scale)
                        .position(x: geo.size.width * 0.5, y: walkerY + bob)
                        .colorMultiply(worldMultiplyColor(for: spec.palette))
                        .animation(.easeOut(duration: 0.7), value: clampedProgress)
                }

                // 5. Foreground framing foliage
                if let fgImg = TrechoArtwork.uiImage(named: frameName) {
                    Image(uiImage: fgImg)
                        .resizable()
                        .scaledToFill()
                        .frame(width: geo.size.width, height: geo.size.height)
                        .clipped()
                        .colorMultiply(worldMultiplyColor(for: spec.palette))
                        .allowsHitTesting(false)
                }

                // 6. Optional soft paper scrims for legibility
                if showTopScrim {
                    VStack(spacing: 0) {
                        LinearGradient(
                            colors: [
                                TrechoColors.paperCanvas.opacity(0.92),
                                TrechoColors.paperCanvas.opacity(0.70),
                                TrechoColors.paperCanvas.opacity(0.0)
                            ],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                        .frame(height: geo.size.height * 0.42)
                        Spacer()
                    }
                    .allowsHitTesting(false)
                }

                if showBottomScrim {
                    VStack(spacing: 0) {
                        Spacer()
                        LinearGradient(
                            colors: [
                                Color.black.opacity(0.0),
                                Color.black.opacity(0.28),
                                Color.black.opacity(0.55)
                            ],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                        .frame(height: geo.size.height * 0.34)
                    }
                    .allowsHitTesting(false)
                }
            }
            .onAppear {
                withAnimation(.easeInOut(duration: 2.2).repeatForever(autoreverses: true)) {
                    gentleFloat = true
                }
            }
        }
    }

    private func worldMultiplyColor(for palette: ScenePaletteTone) -> Color {
        switch palette {
        case .crispDaylight: return .white
        case .warmOchre: return Color(red: 1.0, green: 0.94, blue: 0.84)
        case .roseTwilight: return Color(red: 1.0, green: 0.89, blue: 0.92)
        case .sageMist: return Color(red: 0.90, green: 0.94, blue: 0.94)
        case .moonlitSlate: return Color(red: 0.64, green: 0.72, blue: 0.88)
        }
    }

    private func worldSaturation(for palette: ScenePaletteTone) -> Double {
        switch palette {
        case .crispDaylight: return 1.0
        case .warmOchre: return 1.05
        case .roseTwilight: return 0.96
        case .sageMist: return 0.78
        case .moonlitSlate: return 0.72
        }
    }

    private func worldBrightness(for palette: ScenePaletteTone) -> Double {
        switch palette {
        case .moonlitSlate: return -0.08
        default: return 0.0
        }
    }

    private func skyTintColor(for palette: ScenePaletteTone) -> Color {
        switch palette {
        case .crispDaylight: return .clear
        case .warmOchre: return Color(hex: 0xFFB86B, alpha: 0.12)
        case .roseTwilight: return Color(hex: 0xF39C8B, alpha: 0.16)
        case .sageMist: return Color(hex: 0xC8DCD9, alpha: 0.20)
        case .moonlitSlate: return Color(hex: 0x132438, alpha: 0.30)
        }
    }
}

private struct CelestialSkyOverlay: View {
    let moonPhase: Double
    let isWaxing: Bool
    let seed: UInt64

    var body: some View {
        Canvas { context, size in
            // Subtle stars in the upper 35% sky band
            var s = seed
            for _ in 0..<24 {
                s = s &* 6364136223846793005 &+ 1
                let x = CGFloat(Double((s >> 16) & 0xFFFF) / 65535.0) * size.width
                s = s &* 6364136223846793005 &+ 1
                let y = CGFloat(Double((s >> 16) & 0xFFFF) / 65535.0) * (size.height * 0.32)
                let r: CGFloat = (s & 3 == 0) ? 1.8 : 1.1
                let rect = CGRect(x: x, y: y, width: r * 2, height: r * 2)
                context.fill(Path(ellipseIn: rect), with: .color(Color(hex: 0xFFF7E2, alpha: 0.72)))
            }

            // Soft glowing moon reflecting the real offline synodic phase
            let moonR: CGFloat = 14
            let moonCenter = CGPoint(x: size.width * 0.80, y: size.height * 0.16)
            let moonRect = CGRect(
                x: moonCenter.x - moonR,
                y: moonCenter.y - moonR,
                width: moonR * 2,
                height: moonR * 2
            )
            let glowRect = moonRect.insetBy(dx: -8, dy: -8)
            context.fill(Path(ellipseIn: glowRect), with: .color(Color(hex: 0xFFF4D6, alpha: 0.16)))
            context.fill(Path(ellipseIn: moonRect), with: .color(Color(hex: 0xFFF4D6, alpha: 0.92)))

            // Shadow disk for crescent/gibbous phase
            if moonPhase < 0.92 {
                let shift = CGFloat(moonPhase) * moonR * 1.65 * (isWaxing ? -1 : 1)
                let shadowRect = moonRect.offsetBy(dx: shift, dy: 0)
                context.fill(Path(ellipseIn: shadowRect), with: .color(Color(hex: 0x1A2C42, alpha: 0.82)))
            }
        }
    }
}
