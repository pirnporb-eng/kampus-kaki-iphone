@file:OptIn(ExperimentalWasmJsInterop::class)

package com.joe.week14.phone

import com.joe.week14.json.JSONArray
import com.joe.week14.json.JSONObject
import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind
import com.joe.week14.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// These call reminders.js, which talks to the browser and the server
private fun isAllowed(): Boolean = js("window.kakiReminders.isAllowed()")
private fun findProblem(): String = js("window.kakiReminders.problem()")
private fun ask(onAnswer: () -> Unit): Unit = js("window.kakiReminders.ask().then(() => onAnswer(), () => onAnswer())")
private fun sendPlan(reminders: String): Unit = js("window.kakiReminders.plan(reminders)")
private fun sendTest(reminders: String): Unit = js("window.kakiReminders.test(reminders)")
private fun closeShown(kind: String?): Unit = js("{ window.kakiReminders.removeShown(kind ?? null); }")

/** The browser knows the time zone of the phone, so it turns a local time into the number that the server needs. */
private fun millisOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Double =
    js("new Date(year, month - 1, day, hour, minute).getTime()")

/** A website cannot plan reminders by itself. It gives them to our server, which sends them at the right time. */
class WebNotifications(private val scope: CoroutineScope) : PhoneNotifications {

    override val howItWorks = "Reminders come over the internet. The server looks every 15 minutes, so class and bus " +
        "reminders can come a little early and the others up to 30 minutes late. Open Kampus Kaki every few days, " +
        "so new reminders are added."

    override suspend fun askPermission(): Unit = suspendCancellableCoroutine { waiting -> ask { waiting.resume(Unit) } }
    override suspend fun areAllowed(): Boolean = isAllowed()
    override fun plan(reminders: List<PlannedReminder>) = sendPlan(toJson(reminders))
    override fun removeShown(kind: ReminderKind?) = closeShown(kind?.name)

    /** These also come from the server, so the test shows that the whole way works. */
    override fun showSoon(reminders: List<PlannedReminder>, seconds: Int) {
        scope.launch {
            delay(seconds.seconds)
            sendTest(toJson(reminders.map { it.copy(id = "test-${it.id}", title = "Test: ${it.title}") }))
        }
    }

    override suspend fun findProblems(): List<PhoneProblem> = when (findProblem()) {
        "" -> emptyList()
        "home-screen" -> listOf(PhoneProblem("Add Kampus Kaki to your Home Screen first, and open it from there."))
        "browser" -> listOf(PhoneProblem("This browser cannot show reminders."))
        "blocked" -> listOf(PhoneProblem("Notifications are blocked. Allow them for Kampus Kaki in the phone's Settings."))
        "off" -> listOf(PhoneProblem("Notifications are off for Kampus Kaki."))
        else -> listOf(PhoneProblem("The last reminders did not reach the server. Check your internet."))
    }

    private fun toJson(reminders: List<PlannedReminder>): String {
        val list = JSONArray()
        for (reminder in reminders) {
            list.put(
                JSONObject()
                    .put("id", reminder.id)
                    .put("kind", reminder.kind.name)
                    .put("at", millis(reminder.at))
                    .put("title", reminder.title)
                    .put("text", withoutCountdown(reminder.text)),
            )
        }
        return list.toString()
    }

    private fun millis(at: LocalDateTime): Long =
        millisOf(at.year, at.month.ordinal + 1, at.day, at.hour, at.minute).toLong()

    /** "Starts in 30 minutes, 10:00 AM" is wrong when it comes at another moment. "Starts at 10:00 AM" is always right. */
    private fun withoutCountdown(text: String): String = text.replace(Regex(" in (1 hour|\\d+ minutes?), "), " at ")
}
