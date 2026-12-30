package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ContentLanguage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Builds the engine's [ContentIndex] from the database, applying patches of the requested packs only. Content text is
 * translated into the [language] when the packs carry a translation (ADR-030).
 */
@Inject
@SingleIn(AppScope::class)
class RoomContentRepository(
    private val dao: ContentDao,
    private val language: ContentLanguage = ContentLanguage(),
) : ContentRepository {
    private val lock = Mutex()
    private var cache: Pair<Pair<Set<String>, AppLanguage>, ContentIndex>? = null

    override suspend fun loadIndex(packIds: List<String>): ContentIndex =
        lock.withLock {
            // A switched-off pack takes no part in choices or calculations, even for characters that list it.
            val enabled = dao.enabledPackIds().toSet()
            val ids = packIds.filter { it in enabled }
            val key = ids.toSet() to language.current.value
            cache?.takeIf { it.first == key }?.second ?: build(ids, key.second).also { cache = key to it }
        }

    /** Drops the cached index after packs were imported, removed or switched. */
    fun invalidate() {
        cache = null
    }

    // Parsing ~600 entities is CPU work: keep it off the caller's (often the main) thread.
    private suspend fun build(packIds: List<String>, language: AppLanguage): ContentIndex {
        val rows = dao.entitiesOf(packIds).groupBy { it.packId }
        val translations =
            if (language == AppLanguage.ENGLISH) {
                emptyMap()
            } else {
                dao.translationsOf(packIds, language.tag).associate { it.packId to it.json }
            }
        return withContext(Dispatchers.Default) {
            val dictionaries =
                translations.mapValues { (_, json) ->
                    runCatching { ContentTranslation.parse(json) }.getOrNull().orEmpty()
                }
            // Text a pack shares with another loaded pack (a private pack repeating SRD wording) uses that pack's
            // translation too; the pack's own entries win.
            val shared = dictionaries.values.fold(emptyMap<String, String>()) { acc, d -> acc + d }
            val packs =
                packIds.map { id ->
                    val dictionary = dictionaries[id]?.let { shared + it } ?: shared
                    val body =
                        rows[id].orEmpty().sortedBy { it.type == "patch" }.joinToString(",", "[", "]") { row ->
                            if (dictionary.isEmpty()) {
                                row.json
                            } else {
                                ContentTranslation
                                    .apply(
                                        HeroSheetJson.parseToJsonElement(row.json),
                                        dictionary,
                                    ).toString()
                            }
                        }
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
            ContentLoader.load(packs)
        }
    }
}
