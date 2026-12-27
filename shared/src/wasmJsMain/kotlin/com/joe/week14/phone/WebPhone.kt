@file:OptIn(ExperimentalWasmJsInterop::class)

package com.joe.week14.phone

import com.joe.week14.json.JSONObject
import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind
import com.joe.week14.sync.INTERNET_CHECK_ADDRESS
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.js.ExperimentalWasmJsInterop

// What the browser has in place of the iPhone's files, internet and notifications.

private fun readItem(name: String): String? = js("localStorage.getItem(name)")
private fun writeItem(name: String, text: String): Unit = js("localStorage.setItem(name, text)")
private fun removeItem(name: String): Unit = js("localStorage.removeItem(name)")
private fun newRandomText(): String = js("Array.from(crypto.getRandomValues(new Uint8Array(32)), b => b.toString(16).padStart(2, '0')).join('')")

private fun isOnline(): Boolean = js("navigator.onLine")
private fun goTo(address: String): Unit = js("window.location.assign(address)")
private fun pageAddress(): String = js("window.location.href")
private fun cleanAddress(): Unit = js("history.replaceState(null, '', window.location.pathname)")

private fun fetchText(
    method: String,
    address: String,
    headers: String,
    body: String?,
    onAnswer: (Int, String) -> Unit,
    onError: () -> Unit,
): Unit = js("""{
    fetch(address, {
        method: method, headers: JSON.parse(headers), body: body ?? undefined,
        cache: 'no-store', signal: AbortSignal.timeout(20000)
    }).then(async answer => onAnswer(answer.status, await answer.text())).catch(() => onError());
}""")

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

/** Sends questions to web addresses with the browser's own "fetch". Everything goes over https. */
class BrowserWeb : Web {
    override suspend fun send(
        method: String,
        address: String,
        headers: Map<String, String>,
        body: String?,
        followRedirects: Boolean,
    ): WebAnswer {
        // A browser may not open Google's test page, but it knows itself if there is a connection
        if (address == INTERNET_CHECK_ADDRESS) return if (isOnline()) WebAnswer(204, "") else throw NoAnswerException()

        val headerText = JSONObject().also { json -> headers.forEach { (name, value) -> json.put(name, value) } }.toString()
        return suspendCancellableCoroutine { waiting ->
            fetchText(
                method, address, headerText, body,
                onAnswer = { code, text -> if (waiting.isActive) waiting.resume(WebAnswer(code, text)) },
                onError = { if (waiting.isActive) waiting.resumeWithException(NoAnswerException()) },
            )
        }
    }
}

/** Only this website can read its own storage. A browser has no Keychain. */
class BrowserSecrets : SecretStore {
    override fun load(): String? = readItem("secret")
    override fun save(secret: String?) = if (secret == null) removeItem("secret") else writeItem("secret", secret)
}

/** Google's page takes the place of the app, and sends the student back to it. */
class BrowserSignInPage : SignInPage {
    override suspend fun open(address: String, returnScheme: String): String? {
        goTo(address)
        awaitCancellation() // the browser is leaving this page
    }

    override fun takeReturnAddress(): String? {
        val address = pageAddress()
        if ("state=" !in address.substringAfter('#', "")) return null
        cleanAddress() // Google's note must not stay in the address bar
        return address
    }

    override fun randomText(): String = newRandomText()
    override fun sha256(text: String): String = error("Only the iPhone app needs this")
}
