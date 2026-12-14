import SwiftUI

/// Four rounded corner brackets of the scanner viewfinder (prototype `svg.focus`, 264×170 viewBox),
/// scaled to the frame it is drawn in. Stroke it.
nonisolated struct ViewfinderBracketsShape: Shape {
    func path(in rect: CGRect) -> Path {
        let sx = rect.width / 264
        let sy = rect.height / 170

        func point(_ x: Double, _ y: Double) -> CGPoint {
            CGPoint(x: rect.minX + x * sx, y: rect.minY + y * sy)
        }

        var path = Path()

        path.move(to: point(3, 32))
        path.addLine(to: point(3, 16))
        path.addQuadCurve(to: point(16, 3), control: point(3, 3))
        path.addLine(to: point(44, 3))

        path.move(to: point(220, 3))
        path.addLine(to: point(248, 3))
        path.addQuadCurve(to: point(261, 16), control: point(261, 3))
        path.addLine(to: point(261, 32))

        path.move(to: point(261, 138))
        path.addLine(to: point(261, 154))
        path.addQuadCurve(to: point(248, 167), control: point(261, 167))
        path.addLine(to: point(220, 167))

        path.move(to: point(44, 167))
        path.addLine(to: point(16, 167))
        path.addQuadCurve(to: point(3, 154), control: point(3, 167))
        path.addLine(to: point(3, 138))

        return path
    }
}

#Preview {
    ViewfinderBracketsShape()
        .stroke(.black, style: StrokeStyle(lineWidth: 4, lineCap: .round))
        .frame(width: 264, height: 170)
        .padding()
}
