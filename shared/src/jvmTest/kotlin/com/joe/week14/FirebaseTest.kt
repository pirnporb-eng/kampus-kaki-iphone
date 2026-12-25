package com.joe.week14

import com.joe.week14.data.AppData
import com.joe.week14.data.Semester
import com.joe.week14.data.Deadline
import com.joe.week14.data.DeadlineType
import com.joe.week14.json.JSONObject
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.sync.SyncStatus
import com.joe.week14.sync.valuesIn
import com.joe.week14.time.DayOfWeek
import com.joe.week14.time.LocalDate
import com.joe.week14.time.LocalDateTime
import com.joe.week14.time.now
import com.joe.week14.time.previousOrSame
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.net.InetSocketAddress
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Signs in and syncs with Google's own pretend Firebase, with the app's real rules (firestore.rules).
 * It only runs when that is started first, with FIREBASE_EMULATOR=1.
 */
class FirebaseTest {

    private val isReady = System.getenv("FIREBASE_EMULATOR") == "1"
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher() // the app also has one main thread
    private val scope = CoroutineScope(main)
    private val email = "student-${UUID.randomUUID()}@example.com"
    private var challenge = ""

    /** Pretends to be Google: checks the code and gives a note that the pretend Firebase accepts. */
    private val google = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/token") { exchange ->
            val form = valuesIn("?" + exchange.requestBody.readBytes().decodeToString())
            val sum = MessageDigest.getInstance("SHA-256").digest(form["code_verifier"].orEmpty().toByteArray())
            val isRight = form["code"] == "good" && Base64.getUrlEncoder().withoutPadding().encodeToString(sum) == challenge
            val note = JSONObject().put("sub", email).put("email", email).put("email_verified", true).put("name", "Test Student")
            val body = (if (isRight) JSONObject().put("id_token", note.toString()) else JSONObject().put("error", "invalid_grant")).toString().toByteArray()
            exchange.sendResponseHeaders(if (isRight) 200 else 400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }

    private val project = FirebaseProject(
        projectId = "demo-kaki", apiKey = "pretend", clientId = "pretend-client", returnScheme = "pretend.scheme",
        bundleId = "com.joe.week14",
        authAddress = "http://127.0.0.1:9099/identitytoolkit.googleapis.com",
        tokenAddress = "http://127.0.0.1:9099/securetoken.googleapis.com",
        databaseAddress = "http://127.0.0.1:8085",
        googleTokenAddress = "http://127.0.0.1:${google.address.port}/token",
    )

    private fun phone(code: String = "good") = PretendPhone(project) { address ->
        val question = valuesIn(address)
        challenge = question.getValue("code_challenge")
        "pretend.scheme:/signed-in?state=${question["state"]}&code=$code"
    }

    private suspend fun open(phone: PretendPhone) = withContext(main) { AppModel(phone.phone, scope) }

    private suspend fun waitUntil(what: String, isTrue: () -> Boolean) = try {
        withTimeout(8_000) { while (!withContext(main) { isTrue() }) delay(20) }
    } catch (error: Exception) {
        throw AssertionError("Never happened: $what", error)
    }

    private suspend fun AppModel.signInAndWait() {
        withContext(main) { signIn() }
        waitUntil("signed in and synced ($signInMessage, $syncStatus)") { !isSigningIn && syncStatus == SyncStatus.SYNCED }
    }

    private val semester = Semester(LocalDate.now().previousOrSame(DayOfWeek.MONDAY))
    private fun quiz(title: String) = Deadline(0, title, "MAT102", DeadlineType.QUIZ, LocalDateTime.now())

    private fun test(steps: suspend () -> Unit) {
        if (!isReady) return println("Skipped: the pretend Firebase is not running")
        try {
            runBlocking { steps() }
        } finally {
            scope.cancel()
            google.stop(0)
            main.close()
        }
    }

