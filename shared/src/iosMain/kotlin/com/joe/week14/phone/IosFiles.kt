@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.joe.week14.phone

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

/** Saves text files in the app's own private folder on the iPhone. */
class IosFiles : Files {

    private val manager = NSFileManager.defaultManager
    private val folder: String =
        NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String

    init {
        manager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
    }

    private fun path(name: String) = "$folder/$name"

    override fun read(name: String): String? {
        if (!manager.fileExistsAtPath(path(name))) return null
        // A file that exists but cannot be read must never look like an empty app, because the next save would replace it
        return NSString.stringWithContentsOfFile(path(name), NSUTF8StringEncoding, null) ?: error("Cannot read $name")
    }

    /** "atomically" keeps the old file safe if the phone dies in the middle of a save. */
    override fun write(name: String, text: String) {
        val isSaved = NSString.create(string = text)
            .writeToFile(path(name), atomically = true, encoding = NSUTF8StringEncoding, error = null)
        if (!isSaved) error("Cannot save $name")
    }

    override fun delete(name: String) {
        manager.removeItemAtPath(path(name), error = null)
    }
}
