// Prints the window number of the game client's largest window, for `screencapture -l`.
import CoreGraphics

let windows = CGWindowListCopyWindowInfo([.optionAll, .excludeDesktopElements], kCGNullWindowID) as? [[String: Any]] ?? []
let game = windows
    .filter { $0[kCGWindowOwnerName as String] as? String == "java" && $0[kCGWindowLayer as String] as? Int == 0 }
    .max { area($0) < area($1) }
if let number = game?[kCGWindowNumber as String] as? Int { print(number) }

func area(_ window: [String: Any]) -> Double {
    let bounds = window[kCGWindowBounds as String] as? [String: Double] ?? [:]
    return (bounds["Width"] ?? 0) * (bounds["Height"] ?? 0)
}
