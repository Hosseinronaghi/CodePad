import SwiftUI
import UniformTypeIdentifiers
import ComposeApp

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup { ComposeView().ignoresSafeArea() }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeCoordinator() -> Picker { Picker() }
    func makeUIViewController(context: Context) -> UIViewController {
        let host = IosMainKt.MainViewController()
        context.coordinator.attach(host)
        return host
    }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

final class Picker: NSObject, UIDocumentPickerDelegate {
    weak var host: UIViewController?
    let bridge = AppleFiles.shared
    var exporting = false
    var temporary: URL?
    var urls: [String: URL] = [:]
    func attach(_ controller: UIViewController) {
        host = controller
        let n = NotificationCenter.default
        n.addObserver(self, selector: #selector(openFile), name: Notification.Name("CodePadOpen"), object: nil)
        n.addObserver(self, selector: #selector(saveFile), name: Notification.Name("CodePadSave"), object: nil)
        n.addObserver(self, selector: #selector(stop), name: UIApplication.didEnterBackgroundNotification, object: nil)
    }
    deinit { NotificationCenter.default.removeObserver(self) }
    @objc func stop() { bridge.checkpoint() }
    func show(_ picker: UIDocumentPickerViewController) {
        guard let host = host, host.presentedViewController == nil else { cancel(); return }
        picker.delegate = self
        host.present(picker, animated: true)
    }
    @objc func openFile() {
        exporting = false
        show(UIDocumentPickerViewController(forOpeningContentTypes: [.data], asCopy: false))
    }
    @objc func saveFile() {
        exporting = true
        do {
            if let url = urls[bridge.path] {
                let access = url.startAccessingSecurityScopedResource()
                defer { if access { url.stopAccessingSecurityScopedResource() } }
                var coordinationError: NSError?
                var problem = "Write failed"
                NSFileCoordinator().coordinate(writingItemAt: url, options: .forReplacing, error: &coordinationError) { target in
                    do {
                        guard try Data(contentsOf: target) == Data(self.bridge.baseline.utf8) else {
                            problem = "Changed externally"; return
                        }
                        try Data(self.bridge.content.utf8).write(to: target, options: .atomic)
                        problem = ""
                    } catch { problem = error.localizedDescription }
                }
                if let e = coordinationError { throw e }
                bridge.finishSave(name: url.lastPathComponent, token: problem.isEmpty ? url.absoluteString : "", reason: problem)
                return
            }
            // An expired URL grant always requires a user-selected destination.
            let folder = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: false)
            temporary = folder
            let name = (bridge.pendingName as NSString).lastPathComponent
            guard !["", ".", ".."].contains(name) else { cancel(); return }
            let target = folder.appendingPathComponent(name)
            try Data(bridge.content.utf8).write(to: target, options: .atomic)
            show(UIDocumentPickerViewController(forExporting: [target], asCopy: true))
        } catch { cancel(error.localizedDescription) }
    }
    func clean() {
        if let folder = temporary { try? FileManager.default.removeItem(at: folder) }
        temporary = nil
    }
    func cancel(_ reason: String = "") {
        clean()
        if exporting { bridge.finishSave(name: "", token: "", reason: reason) }
        else { bridge.finishOpen(name: "", text: "", token: "") }
    }
    func documentPickerWasCancelled(_ controller: UIDocumentPickerViewController) { cancel() }
    func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt files: [URL]) {
        guard let url = files.first else { cancel(); return }
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        if exporting {
            clean()
            urls[url.absoluteString] = url
            bridge.finishSave(name: url.lastPathComponent, token: url.absoluteString, reason: "")
            return
        }
        let maxBytes = 8 * 1024 * 1024
        guard let size = try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize, size <= maxBytes,
              let data = try? Data(contentsOf: url), data.count <= maxBytes,
              let text = String(data: data, encoding: .utf8), !text.contains("\0") else { cancel(); return }
        urls[url.absoluteString] = url
        bridge.finishOpen(name: url.lastPathComponent, text: text, token: url.absoluteString)
    }
}
