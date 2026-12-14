import SwiftUI

/// White barcode label shown in the viewfinder (prototype `.barcode`): decorative bars derived from the
/// code, with the digits printed underneath.
struct BarcodeTagView: View {
    let code: String

    var body: some View {
        VStack(spacing: 4) {
            Canvas { context, size in
                let pattern = Self.barPattern(for: code)
                let unit = size.width / Double(max(1, pattern.reduce(0, +)))
                var x = 0.0
                for (index, width) in pattern.enumerated() {
                    let barWidth = unit * Double(width)
                    if index.isMultiple(of: 2) {
                        context.fill(Path(CGRect(x: x, y: 0, width: barWidth, height: size.height)), with: .color(.black))
                    }
                    x += barWidth
                }
            }
            .frame(width: 172, height: 62)

            Text(code)
                .font(.system(.body, design: .monospaced).weight(.medium))
                .tracking(4)
                .foregroundStyle(.black)
                .lineLimit(1)
                .minimumScaleFactor(0.6)
        }
        .padding(.horizontal, 16)
        .padding(.top, 14)
        .padding(.bottom, 8)
        .frame(width: 204)
        .background(.white, in: .rect(cornerRadius: 10))
        .shadow(color: .black.opacity(0.22), radius: 10, y: 4)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Barcode \(code)")
    }

    /// Alternating bar/space widths (bars at even indexes) with start and end guards.
    static func barPattern(for code: String) -> [Int] {
        var pattern = [1, 1, 1]
        for scalar in code.unicodeScalars {
            let value = Int(scalar.value)
            pattern += [value % 3 + 1, (value / 3) % 2 + 1, (value / 7) % 3 + 1, (value / 5) % 2 + 1]
        }
        pattern += [1, 1, 1]
        return pattern
    }
}

#Preview {
    BarcodeTagView(code: "8901003110")
        .rotationEffect(.degrees(-5))
        .padding(40)
        .background(.gray)
}
