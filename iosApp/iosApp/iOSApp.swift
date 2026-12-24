import SwiftUI
import UserNotifications
import WidgetKit
import ComposeApp

private final class ForegroundNotificationDelegate: NSObject, UNUserNotificationCenterDelegate {
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound, .list])
    }
}

@main
struct iOSApp: App {
    private static let notificationDelegate = ForegroundNotificationDelegate()
    @Environment(\.scenePhase) private var scenePhase

    init() {
        UNUserNotificationCenter.current().delegate = Self.notificationDelegate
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
