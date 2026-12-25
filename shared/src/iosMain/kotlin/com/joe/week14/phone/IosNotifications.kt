package com.joe.week14.phone

import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSDateComponents
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSettingDisabled
import platform.UserNotifications.UNNotificationSettingEnabled
import platform.UserNotifications.UNNotificationSettings
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNNotificationTrigger
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

private const val PLANNED_IDS = "plannedReminderIds"

/** Gives the reminders to the iPhone, which shows them at the right time. */
class IosNotifications : PhoneNotifications {

    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private val memory = NSUserDefaults.standardUserDefaults

    override suspend fun askPermission() = suspendCancellableCoroutine { waiting ->
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ ->
            waiting.resume(Unit)
        }
    }

    private suspend fun settings(): UNNotificationSettings? = suspendCancellableCoroutine { waiting ->
        center.getNotificationSettingsWithCompletionHandler { waiting.resume(it) }
    }

    override suspend fun areAllowed(): Boolean = settings()?.authorizationStatus in listOf(
        UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral,
    )

    override fun plan(reminders: List<PlannedReminder>) {
        // Take away only the ones we planned before, so a test that is on its way still comes
        val oldIds = memory.stringArrayForKey(PLANNED_IDS).orEmpty()
        center.removePendingNotificationRequestsWithIdentifiers(oldIds)
        for (reminder in reminders) add(reminder.id, reminder, dateTrigger(reminder))
        memory.setObject(reminders.map { it.id }, PLANNED_IDS)
    }

    override fun showSoon(reminders: List<PlannedReminder>, seconds: Int) {
        for (reminder in reminders) {
            // The same reminder twice needs another id, or the second one replaces the first
            val trigger = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds.toDouble(), repeats = false)
            add("test-${reminder.id}", reminder, trigger, subtitle = "Test")
        }
    }

    override fun removeShown(kind: ReminderKind?) {
        if (kind == null) return center.removeAllDeliveredNotifications()
        center.getDeliveredNotificationsWithCompletionHandler { shown ->
            val ids = shown.orEmpty().map { (it as UNNotification).request }
                .filter { it.content.threadIdentifier == kind.name }
                .map { it.identifier }
            center.removeDeliveredNotificationsWithIdentifiers(ids)
        }
    }

    override suspend fun findProblems(): List<PhoneProblem> {
        if (!areAllowed()) return listOf(PhoneProblem("Notifications are off for Kampus Kaki."))
        val settings = settings() ?: return emptyList()
        val problems = mutableListOf<PhoneProblem>()
        if (settings.soundSetting == UNNotificationSettingDisabled) problems += PhoneProblem("The sound of reminders is off.")
        if (settings.lockScreenSetting == UNNotificationSettingDisabled) {
            problems += PhoneProblem("Reminders do not show on the Lock Screen.")
        }
        if (settings.alertSetting == UNNotificationSettingDisabled) {
            problems += PhoneProblem("Banners are off, so reminders do not pop up while you use the phone.")
        }
        if (settings.scheduledDeliverySetting == UNNotificationSettingEnabled) {
            problems += PhoneProblem("Reminders wait for the Scheduled Summary, so they can be late. Choose Immediate Delivery.")
        }
        return problems
    }

    private fun dateTrigger(reminder: PlannedReminder): UNNotificationTrigger {
        val parts = NSDateComponents()
        parts.year = reminder.at.year.toLong()
        parts.month = reminder.at.month.ordinal + 1L
        parts.day = reminder.at.day.toLong()
        parts.hour = reminder.at.hour.toLong()
        parts.minute = reminder.at.minute.toLong()
        parts.second = reminder.at.second.toLong()
        return UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(parts, repeats = false)
    }

    private fun add(id: String, reminder: PlannedReminder, trigger: UNNotificationTrigger, subtitle: String = "") {
        val content = UNMutableNotificationContent()
        content.setTitle(reminder.title)
        content.setSubtitle(subtitle)
        content.setBody(reminder.text)
        content.setSound(UNNotificationSound.defaultSound)
        content.setThreadIdentifier(reminder.kind.name) // the iPhone groups the same kind together
        center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, content, trigger), null)
    }
}