    @Test
    fun twoPhonesKeepTheSameData() = test {
        val first = open(phone())
        first.signInAndWait()
        assertEquals(email, first.email)
        assertEquals("Test Student", first.data.userName)
        withContext(main) {
            first.setSemester(semester)
            first.saveDeadline(quiz("From the first phone"))
        }
        waitUntil("saved online") { first.syncStatus == SyncStatus.SYNCED }

        val second = open(phone())
        second.signInAndWait()
        assertEquals(semester, second.data.semester)
        assertEquals(listOf("From the first phone"), second.data.deadlines.map { it.title })

        // Both change something at the same moment. Nothing may be lost.
        withContext(main) {
            first.saveDeadline(quiz("A"))
            second.saveDeadline(quiz("B"))
        }
        waitUntil("both synced") { first.syncStatus == SyncStatus.SYNCED && second.syncStatus == SyncStatus.SYNCED }
        withContext(main) { first.onAppOpened(); second.onAppOpened() }
        waitUntil("both have everything") {
            listOf(first, second).all { it.data.deadlines.map { d -> d.title }.toSet() == setOf("From the first phone", "A", "B") }
        }
    }

    @Test
    fun staysSignedInAndWorksWithoutInternet() = test {
        val phone = phone()
        val before = open(phone)
        before.signInAndWait()
        withContext(main) { before.setSemester(semester) }
        waitUntil("synced") { before.syncStatus == SyncStatus.SYNCED }

        // The app is closed and opened again: a new access key is needed, and there is no internet yet
        phone.hasInternet = false
        val after = open(phone)
        waitUntil("no internet") { after.syncStatus == SyncStatus.NO_INTERNET }
        assertEquals(semester, after.data.semester)
        withContext(main) { after.saveDeadline(quiz("Offline")) }
        phone.hasInternet = true
        withContext(main) { after.onAppOpened() }
        waitUntil("synced again") { after.syncStatus == SyncStatus.SYNCED }

        val other = open(phone())
        other.signInAndWait()
        assertEquals(listOf("Offline"), other.data.deadlines.map { it.title })
    }

    @Test
    fun signingOutPutsTheDataAway() = test {
        val phone = phone()
        val app = open(phone)
        app.signInAndWait()
        withContext(main) { app.setSemester(semester) }
        waitUntil("synced") { app.syncStatus == SyncStatus.SYNCED }
        withContext(main) { app.signOut() }
        assertNull(phone.secret)
        assertNull(app.data.semester)
        assertNull(app.email)
        app.signInAndWait()
        assertEquals(semester, app.data.semester)
    }

    @Test
    fun problemsGiveAMessage() = test {
        val wrongCode = open(phone(code = "bad"))
        withContext(main) { wrongCode.signIn() }
        waitUntil("message") { wrongCode.signInMessage != null }
        assertTrue("not accepted" in wrongCode.signInMessage!!)

        val closed = open(PretendPhone(project) { null })
        withContext(main) { closed.signIn() }
        waitUntil("message") { closed.signInMessage != null }
        assertTrue("cancelled" in closed.signInMessage!!)

        val trick = open(PretendPhone(project) { "pretend.scheme:/signed-in?state=wrong&code=good" })
        withContext(main) { trick.signIn() }
        waitUntil("message") { trick.signInMessage != null }
        assertNull(trick.email)

        val offline = open(phone().also { it.hasInternet = false })
        withContext(main) { offline.signIn() }
        waitUntil("message") { offline.signInMessage != null }
        assertTrue("internet" in offline.signInMessage!!)
    }

    @Test
    fun aNewerVersionIsNotTouched() = test {
        val phone = phone()
        val app = open(phone)
        app.signInAndWait()
        val userId = assertNotNull(phone.saved["open-account.txt"])
        // "owner" may do everything in the pretend Firebase
        val body = """{"fields":{"data":{"stringValue":"newer"},"format":{"integerValue":"99"}}}"""
        val address = "http://127.0.0.1:8085/v1/projects/demo-kaki/databases/(default)/documents/users/$userId"
        val request = HttpRequest.newBuilder(URI(address)).header("Authorization", "Bearer owner")
            .method("PATCH", HttpRequest.BodyPublishers.ofString(body)).build()
        assertEquals(200, HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode())
        withContext(main) { app.saveDeadline(quiz("Mine")) }
        waitUntil("too old") { app.syncStatus == SyncStatus.APP_TOO_OLD }
        assertEquals(listOf("Mine"), app.data.deadlines.map { it.title })
    }
}
