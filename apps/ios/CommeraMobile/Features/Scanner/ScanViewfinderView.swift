import AVFoundation
import CoreML
import PhotosUI
import SwiftUI
import Vision
import VisionKit

struct ScanViewfinderView: View {
    let onCode: (String) -> Void

    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.openURL) private var openURL
    @State private var cameraReady = false
    @State private var permissionDenied = false
    @State private var photo: PhotosPickerItem?
    @State private var choosingPhoto = false
    @State private var photoError: String?
    @State private var code = ""
    @FocusState private var typing: Bool

    var body: some View {
        VStack(spacing: CommeraTheme.Spacing.lg) {
            if photo != nil {
                CommeraLoadingView(title: "Reading barcode")
            } else {
                if cameraReady {
                    viewfinder
                } else {
                    cameraFallback
                }
                Button {
                    typing = false
                    choosingPhoto = true
                } label: {
                    Label("Scan from photo", systemImage: "photo")
                        .font(.headline)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(CommeraTheme.Colors.tint, in: .capsule)
                }
                .tint(CommeraTheme.Colors.brand)

                if let photoError {
                    Text(photoError)
                        .font(.subheadline)
                        .foregroundStyle(CommeraTheme.Colors.bad)
                }

                manualEntry
            }
        }
        .photosPicker(isPresented: $choosingPhoto, selection: $photo, matching: .images)
        .task(id: photo) {
            guard let photo else { return }
            await read(photo)
        }
        .task(id: scenePhase) {
            guard scenePhase == .active, DataScannerViewController.isSupported else { return }
            if AVCaptureDevice.authorizationStatus(for: .video) == .notDetermined {
                _ = await AVCaptureDevice.requestAccess(for: .video)
            }
            guard !Task.isCancelled else { return }
            let status = AVCaptureDevice.authorizationStatus(for: .video)
            permissionDenied = status == .denied
            cameraReady = status == .authorized && DataScannerViewController.isAvailable
        }
    }

    private var viewfinder: some View {
        ZStack {
            Color.black
            if typing {
                Button("Resume camera", systemImage: "camera") { typing = false }
                    .foregroundStyle(.white)
                    .frame(minHeight: 44)
            } else if scenePhase == .active && !choosingPhoto {
                BarcodeCamera(onCode: onCode, onUnavailable: { cameraReady = false })
            }
            ViewfinderBracketsShape()
                .stroke(.white, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                .frame(maxWidth: 280)
                .frame(height: 160)
                .padding(.horizontal, 24)
                .allowsHitTesting(false)
                .accessibilityHidden(true)
        }
        .frame(height: 280)
        .overlay(alignment: .bottom) {
            Text("Center the barcode in the frame")
                .font(.subheadline.weight(.medium))
                .foregroundStyle(.white)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(.black.opacity(0.6), in: .capsule)
                .padding(.bottom, 14)
        }
        .clipShape(.rect(cornerRadius: 22))
    }

    private var cameraFallback: some View {
        VStack(spacing: CommeraTheme.Spacing.sm) {
            Image(systemName: "barcode.viewfinder")
                .font(.system(size: 48))
                .foregroundStyle(CommeraTheme.Colors.brand)
                .accessibilityHidden(true)
            Text(permissionDenied ? "Camera access is off" : "Camera scanning unavailable")
                .font(.headline)
            if permissionDenied {
                Button("Open Settings") {
                    if let settings = URL(string: UIApplication.openSettingsURLString) { openURL(settings) }
                }
                .frame(minHeight: 44)
            } else {
                Text("Choose a photo of a barcode or enter the code below.")
                    .font(.subheadline)
                    .foregroundStyle(CommeraTheme.Colors.sub)
            }
        }
        .multilineTextAlignment(.center)
        .padding(24)
        .frame(maxWidth: .infinity)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 22))
    }

    private var manualEntry: some View {
        VStack(alignment: .leading, spacing: CommeraTheme.Spacing.md) {
            Text("Enter barcode or item code")
                .font(.headline)
            HStack {
                Image(.commeraIconBarcode)
                    .resizable()
                    .scaledToFit()
                    .frame(width: 22, height: 22)
                    .foregroundStyle(CommeraTheme.Colors.sub)
                    .accessibilityHidden(true)
                TextField("Barcode or item code", text: $code)
                    .focused($typing)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.search)
                    .onSubmit(find)
                    .frame(minHeight: 50)
            }
            .padding(.horizontal, 14)
            .background(CommeraTheme.Colors.light, in: .rect(cornerRadius: 14))
            PrimaryCapsuleButton(title: "Find variant", action: find)
                .disabled(trimmedCode.isEmpty)
                .opacity(trimmedCode.isEmpty ? 0.45 : 1)
        }
        .padding(CommeraTheme.Spacing.lg)
        .background(CommeraTheme.Colors.paper, in: .rect(cornerRadius: 22))
    }

    private var trimmedCode: String {
        code.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func find() {
        guard !trimmedCode.isEmpty else { return }
        onCode(trimmedCode)
    }

    private func read(_ photo: PhotosPickerItem) async {
        defer { self.photo = nil }
        do {
            guard let data = try await photo.loadTransferable(type: Data.self) else {
                throw CocoaError(.fileReadCorruptFile)
            }
            let values = try await Self.barcodes(in: data)
            guard !Task.isCancelled else { return }
            if values.count == 1, let value = values.first {
                onCode(value)
            } else {
                photoError = values.isEmpty
                    ? "No barcode found. Try a clearer photo."
                    : "Several barcodes found. Crop the photo to one label."
            }
        } catch {
            photoError = "Couldn’t read that photo. Try another image."
        }
    }

    @concurrent
    private static func barcodes(in data: Data) async throws -> Set<String> {
        let request = VNDetectBarcodesRequest()
        #if targetEnvironment(simulator)
        // On the iOS 18 simulator, only the earlier CPU detector recognizes linear labels.
        if VNDetectBarcodesRequest.supportedRevisions.contains(2) { request.revision = 2 }
        for case .cpu(let cpu) in MLComputeDevice.allComputeDevices {
            request.setComputeDevice(.cpu(cpu), for: .main)
        }
        #endif
        try VNImageRequestHandler(data: data).perform([request])
        return Set((request.results ?? []).compactMap(\.payloadStringValue).filter { !$0.isEmpty })
    }
}
