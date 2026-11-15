import SwiftUI
import UIKit
import SharedLogic

extension UIColor {
    convenience init(hex: UInt32, alpha: CGFloat = 1) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: alpha
        )
    }
}

extension Color {
    /// A colour that follows light/dark mode.
    static func dynamic(_ light: UInt32, _ dark: UInt32) -> Color {
        Color(UIColor { $0.userInterfaceStyle == .dark ? UIColor(hex: dark) : UIColor(hex: light) })
    }

    /// A colour that follows light/dark mode and, in dark mode, lightens on elevated surfaces such as sheets.
    static func dynamic(_ light: UInt32, dark: UInt32, darkElevated: UInt32) -> Color {
        Color(UIColor { traits in
            guard traits.userInterfaceStyle == .dark else { return UIColor(hex: light) }
            return UIColor(hex: traits.userInterfaceLevel == .elevated ? darkElevated : dark)
        })
    }
}

/// Design tokens from the Rolokith design (NFR-021, NFR-024).
enum Palette {
    static let ink = Color.dynamic(0x111114, 0xFFFFFF)
    static let secondary = Color.dynamic(0x3A3A40, 0xAEAEB2)
    static let muted = Color.dynamic(0x5E5E66, 0x98989F)
    static let background = Color.dynamic(0xF2F2F7, 0x000000)
    /// Solid sheet background, used when Reduce Transparency is on.
    static let sheet = Color.dynamic(0xF2F2F7, 0x1C1C1E)
    /// In dark mode, cards on a sheet are a step lighter than the sheet itself.
    static let card = Color.dynamic(0xFFFFFF, dark: 0x1C1C1E, darkElevated: 0x2C2C2E)
    static let accent = Color.dynamic(0xB8461B, 0xF0875A)
    static let accentSoft = Color.dynamic(0xFBE9E0, 0x3D2015)
    static let success = Color.dynamic(0x1F7A4D, 0x30D158)
    static let ring = Color.dynamic(0xB9B9C0, 0x636366)
    /// Text and icons on a filled `accent`, `ink` or `success` control. Dark mode uses dark text on the lifted fills.
    static let onFill = Color.dynamic(0xFFFFFF, 0x1C1C1E)
}

extension Tint {
    private var hex: (background: UInt32, foreground: UInt32, darkBackground: UInt32, darkForeground: UInt32) {
        switch self {
        case .peach: (0xFCE3D6, 0x8A3A12, 0x4A2416, 0xFFB892)
        case .sage: (0xDDEFE3, 0x1F5E3B, 0x173A27, 0x8EE0AE)
        case .sky: (0xDCE8FA, 0x1E4E8C, 0x16304F, 0x9CC3FF)
        case .lilac: (0xE9E1F8, 0x5B3A99, 0x2F2350, 0xC9B2FF)
        case .sand: (0xF3EBD6, 0x6B5317, 0x3A3016, 0xE6CF8E)
        case .rose: (0xF8DDE4, 0x8E2D4B, 0x4A1C2A, 0xFFA9C0)
        }
    }

    /// Light: pastel fill. Dark: deep fill.
    var background: Color { Color.dynamic(hex.background, hex.darkBackground) }

    /// Light: deep ink. Dark: light ink.
    var foreground: Color { Color.dynamic(hex.foreground, hex.darkForeground) }
}

/// Motion spec (NFR-001, NFR-010): critically damped springs, cross-fades under Reduce Motion.
enum Motion {
    static func standard(reduceMotion: Bool) -> Animation {
        reduceMotion ? .easeInOut(duration: 0.2) : .spring(response: 0.35, dampingFraction: 1.0)
    }

    static func transition(reduceMotion: Bool) -> AnyTransition {
        reduceMotion ? .opacity : .opacity.combined(with: .move(edge: .top))
    }
}

/// Press feedback on touch-down: scale 0.97 over 100 ms (NFR-004).
struct PressableStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.97 : 1)
            .animation(.easeOut(duration: 0.1), value: configuration.isPressed)
    }
}

extension ButtonStyle where Self == PressableStyle {
    static var pressable: PressableStyle { PressableStyle() }
}
