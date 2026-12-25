package com.joe.week14.data

import com.joe.week14.phone.Files

/** Light or dark screens. */
enum class Background(val label: String) {
    PHONE("Same as phone"),
    LIGHT("Light"),
    DARK("Dark"),
}

/** Remembers the background. It belongs to this phone only, so it is not in the data that syncs. */
class BackgroundSetting(private val files: Files) {

    fun load(): Background = Background.entries.find { it.name == files.read(FILE) } ?: Background.PHONE

    fun save(background: Background) = files.write(FILE, background.name)

    private companion object {
        const val FILE = "background.txt"
    }
}
