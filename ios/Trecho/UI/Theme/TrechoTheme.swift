import SwiftUI
import UIKit

enum TrechoColors {
    // Raw cotton paper + sumi ink + pine + ochre (matching Android Color.kt)
    static let paperCanvas = Color(hex: 0xF6F2EA)
    static let paperVellum = Color(hex: 0xFCFBF7)
    static let paperSubtle = Color(hex: 0xEFEAE0)
    static let sumiInk = Color(hex: 0x1D201D)
    static let graphiteInk = Color(hex: 0x5D615B)
    static let hairlineInk = Color(hex: 0xDDD6C9)

    static let pinePrimary = Color(hex: 0x2B4C3F)
    static let pineOnPrimary = Color(hex: 0xFCFBF7)
    static let pineWash = Color(hex: 0xDCE7DF)

    static let ochreAccent = Color(hex: 0xC67A3E)
    static let ochreWash = Color(hex: 0xF5E3CF)
    static let terracotta = Color(hex: 0xE46743)
    static let abetoInk = Color(hex: 0x161F1F)

    // Night / Dark mode
    static let nightCanvas = Color(hex: 0x131513)
    static let nightVellum = Color(hex: 0x1A1D1A)
    static let nightSubtle = Color(hex: 0x222622)
    static let nightInk = Color(hex: 0xEBE6DC)
    static let nightMuted = Color(hex: 0xA9A69D)
    static let nightHairline = Color(hex: 0x333732)
    static let nightSage = Color(hex: 0x9AC9B0)
    static let nightOchre = Color(hex: 0xDF9E63)

    static func canvas(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightCanvas : paperCanvas
    }

    static func vellum(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightVellum : paperVellum
    }

    static func subtle(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightSubtle : paperSubtle
    }

    static func ink(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightInk : sumiInk
    }

    static func muted(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightMuted : graphiteInk
    }

    static func hairline(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightHairline : hairlineInk
    }

    static func primary(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightSage : pinePrimary
    }

    static func onPrimary(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? Color(hex: 0x0F2B1F) : pineOnPrimary
    }

    static func ochre(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? nightOchre : ochreAccent
    }
}

enum TrechoFonts {
    static func display(_ size: CGFloat) -> Font {
        Font.custom("BricolageGrotesque-96ptExtraBold", size: size)
    }

    static func editorial(_ size: CGFloat, italic: Bool = false) -> Font {
        Font.custom(italic ? "Newsreader16pt-Italic" : "Newsreader16pt-Regular", size: size)
    }

    static func body(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        Font.custom("DMSans-9ptRegular", size: size).weight(weight)
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

/// Loads bundled `.webp` illustrations from `Bundle.main` (iOS 14+ native WebP support).
enum TrechoArtwork {
    static func uiImage(named name: String) -> UIImage? {
        if let url = Bundle.main.url(forResource: name, withExtension: "webp"),
           let data = try? Data(contentsOf: url),
           let image = UIImage(data: data) {
            return image
        }
        return UIImage(named: name)
    }
}

func formatSteps(_ count: Int) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .decimal
    return formatter.string(from: NSNumber(value: count)) ?? "\(count)"
}
