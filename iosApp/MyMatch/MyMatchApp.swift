import SwiftUI
import Shared

/// Only the window: the screens, the hints and the link with Dota are in the common code, one with Android.
@main
struct MyMatchSwiftApp: App {
    var body: some Scene {
        WindowGroup {
            MyMatchView()
                // the common code keeps its own distance from the edges and from the keyboard
                .ignoresSafeArea(.all)
                .ignoresSafeArea(.keyboard)
        }
    }
}

private struct MyMatchView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MyMatchApp.shared.viewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
