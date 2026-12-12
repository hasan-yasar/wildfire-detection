// Mock Flask için test kareleri üretir: Ferit'in panelinin ekran kaydından (2×2 ızgara, 1910×1010)
// her kameranın bölgesini kırpar, 640×360 JPEG olarak kaydeder (saniyede 10 kare).
// GEÇİCİ: gerçek yayın 14. adımda Ferit'in bulut adresinden gelecek. Kareler repoya girmez (.gitignore).
//
// Çalıştır:  swift extract_mock_frames.swift VIDEO_YOLU mock_frames
import AVFoundation
import CoreGraphics
import ImageIO
import UniformTypeIdentifiers

let fps = 10.0
let outWidth = 640, outHeight = 360

// Kayıttaki kamera bölgeleri (piksel, sol üst köşe başlangıç). Üstteki yeşil durum şeridi Ferit'in
// karesinin parçası, dahil. Kamera 3 ve 4'ün altı ekran dışında kaldığı için ortadan 16:9 kırpılıyor.
let regions: [Int: CGRect] = [
    1: CGRect(x: 341, y: 176, width: 760, height: 427),
    2: CGRect(x: 1119, y: 176, width: 758, height: 427),
    3: CGRect(x: 420, y: 656, width: 603, height: 339),
    4: CGRect(x: 1196, y: 655, width: 603, height: 339),
]

let args = CommandLine.arguments
guard args.count == 3 else {
    print("Usage: swift extract_mock_frames.swift VIDEO_PATH OUTPUT_DIR")
    exit(1)
}
let asset = AVURLAsset(url: URL(fileURLWithPath: args[1]))
let outDir = URL(fileURLWithPath: args[2])
let generator = AVAssetImageGenerator(asset: asset)
generator.appliesPreferredTrackTransform = true
generator.requestedTimeToleranceBefore = .zero
generator.requestedTimeToleranceAfter = .zero

let duration = CMTimeGetSeconds(asset.duration)
let frameCount = Int(duration * fps)

for id in regions.keys {
    try FileManager.default.createDirectory(at: outDir.appendingPathComponent("cam\(id)"),
                                            withIntermediateDirectories: true)
}

/// Kırpılmış bölgeyi 640×360'a ölçekleyip JPEG olarak yazar
func writeJpeg(_ image: CGImage, to url: URL) {
    let ctx = CGContext(data: nil, width: outWidth, height: outHeight, bitsPerComponent: 8, bytesPerRow: 0,
                        space: CGColorSpaceCreateDeviceRGB(),
                        bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
    ctx.interpolationQuality = .high
    ctx.draw(image, in: CGRect(x: 0, y: 0, width: outWidth, height: outHeight))
    let dest = CGImageDestinationCreateWithURL(url as CFURL, UTType.jpeg.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, ctx.makeImage()!, [kCGImageDestinationLossyCompressionQuality: 0.75] as CFDictionary)
    CGImageDestinationFinalize(dest)
}

for i in 0..<frameCount {
    let time = CMTime(seconds: Double(i) / fps, preferredTimescale: 600)
    let frame = try generator.copyCGImage(at: time, actualTime: nil)
    for (id, rect) in regions {
        let name = String(format: "cam%d/%04d.jpg", id, i)
        writeJpeg(frame.cropping(to: rect)!, to: outDir.appendingPathComponent(name))
    }
}
print("Wrote \(frameCount) frames per camera to \(outDir.path)")
