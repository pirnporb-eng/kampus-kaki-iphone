package com.joe.week14

import androidx.compose.runtime.getValue
import androidx.compose.ui.window.ComposeUIViewController
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.phone.IosFiles
import com.joe.week14.phone.IosNotifications
import com.joe.week14.phone.IosSecretStore
import com.joe.week14.phone.IosSignInPage
import com.joe.week14.phone.IosWeb
import com.joe.week14.phone.Phone
import com.joe.week14.ui.StatusBar
import com.joe.week14.ui.Week14App
import com.joe.week14.ui.Week14Theme
import kotlinx.coroutines.MainScope
import platform.Foundation.NSBundle
import platform.Foundation.NSDictionary
import platform.Foundation.NSURL
import platform.Foundation.dictionaryWithContentsOfFile
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenNotificationSettingsURLString
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow

/** The door between the small Swift part (iosApp) and all the Kotlin code. */
class IosApp(window: () -> UIWindow) {

    private val model = AppModel(
        Phone(
            files = IosFiles(),
            notifications = IosNotifications(),
            web = IosWeb(),
            secrets = IosSecretStore(),
            signInPage = IosSignInPage(window),
            firebase = readFirebaseProject(),
        ),
        MainScope(),
    )

    val areStatusBarIconsWhite: Boolean get() = StatusBar.areIconsWhite

    fun screens(): UIViewController = ComposeUIViewController {
        Week14Theme(model.data.look, model.background) {
            Week14App(viewModel = model, onOpenNotificationSettings = ::openSettings)
        }
    }

    fun onStatusBarChange(listener: () -> Unit) {
        StatusBar.onChange = listener
    }

    fun onAppOpened() = model.onAppOpened()

    fun onAppLeft() = model.onAppLeft()

    /** The iPhone wakes the app up for this once in a while, so the reminders do not run out. */
    fun planReminders() = model.planReminders()
}

/** The app's page for notifications in the iPhone's Settings. */
private fun openSettings() {
    val page = NSURL.URLWithString(UIApplicationOpenNotificationSettingsURLString) ?: return
    UIApplication.sharedApplication.openURL(page, emptyMap<Any?, Any>(), null)
}

/** Reads GoogleService-Info.plist. Null when the app was built without it. */
private fun readFirebaseProject(): FirebaseProject? {
    val path = NSBundle.mainBundle.pathForResource("GoogleService-Info", "plist") ?: return null
    val values = NSDictionary.dictionaryWithContentsOfFile(path) ?: return null
    return FirebaseProject(
        projectId = values["PROJECT_ID"] as? String ?: return null,
        apiKey = values["API_KEY"] as? String ?: return null,
        clientId = values["CLIENT_ID"] as? String ?: return null,
        returnScheme = values["REVERSED_CLIENT_ID"] as? String ?: return null,
        bundleId = values["BUNDLE_ID"] as? String ?: return null,
    )
}
