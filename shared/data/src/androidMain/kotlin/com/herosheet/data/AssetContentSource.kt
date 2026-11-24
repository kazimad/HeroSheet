package com.herosheet.data

import android.content.res.AssetManager
import com.herosheet.data.content.ContentSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Packs live in `assets/<pack-id>/` (the app maps `shared/data/content` onto its assets). */
class AssetContentSource(
    private val assets: AssetManager,
) : ContentSource {
    override suspend fun packIds(): List<String> =
        withContext(Dispatchers.IO) {
            assets
                .list("")
                .orEmpty()
                .filter { dir -> assets.list(dir).orEmpty().contains("pack.json") }
                .sorted()
        }

    override suspend fun read(packId: String, path: String): String =
        withContext(Dispatchers.IO) {
            assets.open("$packId/$path").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
}
