package com.joe.week14.sync

import com.joe.week14.json.JSONArray
import com.joe.week14.json.JSONObject
import com.joe.week14.phone.FirebaseProject
import com.joe.week14.phone.NoAnswerException
import com.joe.week14.phone.Web
import com.joe.week14.phone.WebAnswer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The student's online copy. SyncManager only knows these functions, so the tests can use a pretend one. */
interface OnlineCopy {
    /** Reads the online text (null when there is none yet) and saves what [merge] makes of it, in one safe step. */
    fun update(merge: (String?) -> String, onDone: (String) -> Unit, onError: (Exception) -> Unit)

    /** Calls [onChange] when the online copy may have changed, and when the internet comes back. */
    fun watch(onChange: () -> Unit, onError: (Exception) -> Unit)

    fun stopWatching()
}

/** There is no internet now. Syncing starts again by itself when it is back. */
class NoInternetException : Exception()

/** The online copy was saved by a newer version of the app, so this version must not touch it. */
class AppTooOldException : Exception()

/**
 * Bump this when AppDataJson.kt gets a new field, so that an old app cannot throw the new field away.
 * It must be the same number as in the Android app.
 */
private const val DATA_FORMAT = 3 // 2: check-ins, 3: missed work and the overdue reminder

/** Keeps the copy in Firebase, in the document users/<the student's id>. The Android app uses the same one. */
class FirestoreCopy(
    private val project: FirebaseProject,
    userId: String,
    private val account: Account,
    private val web: Web,
    private val scope: CoroutineScope,
) : OnlineCopy {

    private val documentName = "projects/${project.projectId}/databases/(default)/documents/users/$userId"
    private var watching: Job? = null
    private var hasFailed = false

    override fun update(merge: (String?) -> String, onDone: (String) -> Unit, onError: (Exception) -> Unit) {
        scope.launch {
            val text = try {
                updateSafely(merge)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                hasFailed = true
                onError(if (error is NoAnswerException) NoInternetException() else error)
                return@launch
            }
            hasFailed = false
            onDone(text)
        }
    }

    /** If another phone saves between our reading and our saving, Firebase says no and we start again. */
    private suspend fun updateSafely(merge: (String?) -> String): String {
        repeat(MAX_TRIES) {
            val saved = read()
            if (saved != null && saved.format > DATA_FORMAT) throw AppTooOldException()
            val newText = merge(saved?.text)
            if (newText == saved?.text || save(newText, saved?.updatedAt)) return newText
        }
        throw NoAnswerException() // very busy, so try again later
    }

    private class Saved(val text: String?, val format: Int, val updatedAt: String)

    private suspend fun read(): Saved? {
        val answer = send("GET", documentName, null)
        if (answer.code == 404) return null // a new account
        check(answer)
        val json = JSONObject(answer.text)
        val fields = json.optJSONObject("fields") ?: JSONObject()
        return Saved(
            text = fields.optJSONObject("data")?.getString("stringValue"),
            format = fields.optJSONObject("format")?.getInt("integerValue") ?: 0,
            updatedAt = json.getString("updateTime"),
        )
    }

    /** Saves only if the online copy is still the one we read. Returns false when it is not. */
    private suspend fun save(text: String, updatedAt: String?): Boolean {
        val fields = JSONObject()
            .put("data", JSONObject().put("stringValue", text))
            .put("format", JSONObject().put("integerValue", DATA_FORMAT.toString()))
        val stillTheSame = if (updatedAt == null) JSONObject().put("exists", false) else JSONObject().put("updateTime", updatedAt)
        val serverTime = JSONObject().put("fieldPath", "savedAt").put("setToServerValue", "REQUEST_TIME")
        val write = JSONObject()
            .put("update", JSONObject().put("name", documentName).put("fields", fields))
            .put("updateTransforms", JSONArray().put(serverTime))
            .put("currentDocument", stillTheSame)

        val body = JSONObject().put("writes", JSONArray().put(write))
        val answer = send("POST", "projects/${project.projectId}/databases/(default)/documents:commit", body.toString())
        if (answer.code == 200) return true
        val reason = try {
            JSONObject(answer.text).getJSONObject("error").optString("status")
        } catch (error: Exception) {
            ""
        }
        if (reason in listOf("FAILED_PRECONDITION", "ALREADY_EXISTS", "ABORTED", "NOT_FOUND")) return false
        check(answer)
        return false
    }

    private suspend fun send(method: String, path: String, body: String?): WebAnswer {
        suspend fun ask(key: String) = web.send(
            method,
            "${project.databaseAddress}/v1/$path",
            projectHeaders(project) + mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"),
            body,
        )
        val answer = ask(account.freshAccessKey())
        // The key can stop working early, for example when the clock of the phone was wrong
        return if (answer.code == 401) ask(account.freshAccessKey(mustBeNew = true)) else answer
    }

    private fun check(answer: WebAnswer) {
        if (answer.code >= 500 || answer.code == 429) throw NoAnswerException()
        if (answer.code != 200) throw NotAcceptedException("code ${answer.code}")
    }

    /** Looks for changes once a minute while the app is open, and more often when the last try did not work. */
    override fun watch(onChange: () -> Unit, onError: (Exception) -> Unit) {
        if (watching?.isActive == true) return
        watching = scope.launch {
            while (true) {
                delay(if (hasFailed) RETRY_MS else LOOK_MS)
                onChange()
            }
        }
    }

    override fun stopWatching() {
        watching?.cancel()
        watching = null
    }

    private companion object {
        const val MAX_TRIES = 5
        const val LOOK_MS = 60_000L
        const val RETRY_MS = 10_000L
    }
}
