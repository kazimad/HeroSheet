package com.herosheet.app.domain

/** Reads the content pack file the player picked. */
fun interface PackFileReader {
    /** The text of the file at [uri], as the system file picker returned it. Throws when it cannot be read. */
    fun read(uri: String): String
}
