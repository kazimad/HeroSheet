package com.herosheet.data

import com.herosheet.data.content.ContentSource
import java.io.File

/** Reads packs from a directory of pack folders. Used by tests and tooling. */
class DirectoryContentSource(
    private val root: File,
) : ContentSource {
    override suspend fun packIds(): List<String> =
        root
            .listFiles { f -> File(f, "pack.json").exists() }
            .orEmpty()
            .map { it.name }
            .sorted()

    override suspend fun read(packId: String, path: String): String =
        File(File(root, packId), path).readText(Charsets.UTF_8)
}
