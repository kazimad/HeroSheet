package com.herosheet.data.content

import kotlin.coroutines.cancellation.CancellationException

/** Where built-in content packs come from: bundled files (Android assets, iOS bundle, or a directory in tests). */
interface ContentSource {
    /** Ids (folder names) of the bundled packs. */
    suspend fun packIds(): List<String>

    /** Text of [path] inside the pack folder, e.g. `pack.json` or `classes/paladin.json`. */
    suspend fun read(packId: String, path: String): String

    /** Like [read], but null when the file does not exist (optional files such as translations). */
    suspend fun readOrNull(packId: String, path: String): String? =
        try {
            read(packId, path)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
}
