import SwiftUI

struct OnTheMoveLoader: View {
    let elapsed: TimeInterval

    var body: some View {
        let phase = (elapsed / 1.8).truncatingRemainder(dividingBy: 1)
        let lift = hop(phase)
        let parcelLift = hop(phase - 0.055)

        Canvas { context, size in
            let scale = size.width / 200
            context.scaleBy(x: scale, y: scale)
            drawRoad(in: context, phase: phase, lift: lift)

            // Rock the chassis around the axles. The parcel follows a beat later.
            context.translateBy(x: 102, y: 119 - 11 * lift)
            let lean = 0.034 * sin(phase * 4 * .pi) + 0.085 * (parcelLift - lift)
            context.rotate(by: .radians(lean))
            context.translateBy(x: -102, y: -119)
            context.draw(Image(.loaderVan), in: CGRect(x: 0, y: 0, width: 200, height: 200))
            drawEyes(in: context, phase: phase, lift: lift)

            let wheel = context.resolve(Image(.loaderWheel))
            for axle in [CGPoint(x: 55, y: 130), CGPoint(x: 106, y: 145)] {
                var tire = context
                tire.translateBy(x: axle.x, y: axle.y)
                tire.concatenate(CGAffineTransform(a: 1, b: 0.28, c: 0, d: 1, tx: 0, ty: 0))
                tire.draw(wheel, in: CGRect(x: -16, y: -20, width: 40, height: 40))
                tire.rotate(by: .degrees(phase * 1440))
                let highlight = CGRect(x: -2, y: -12, width: 4, height: 2)
                tire.fill(Path(roundedRect: highlight, cornerRadius: 1), with: .color(.white.opacity(0.48)))
            }

            context.translateBy(x: 80, y: 56 - 9 * parcelLift)
            context.rotate(by: .radians(-0.12 * parcelLift))
            context.draw(Image(.loaderParcel), in: CGRect(x: -22, y: -28, width: 50, height: 40))
        }
    }

    private func hop(_ phase: Double) -> Double {
        let t = min(1, max(0, (phase - 0.32) / 0.32))
        return 4 * t * (1 - t)
    }

    private func drawEyes(in context: GraphicsContext, phase: Double, lift: Double) {
        var face = context
        face.translateBy(x: 148, y: 91)
        face.concatenate(CGAffineTransform(a: 1, b: -0.44, c: 0, d: 1, tx: 0, ty: 0))
        let blink = max(0, 1 - abs(phase - 0.83) / 0.035)
        let height = 7 - 5 * max(blink, lift)
        for x in [-10.0, 10.0] {
            if lift > 0.55 {
                var arc = Path()
                arc.move(to: CGPoint(x: x - 3, y: 1))
                arc.addQuadCurve(to: CGPoint(x: x + 3, y: 1), control: CGPoint(x: x, y: -4 * lift))
                face.stroke(arc, with: .color(.white), style: StrokeStyle(lineWidth: 2.3, lineCap: .round))
            } else {
                let eye = CGRect(x: x - 2.5, y: -height / 2, width: 5, height: height)
                face.fill(Path(ellipseIn: eye), with: .color(.white))
            }
        }
    }

    private func drawRoad(in context: GraphicsContext, phase: Double, lift: Double) {
        var shadow = context
        shadow.translateBy(x: 105, y: 151)
        shadow.scaleBy(x: 78, y: 23)
        shadow.fill(
            Path(ellipseIn: CGRect(x: -1, y: -1, width: 2, height: 2)),
            with: .radialGradient(
                Gradient(colors: [.black.opacity(0.20 - 0.07 * lift), .clear]),
                center: .zero, startRadius: 0, endRadius: 1
            )
        )

        var road = context
        road.rotate(by: .degrees(16))
        for i in 0..<6 {
            let t = (2 * phase + Double(i) / 6).truncatingRemainder(dividingBy: 1)
            let y: Double = i.isMultiple(of: 2) ? 127 : 106
            let dash = CGRect(x: 210 - 174 * t, y: y, width: 16, height: 2.5)
            road.fill(Path(roundedRect: dash, cornerRadius: 1.25), with: .color(.secondary.opacity(0.3 * sin(.pi * t))))
        }
        for i in 0..<3 {
            let t = (3 * phase + Double(i) / 3).truncatingRemainder(dividingBy: 1)
            let radius = 7 * sin(.pi * t)
            let puff = CGRect(
                x: 45 - 37 * t - radius, y: 122 - 13 * t - 8 * t * t - radius,
                width: 2 * radius, height: 2 * radius
            )
            context.fill(Path(ellipseIn: puff), with: .color(.secondary.opacity(0.28)))
        }
        for i in 0..<2 {
            let t = (3 * phase + Double(i) * 0.46).truncatingRemainder(dividingBy: 1)
            let dash = CGRect(x: 56 - 24 * t, y: 65 + Double(i) * 12, width: 14 * sin(.pi * t), height: 3)
            road.fill(Path(roundedRect: dash, cornerRadius: 1.5), with: .color(.orange.opacity(0.8 * sin(.pi * t))))
        }
    }
}
