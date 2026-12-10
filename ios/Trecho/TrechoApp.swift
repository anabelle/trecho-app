import SwiftUI

@main
struct TrechoApp: App {
    @StateObject private var store = TrechoStore.shared
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            Group {
                if store.state.onboardingCompleted {
                    HomeView(store: store)
                } else {
                    OnboardingView(store: store)
                }
            }
            .fullScreenCover(item: $store.pendingPauseApp) { app in
                PauseOverlayView(app: app, store: store)
            }
            .onOpenURL { url in
                store.handleIncomingURL(url)
            }
            .onChange(of: scenePhase) { _, newPhase in
                switch newPhase {
                case .active:
                    store.onAppBecameActive()
                case .background:
                    store.onAppMovedToBackground()
                default:
                    break
                }
            }
            .task {
                store.onAppBecameActive()
            }
        }
    }
}
