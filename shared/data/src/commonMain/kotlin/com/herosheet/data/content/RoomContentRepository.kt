package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.repository.ContentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Builds the engine's [ContentIndex] from the database, applying patches of the requested packs only. */
class RoomContentRepository(
    private val dao: ContentDao,
) : ContentRepository {
    private val lock = Mutex()
    private var cache: Pair<Set<String>, ContentIndex>? = null

    override suspend fun loadIndex(packIds: List<String>): ContentIndex =
        lock.withLock {
            // A switched-off pack takes no part in choices or calculations, even for characters that list it.
            val enabled = dao.enabledPackIds().toSet()
            val ids = packIds.filter { it in enabled }
            val key = ids.toSet()
            cache?.takeIf { it.first == key }?.second ?: build(ids).also { cache = key to it }
        }

    /** Drops the cached index after packs were imported, removed or switched. */
    fun invalidate() {
        cache = null
    }

    // Parsing ~600 entities is CPU work: keep it off the caller's (often the main) thread.
    private suspend fun build(packIds: List<String>): ContentIndex {
        val rows = dao.entitiesOf(packIds).groupBy { it.packId }
        val packs =
            packIds.map { id ->
                val body = rows[id].orEmpty().sortedBy { it.type == "patch" }.joinToString(",", "[", "]") { it.json }
                PackFiles(
                    ContentPack(
                        id = id,
                        name = id,
                        version = "",
                        ruleset = "mixed",
                        license = "",
                        files = listOf("db.json"),
                    ),
                    mapOf("db.json" to body),
                )
            }
        return withContext(Dispatchers.Default) { ContentLoader.load(packs) }
    }
}
