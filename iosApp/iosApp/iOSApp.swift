import SwiftUI
import WidgetKit
import ComposeApp

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase

    init() {
        IosWidgetSnapshotKt.registerIosWidgetReloadHandler {
            WidgetCenter.shared.reloadTimelines(ofKind: "CqustCourseWidget")
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onChange(of: scenePhase) { newPhase in
                    if newPhase == .active {
                        MainViewControllerKt.onAppForeground()
                    }
                }
        }
    }
}
