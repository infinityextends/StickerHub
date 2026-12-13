import SwiftUI

/// Warm Light-First Design System matching Section 9.1 (WCAG AA verified).
public enum StickerHubColors {
    public static let surfaceCanvas = Color(hex: 0xFAF9F6)
    public static let surfaceCard = Color(hex: 0xFFFFFF)
    public static let surfaceSubtle = Color(hex: 0xF2EFE9)
    public static let borderHairline = Color(hex: 0xE6E2D8)

    public static let textPrimary = Color(hex: 0x1F1E1C)
    public static let textSecondary = Color(hex: 0x5C5852)
    public static let textMuted = Color(hex: 0x8A847C)

    public static let accentPrimary = Color(hex: 0xC86A4B)
    public static let accentPrimaryButton = Color(hex: 0xB85A3B) // 4.6:1 AA with #FFFFFF
    public static let accentSoft = Color(hex: 0xF6E8E2)
    public static let accentSecondary = Color(hex: 0x5B6B8A)

    public static let semanticSuccess = Color(hex: 0x2E7D5B)
    public static let semanticWarning = Color(hex: 0xB26A00)
    public static let semanticDanger = Color(hex: 0xC0392B)
}

public extension Color {
    init(hex: UInt32, opacity: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: opacity)
    }
}
