import SwiftUI
import VisionKit

/// VisionKit owns the capture session. Stop on the first result so a label held in
/// the frame cannot start another lookup while the user reviews the quantity.
struct BarcodeCamera: UIViewControllerRepresentable {
    let onCode: (String) -> Void
    let onUnavailable: () -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(camera: self)
    }

    func makeUIViewController(context: Context) -> DataScannerViewController {
        let scanner = DataScannerViewController(
            recognizedDataTypes: [.barcode()],
            recognizesMultipleItems: false,
            isGuidanceEnabled: false,
            isHighlightingEnabled: true
        )
        scanner.delegate = context.coordinator
        context.coordinator.start(scanner)
        return scanner
    }

    func updateUIViewController(_ scanner: DataScannerViewController, context: Context) {}

    static func dismantleUIViewController(_ scanner: DataScannerViewController, coordinator: Coordinator) {
        scanner.delegate = nil
        scanner.stopScanning()
    }

    final class Coordinator: NSObject, DataScannerViewControllerDelegate {
        let camera: BarcodeCamera

        init(camera: BarcodeCamera) {
            self.camera = camera
        }

        func start(_ scanner: DataScannerViewController) {
            Task { [weak scanner] in
                guard let scanner, scanner.delegate != nil else { return }
                do {
                    try scanner.startScanning()
                } catch {
                    camera.onUnavailable()
                }
            }
        }

        func dataScanner(
            _ dataScanner: DataScannerViewController,
            didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]
        ) {
            guard dataScanner.isScanning else { return }
            for case .barcode(let barcode) in addedItems {
                guard let code = barcode.payloadStringValue, !code.isEmpty else { continue }
                dataScanner.stopScanning()
                camera.onCode(code)
                return
            }
        }

        func dataScanner(
            _ dataScanner: DataScannerViewController,
            becameUnavailableWithError error: DataScannerViewController.ScanningUnavailable
        ) {
            camera.onUnavailable()
        }
    }
}
