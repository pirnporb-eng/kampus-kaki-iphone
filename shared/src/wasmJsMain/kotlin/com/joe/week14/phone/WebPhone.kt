@file:OptIn(ExperimentalWasmJsInterop::class)

package com.joe.week14.phone

import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind
import kotlin.js.ExperimentalWasmJsInterop

// What the browser has in place of the iPhone's files, internet and notifications.

private fun readItem(name: String): String? = js("localStorage.getItem(name)")
private fun writeItem(name: String, text: String): Unit = js("localStorage.setItem(name, text)")
private fun removeItem(name: String): Unit = js("localStorage.removeItem(name)")
private fun newRandomText(): String = js("Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')")

/** Saves the small text files in the browser's own storage for this website. */
class WebFiles : Files {
    override fun read(name: String): String? = readItem("file/$name")
    override fun write(name: String, text: String) = writeItem("file/$name", text)
    override fun delete(name: String) = removeItem("file/$name")
}

/** A website cannot plan reminders by itself. That needs a server, which is not made yet. */
class WebNotifications : PhoneNotifications {
    override suspend fun askPermission() = Unit
    override suspend fun areAllowed(): Boolean = true
    override fun plan(reminders: List<PlannedReminder>) = Unit
    override fun showSoon(reminders: List<PlannedReminder>, seconds: Int) = Unit
    override fun removeShown(kind: ReminderKind?) = Unit
    override suspend fun findProblems() = listOf(PhoneProblem("Reminders do not work in the web app yet."))
}

/** Not used until sign-in is added. */
class NoWeb : Web {
    override suspend fun send(method: String, address: String, headers: Map<String, String>, body: String?, followRedirects: Boolean): WebAnswer =
        throw NoAnswerException()
}

class NoSecrets : SecretStore {
    override fun load(): String? = null
    override fun save(secret: String?) = Unit
}

class NoSignInPage : SignInPage {
    override suspend fun open(address: String, returnScheme: String): String? = null
    override fun randomText(): String = newRandomText()
    override fun sha256(text: String): String = error("Sign-in is not made yet")
}
