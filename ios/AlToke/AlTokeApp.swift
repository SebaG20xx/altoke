import SwiftUI
import UIKit
import AlTokeShared

/// Las pantallas son las mismas de Android: vienen del módulo compartido en Compose Multiplatform.
struct PantallaCompartida: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

@main
struct AlTokeApp: App {
    var body: some Scene {
        WindowGroup {
            PantallaCompartida().ignoresSafeArea()
        }
    }
}
