import SwiftUI

enum SilkwormColors {
    static let mulberry = Color(red: 47 / 255, green: 107 / 255, blue: 79 / 255)
    static let mulberrySoft = Color(red: 213 / 255, green: 238 / 255, blue: 221 / 255)
    static let silkBackground = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 16 / 255, green: 21 / 255, blue: 18 / 255, alpha: 1)
            : UIColor(red: 246 / 255, green: 248 / 255, blue: 246 / 255, alpha: 1)
    })
    static let cardBackground = Color(UIColor { traits in
        traits.userInterfaceStyle == .dark
            ? UIColor(red: 24 / 255, green: 31 / 255, blue: 27 / 255, alpha: 1)
            : UIColor.white
    })
}
