import SwiftUI

/// A shop takes a small hop. Its striped awning trails the roof and settles a beat later.
struct StorefrontLoader: View {
    let elapsed: TimeInterval

    var body: some View {
        let phase = (elapsed / 2.2).truncatingRemainder(dividingBy: 1)
        let hop = jump(phase)
        let squash = pulse(phase, center: 0.065, radius: 0.065)
            + pulse(phase, center: 0.445, radius: 0.065)
        let stretch = 0.035 * hop - 0.073 * squash + 0.023 * pulse(phase, center: 0.54, radius: 0.065)

        Canvas { context, size in
            let scale = size.width / 200
            context.scaleBy(x: scale, y: scale)

            var shadow = context
            shadow.translateBy(x: 106, y: 158)
            shadow.scaleBy(x: 90 - 10 * hop, y: 23 - 5 * hop)
            shadow.fill(
                Path(ellipseIn: CGRect(x: -1, y: -1, width: 2, height: 2)),
                with: .radialGradient(
                    Gradient(colors: [.black.opacity(0.24 - 0.11 * hop), .clear]),
                    center: .zero, startRadius: 0, endRadius: 1
                )
            )

            sparkle(in: context, at: CGPoint(x: 16, y: 34), radius: 11 * pulse(phase, center: 0.23, radius: 0.17))
            sparkle(in: context, at: CGPoint(x: 159, y: 19), radius: 8 * pulse(phase, center: 0.34, radius: 0.16))

            context.translateBy(x: 100, y: 167 - 15 * hop)
            context.rotate(by: .degrees(-3.5 * hop))
            context.scaleBy(x: 1 - 0.55 * stretch, y: 1 + stretch)
            context.translateBy(x: -100, y: -167)

            let bounds = CGRect(x: 0, y: 0, width: 200, height: 200)
            context.draw(Image(.loaderShop), in: bounds)
            drawFace(in: context, phase: phase, hop: hop)

            // Hinge the awning along the sloped edge where it meets the roof.
            let swing = 0.30 * (hop - jump(phase - 0.055)) + 0.11 * pulse(phase, center: 0.53, radius: 0.08)
            context.translateBy(x: 25, y: 44)
            context.concatenate(CGAffineTransform(a: 1, b: -0.24 * swing, c: 0, d: 1 + swing, tx: 0, ty: 0))
            context.translateBy(x: -25, y: -44)
            context.draw(Image(.loaderAwning), in: bounds)
        }
    }

    private func jump(_ phase: Double) -> Double {
        let progress = min(1, max(0, (phase - 0.1) / 0.32))
        return 4 * progress * (1 - progress)
    }

    private func pulse(_ phase: Double, center: Double, radius: Double) -> Double {
        let distance = min(1, abs(phase - center) / radius)
        return 0.5 + 0.5 * cos(.pi * distance)
    }

    private func drawFace(in context: GraphicsContext, phase: Double, hop: Double) {
        var face = context
        face.translateBy(x: 87, y: 117 - 2 * hop)
        face.concatenate(CGAffineTransform(a: 1, b: 0.24, c: 0, d: 1, tx: 0, ty: 0))
        let blink = pulse(phase, center: 0.80, radius: 0.034)
        let height = 9 - 6.5 * blink
        for x in [-16.0, 16.0] {
            let eye = CGRect(x: x - 3.5, y: -height / 2, width: 7, height: height)
            face.fill(Path(ellipseIn: eye), with: .color(.white))
            let cheek = CGRect(x: x * 1.38 - 4, y: 6, width: 8, height: 3.8)
            face.fill(Path(ellipseIn: cheek), with: .color(.orange))
        }
        var smile = Path()
        smile.move(to: CGPoint(x: -5, y: 4))
        smile.addQuadCurve(to: CGPoint(x: 5, y: 4), control: CGPoint(x: 0, y: 10 + 3 * hop))
        face.stroke(smile, with: .color(.white), style: StrokeStyle(lineWidth: 2.8, lineCap: .round))
    }

    private func sparkle(in context: GraphicsContext, at center: CGPoint, radius: Double) {
        guard radius > 0 else { return }
        var star = context
        star.translateBy(x: center.x, y: center.y)
        star.scaleBy(x: radius, y: radius)
        var path = Path()
        path.move(to: CGPoint(x: 0, y: -1))
        for point in [CGPoint(x: 0.8, y: 0), CGPoint(x: 0, y: 1), CGPoint(x: -0.8, y: 0), CGPoint(x: 0, y: -1)] {
            path.addQuadCurve(to: point, control: .zero)
        }
        star.fill(path, with: .color(.orange))
    }
}
