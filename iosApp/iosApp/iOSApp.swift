import SwiftUI
import UIKit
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

private final class ShortcutSceneDelegate: NSObject, UIWindowSceneDelegate {
    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        if let shortcutItem = connectionOptions.shortcutItem {
            MainViewControllerKt.handleIosShortcut(type: shortcutItem.type)
        }
    }

    func windowScene(
        _ windowScene: UIWindowScene,
        performActionFor shortcutItem: UIApplicationShortcutItem,
        completionHandler: @escaping (Bool) -> Void
    ) {
        MainViewControllerKt.handleIosShortcut(type: shortcutItem.type)
        completionHandler(true)
    }
}

private final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // 仅含小组件插件的 IPA 动态注册「桌面小组件」快捷项，纯净版保持隐藏
        if hasWidgetExtension() {
            application.shortcutItems = [
                UIApplicationShortcutItem(
                    type: "top.msfxp.schedule.shortcut.widgets",
                    localizedTitle: "桌面小组件",
                    localizedSubtitle: nil,
                    icon: UIApplicationShortcutIcon(systemImageName: "square.grid.2x2"),
                    userInfo: nil
                )
            ]
        } else {
            application.shortcutItems = []
        }
        return true
    }

    func application(
        _ application: UIApplication,
        configurationForConnecting connectingSceneSession: UISceneSession,
        options: UIScene.ConnectionOptions
    ) -> UISceneConfiguration {
        let config = UISceneConfiguration(name: nil, sessionRole: connectingSceneSession.role)
        config.delegateClass = ShortcutSceneDelegate.self
        return config
    }

    private func hasWidgetExtension() -> Bool {
        guard let plugInsURL = Bundle.main.builtInPlugInsURL,
              let entries = try? FileManager.default.contentsOfDirectory(
                  at: plugInsURL,
                  includingPropertiesForKeys: nil
              ) else {
            return false
        }
        return entries.contains { $0.pathExtension == "appex" }
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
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
