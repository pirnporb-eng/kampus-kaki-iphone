package com.joe.week14.sync

import com.joe.week14.data.AppData
import com.joe.week14.data.appDataFromJson
import com.joe.week14.data.appDataToJson
import com.joe.week14.phone.Files

/** Remembers how the data looked at the last sync of each account. See logic/Merge.kt for why. */
interface LastSync {
    fun load(userId: String): AppData?
    fun save(userId: String, data: AppData)
}

class LastSyncFile(private val files: Files) : LastSync {

    private fun file(userId: String) = "last-sync-$userId.json"

    override fun load(userId: String): AppData? = try {
        files.read(file(userId))?.let(::appDataFromJson)
    } catch (error: Exception) {
        null // cannot be read, so sync like the first time, which keeps the things from both sides
    }

    override fun save(userId: String, data: AppData) = files.write(file(userId), appDataToJson(data))

    fun forget(userId: String) = files.delete(file(userId))
}
