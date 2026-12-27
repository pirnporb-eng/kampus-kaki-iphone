package com.joe.week14.sync

import com.joe.week14.phone.NoAnswerException
import com.joe.week14.phone.Web
import kotlinx.coroutines.withTimeoutOrNull

/** Google's own page for this check. It is empty and always answers with code 204. */
const val INTERNET_CHECK_ADDRESS = "https://connectivitycheck.gstatic.com/generate_204"

/** Looks if the internet works, before the student has to wait for a sign-in that cannot succeed. */
class InternetCheck(private val web: Web) {

    /** Returns null when the internet works, otherwise a message for the student. */
    suspend fun findProblem(): String? {
        // Wi-Fi can be connected and still have no internet, so really ask for something.
        // A Wi-Fi login page sends you somewhere else, and then the code is not 204.
        val isWorking = withTimeoutOrNull(MAX_WAIT_MS) {
            try {
                web.send("GET", INTERNET_CHECK_ADDRESS, followRedirects = false).code == 204
            } catch (error: NoAnswerException) {
                false
            }
        }
        return if (isWorking == true) null else "The internet is not working. Check Wi-Fi or mobile data, then try again."
    }

    private companion object {
        const val MAX_WAIT_MS = 6_000L
    }
}
