package com.joe.week14.sync

import com.joe.week14.json.JSONObject
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.phone.NoAnswerException
import com.joe.week14.phone.Phone
import com.joe.week14.phone.WebAnswer
import com.joe.week14.time.LocalDateTime
import com.joe.week14.time.now
import com.joe.week14.time.plusSeconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private const val TOO_SLOW = "Signing in took too long. Check your internet, then try again."
private const val WAIT_MS = 15_000L

/** Google or Firebase answered, but did not accept what we sent. */
class NotAcceptedException(message: String) : Exception(message)

/**
 * Signs the student in with Google, and then with Firebase. The app never sees the Google password.
 *
 * The app talks to Firebase through normal web addresses. Firebase's own iPhone library is not needed for this,
 * and the app also works when Sideloadly gives it another bundle id.
 */
class Account(private val phone: Phone) {

    /** What the phone remembers about the signed-in student. [refreshKey] is secret, so it is in the Keychain. */
    private class Session(val userId: String, val name: String?, val email: String?, val refreshKey: String)

    private val project: FirebaseProject? = phone.firebase
    private var session: Session? = if (project == null) null else loadSession()

    // Firebase wants this short key with every question. It works for one hour.
    private var accessKey: String? = null
    private var accessKeyEndsAt: LocalDateTime? = null
    private val oneAtATime = Mutex()

    val isAvailable: Boolean = project != null
    val userId: String? get() = session?.userId
    val name: String? get() = session?.name
    val email: String? get() = session?.email

    /** Shows Google's sign-in page. Returns null when it worked, otherwise a message for the student. */
    suspend fun signInWithGoogle(): String? {
        val project = project ?: return "Google sign-in is not set up in this version of the app."
        return try {
            // These two random texts prove that the answer really belongs to our own question
            val state = phone.signInPage.randomText()
            val verifier = phone.signInPage.randomText()
            val returnAddress = "${project.returnScheme}:/signed-in"

            val address = "https://accounts.google.com/o/oauth2/v2/auth?" + formText(
                "client_id" to project.clientId,
                "redirect_uri" to returnAddress,
                "response_type" to "code",
                "scope" to "openid email profile",
                "state" to state,
                "code_challenge" to phone.signInPage.sha256(verifier),
                "code_challenge_method" to "S256",
                "prompt" to "select_account", // lets the student choose another account
            )
            val answer = phone.signInPage.open(address, project.returnScheme)
                ?: return "Sign-in was cancelled. You can try again."
            val values = valuesIn(answer)
            val code = values["code"]
            if (code == null || values["state"] != state) return "Google sign-in did not work. Please try again."

            withTimeoutOrNull(WAIT_MS) { finishSignIn(project, code, verifier, returnAddress); true } ?: return TOO_SLOW
            null
        } catch (error: CancellationException) {
            throw error // the student pressed Cancel in the app
        } catch (error: NoAnswerException) {
            "The internet stopped working. Check it, then try again."
        } catch (error: NotAcceptedException) {
            "This account was not accepted. Check it, then try again."
        } catch (error: Exception) {
            "Could not sign in. Check your internet, then try again."
        }
    }

    private suspend fun finishSignIn(project: FirebaseProject, code: String, verifier: String, returnAddress: String) {
        // 1. Google changes the code into a signed note that says who the student is
        val google = sendForm(
            project.googleTokenAddress,
            "client_id" to project.clientId,
            "code" to code,
            "code_verifier" to verifier,
            "grant_type" to "authorization_code",
            "redirect_uri" to returnAddress,
        )
        signInToFirebase(google.getString("id_token"))
    }

    /** 2. Firebase checks the note and opens the student's account. */
    internal suspend fun signInToFirebase(googleNote: String) {
        val project = project ?: return
        val body = JSONObject()
            .put("postBody", formText("id_token" to googleNote, "providerId" to "google.com"))
            .put("requestUri", "http://localhost")
            .put("returnSecureToken", true)
        val answer = phone.web.send(
            "POST",
            "${project.authAddress}/v1/accounts:signInWithIdp?key=${project.apiKey}",
            projectHeaders(project) + ("Content-Type" to "application/json"),
            body.toString(),
        )
        val firebase = readAnswer(answer)
        rememberAccessKey(firebase.getString("idToken"), firebase.getString("expiresIn"))
        session = Session(
            userId = firebase.getString("localId"),
            name = firebase.optString("displayName").ifEmpty { null },
            email = firebase.optString("email").ifEmpty { null },
            refreshKey = firebase.getString("refreshToken"),
        ).also(::saveSession)
    }

    /** A key that works now. Asks Firebase for a new one when the old one is (almost) an hour old. */
    suspend fun freshAccessKey(mustBeNew: Boolean = false): String = oneAtATime.withLock {
        val project = project
        val session = session
        if (project == null || session == null) throw NotAcceptedException("signed out")

        val key = accessKey
        val endsAt = accessKeyEndsAt
        if (!mustBeNew && key != null && endsAt != null && LocalDateTime.now() < endsAt) return key

        val answer = sendForm(
            "${project.tokenAddress}/v1/token?key=${project.apiKey}",
            "grant_type" to "refresh_token",
            "refresh_token" to session.refreshKey,
        )
        // The student may have signed out, or in with another account, while we were waiting
        if (this.session !== session) throw NotAcceptedException("signed out")
        val newKey = answer.getString("id_token")
        rememberAccessKey(newKey, answer.getString("expires_in"))
        val newRefreshKey = answer.getString("refresh_token")
        if (newRefreshKey != session.refreshKey) {
            this.session = Session(session.userId, session.name, session.email, newRefreshKey).also(::saveSession)
        }
        newKey
    }

    fun signOut() {
        session = null
        accessKey = null
        accessKeyEndsAt = null
        phone.secrets.save(null)
    }

    private fun rememberAccessKey(key: String, seconds: String) {
        accessKey = key
        accessKeyEndsAt = LocalDateTime.now().plusSeconds((seconds.toLongOrNull() ?: 3600L) - 60)
    }

    private suspend fun sendForm(address: String, vararg values: Pair<String, String>): JSONObject {
        val headers = projectHeaders(project!!) + ("Content-Type" to "application/x-www-form-urlencoded")
        return readAnswer(phone.web.send("POST", address, headers, formText(*values)))
    }

    private fun readAnswer(answer: WebAnswer): JSONObject {
        if (answer.code >= 500) throw NoAnswerException() // their computer has a problem, so try again later
        if (answer.code != 200) throw NotAcceptedException("code ${answer.code}")
        return JSONObject(answer.text)
    }

    private fun saveSession(session: Session) = phone.secrets.save(
        JSONObject()
            .put("userId", session.userId)
            .put("name", session.name)
            .put("email", session.email)
            .put("refreshKey", session.refreshKey)
            .toString()
    )

    private fun loadSession(): Session? = try {
        phone.secrets.load()?.let { text ->
            val json = JSONObject(text)
            Session(
                userId = json.getString("userId"),
                name = json.optString("name").ifEmpty { null },
                email = json.optString("email").ifEmpty { null },
                refreshKey = json.getString("refreshKey"),
            )
        }
    } catch (error: Exception) {
        null // cannot be read, so the student signs in again
    }
}

/** Firebase checks that the question comes from the app that is registered in the project. */
fun projectHeaders(project: FirebaseProject): Map<String, String> = mapOf("X-Ios-Bundle-Identifier" to project.bundleId)
