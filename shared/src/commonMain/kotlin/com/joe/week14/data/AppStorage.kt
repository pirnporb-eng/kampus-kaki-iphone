package com.joe.week14.data

import com.joe.week14.logic.freshData
import com.joe.week14.logic.mergeData
import com.joe.week14.phone.Files
import com.joe.week14.sync.LastSyncFile

/**
 * Saves and loads the app's data on the phone. No internet is needed. (Online sync is in "sync".)
 *
 * Every account has its own file, so two accounts on one phone never mix:
 *   week14.json          someone who uses the app without an account
 *   account-<id>.json    one file for each account that signed in on this phone
 *   open-account.txt     the id of the account whose file is open now (empty: no account)
 */
class AppStorage(private val files: Files) {

    private val lastSync = LastSyncFile(files)

    /** The account whose data is open. It stays open if the sign-in ends by itself. */
    val openAccountId: String? get() = files.read(OPEN_FILE)?.ifEmpty { null }

    fun load(): AppData = loadFrom(fileOf(openAccountId)) ?: freshData

    fun save(data: AppData) = files.write(fileOf(openAccountId), appDataToJson(data))

    /** Opens the data of this account, and puts the data of the account before it away. */
    fun openAccount(id: String): AppData {
        if (openAccountId == id) return load()

        val accountData = loadFrom(fileOf(id))
        // The next sync compares with the last one. With no data here, that would look like the student
        // deleted everything, so forget it. Then the online copy comes back.
        if (accountData == null) lastSync.forget(id)

        // Things made without an account move into the account
        val withoutAccount = if (openAccountId == null) loadFrom(NO_ACCOUNT_FILE) else null
        val data = when {
            withoutAccount == null -> accountData ?: freshData
            accountData == null -> withoutAccount
            else -> mergeData(base = null, phone = withoutAccount, online = accountData)
        }

        // The new file must be ready before it is opened, in case the phone dies in between
        files.write(fileOf(id), appDataToJson(data))
        files.write(OPEN_FILE, id)
        files.delete(NO_ACCOUNT_FILE)
        return data
    }

    /** For signing out. The account's file stays here, with any changes that are not online yet. */
    fun closeAccount() {
        files.delete(NO_ACCOUNT_FILE)
        files.write(OPEN_FILE, "")
    }

    private fun fileOf(id: String?): String = if (id == null) NO_ACCOUNT_FILE else "account-$id.json"

    private fun loadFrom(file: String): AppData? = files.read(file)?.let(::appDataFromJson)

    private companion object {
        const val NO_ACCOUNT_FILE = "week14.json"
        const val OPEN_FILE = "open-account.txt"
    }
}
