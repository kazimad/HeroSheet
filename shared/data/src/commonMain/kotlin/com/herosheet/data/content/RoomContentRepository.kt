package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.repository.ContentRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Builds the engine's [ContentIndex] from the database, applying patches of the requested packs only. */
class RoomContentRepository(
    private val dao: ContentDao,
) : ContentRepository {
    private val lock = Mutex()
    private var cache: Pair<Set<String>, ContentIndex>? = null

    override suspend fun loadIndex(packIds: List<String>): ContentIndex =
        lock.withLock {
            val key = packIds.toSet()
            cache?.takeIf { it.first == key }?.second ?: build(packIds).also { cache = key to it }
        }

    fun invalidate() {
        cache = null
    }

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
        return ContentLoader.load(packs)
    }
}
