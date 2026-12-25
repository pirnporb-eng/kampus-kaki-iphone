package com.joe.week14

import com.joe.week14.phone.Files
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.phone.NoAnswerException
import com.joe.week14.phone.Phone
import com.joe.week14.phone.PhoneNotifications
import com.joe.week14.phone.SecretStore
import com.joe.week14.phone.SignInPage
import com.joe.week14.phone.Web
import com.joe.week14.phone.WebAnswer
import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID

/** A phone that only exists in the computer's memory. */
class PretendPhone(firebase: FirebaseProject? = null, var googleAnswer: (String) -> String? = { null }) {

    val saved = mutableMapOf<String, String>()
    var secret: String? = null
    var planned = emptyList<PlannedReminder>()
    var hasInternet = true
    var requests = 0

    private val client = HttpClient.newHttpClient()

    val phone = Phone(
        files = object : Files {
            override fun read(name: String) = saved[name]
            override fun write(name: String, text: String) { saved[name] = text }
            override fun delete(name: String) { saved.remove(name) }
        },
        notifications = object : PhoneNotifications {
            override suspend fun askPermission() = Unit
            override suspend fun areAllowed() = true
            override fun plan(reminders: List<PlannedReminder>) { planned = reminders }
            override fun showSoon(reminders: List<PlannedReminder>, seconds: Int) = Unit
            override fun removeShown(kind: ReminderKind?) = Unit
            override suspend fun findProblems() = emptyList<PhoneProblem>()
        },
        web = object : Web {
            override suspend fun send(
                method: String, address: String, headers: Map<String, String>, body: String?, followRedirects: Boolean,
            ): WebAnswer {
                requests++
                if (!hasInternet) throw NoAnswerException()
                if ("generate_204" in address) return WebAnswer(204, "")
                val request = HttpRequest.newBuilder(URI(address))
                headers.forEach { (name, value) -> request.header(name, value) }
                request.method(method, if (body == null) HttpRequest.BodyPublishers.noBody() else HttpRequest.BodyPublishers.ofString(body))
                return withContext(Dispatchers.IO) {
                    try {
                        val answer = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
                        WebAnswer(answer.statusCode(), answer.body())
                    } catch (error: IOException) {
                        throw NoAnswerException()
                    }
                }
            }
        },
        secrets = object : SecretStore {
            override fun load() = secret
            override fun save(secret: String?) { this@PretendPhone.secret = secret }
        },
        signInPage = object : SignInPage {
            override suspend fun open(address: String, returnScheme: String) = googleAnswer(address)
            override fun randomText() = UUID.randomUUID().toString()
            override fun sha256(text: String): String = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))
        },
        firebase = firebase,
    )
}
