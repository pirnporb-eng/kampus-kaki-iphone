package com.joe.week14.phone

import com.joe.week14.reminders.MAX_PLANNED
import com.joe.week14.reminders.PhoneProblem
import com.joe.week14.reminders.PlannedReminder
import com.joe.week14.reminders.ReminderKind

// The shared code cannot touch the iPhone by itself. These interfaces say what it needs from the phone.
// The real ones are in iosMain. The tests use pretend ones.

class Phone(
    val files: Files,
    val notifications: PhoneNotifications,
    val web: Web,
    val secrets: SecretStore,
    val signInPage: SignInPage,
    /** Null when the app was built without GoogleService-Info.plist. Then it works, but cannot sync. */
    val firebase: FirebaseProject?,
)

/** Small text files that only this app can read. */
interface Files {
    fun read(name: String): String?
    fun write(name: String, text: String)
    fun delete(name: String)
}

interface PhoneNotifications {
    /** Tells the student in Settings what the app needs to keep reminding. */
    val howItWorks: String
        get() = "The iPhone keeps the next $MAX_PLANNED reminders. Open Kampus Kaki every few days so new ones are added. " +
            "Also check that Silent Mode and Focus are off."

    /** Asks the student. The phone only shows this question once. */
    suspend fun askPermission()
    suspend fun areAllowed(): Boolean

    /** Replaces everything that was planned before. The iPhone shows them, even when the app is closed. */
    fun plan(reminders: List<PlannedReminder>)

    /** Shows these after some seconds. They do not touch the planned ones. */
    fun showSoon(reminders: List<PlannedReminder>, seconds: Int)

    /** Takes away the reminders that are showing now, all of them or only one kind. */
    fun removeShown(kind: ReminderKind? = null)
    suspend fun findProblems(): List<PhoneProblem>
}

class WebAnswer(val code: Int, val text: String)

/** The internet did not answer. */
class NoAnswerException : Exception()

interface Web {
    /** Asks a web address. Throws [NoAnswerException] when there is no internet. */
    suspend fun send(
        method: String,
        address: String,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        followRedirects: Boolean = true,
    ): WebAnswer
}

/** Keeps the sign-in key in the iPhone's Keychain, which is encrypted. */
interface SecretStore {
    fun load(): String?
    fun save(secret: String?)
}

interface SignInPage {
    /**
     * Opens a safe web page from the iPhone itself, so the app never sees the password.
     * Returns the address the page ends on, or null when the student closes it.
     */
    suspend fun open(address: String, returnScheme: String): String?

    /**
     * Only on a website: Google's page takes the place of the app, and later the app starts again from the beginning.
     * This is the address that it then started with, if Google sent the student back. It is given once.
     */
    fun takeReturnAddress(): String? = null

    /** Secret random letters and numbers. */
    fun randomText(): String

    /** The SHA-256 of a text, in the form that Google wants (base64url). */
    fun sha256(text: String): String
}

/** The values in GoogleService-Info.plist. They name the project and are not passwords. */
class FirebaseProject(
    val projectId: String,
    val apiKey: String,
    val clientId: String,
    val returnScheme: String,
    val bundleId: String,
    /** True on a website. Then [returnScheme] is the address of the website, and there is no bundle id. */
    val isWebsite: Boolean = false,
    // Only the tests change these, to use a pretend Firebase on the computer
    val authAddress: String = "https://identitytoolkit.googleapis.com",
    val tokenAddress: String = "https://securetoken.googleapis.com",
    val databaseAddress: String = "https://firestore.googleapis.com",
    val googleTokenAddress: String = "https://oauth2.googleapis.com/token",
)
