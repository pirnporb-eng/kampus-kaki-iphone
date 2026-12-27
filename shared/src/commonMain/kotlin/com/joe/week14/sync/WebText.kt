package com.joe.week14.sync

// Web addresses can only have simple letters, so everything else is written as % and two characters.

private const val SIMPLE = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-._~"

/** "a b" becomes "a%20b" */
fun webText(text: String): String = text.encodeToByteArray().joinToString("") { byte ->
    val letter = byte.toInt().toChar()
    if (letter in SIMPLE) letter.toString() else "%" + (byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0')
}

/** "a%20b" becomes "a b" */
fun fromWebText(text: String): String {
    val bytes = mutableListOf<Byte>()
    var index = 0
    while (index < text.length) {
        val code = if (text[index] == '%') text.drop(index + 1).take(2).toIntOrNull(16) else null
        if (code != null) {
            bytes += code.toByte()
            index += 3
        } else {
            bytes += text[index].toString().encodeToByteArray().toList()
            index++
        }
    }
    return bytes.toByteArray().decodeToString()
}

/** name=value&name=value */
fun formText(vararg values: Pair<String, String>): String =
    values.joinToString("&") { (name, value) -> "${webText(name)}=${webText(value)}" }

/** The values after the "?" of an address. */
fun valuesIn(address: String): Map<String, String> =
    readForm(address.substringAfter('?', "").substringBefore('#'))

/** The values after the "#" of an address. A browser never sends this part over the internet. */
fun hiddenValuesIn(address: String): Map<String, String> = readForm(address.substringAfter('#', ""))

private fun readForm(text: String): Map<String, String> = text.split('&').filter { '=' in it }.associate {
    fromWebText(it.substringBefore('=')) to fromWebText(it.substringAfter('='))
}
