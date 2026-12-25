import BackgroundTasks
import Shared
import UIKit
import UserNotifications

// The small part of the app that must be written in Swift. It opens a window and puts the Kotlin screens in it.

private let planTask = "com.joe.week14.plan-reminders"

@main
class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {

    /// All the Kotlin code. It is made once, also when the iPhone starts the app without showing it.
    private(set) lazy var app = IosApp(window: {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.flatMap { $0.windows }.first { $0.isKeyWindow } ?? UIWindow()
    })

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        BGTaskScheduler.shared.register(forTaskWithIdentifier: planTask, using: .main) { [weak self] task in
            self?.app.planReminders()
            self?.askForWakeUp() // and again after this one
            task.setTaskCompleted(success: true)
        }
        return true
    }

    /// Asks the iPhone to wake the app up tomorrow, to plan more reminders. The iPhone decides if it does.
    func askForWakeUp() {
        let request = BGAppRefreshTaskRequest(identifier: planTask)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 24 * 60 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Without this, the iPhone hides reminders while the app is open.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }
}
