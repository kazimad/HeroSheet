package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.data.db.ContentEntity
import com.herosheet.data.db.ContentPackEntity
import com.herosheet.data.db.SpellEntity
import com.herosheet.data.db.SpellListEntryEntity
import com.herosheet.data.db.SubclassEntity
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SubclassDef
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

class ContentImportException(
    message: String,
) : Exception(message)

enum class ImportResult { IMPORTED, UNCHANGED }

/**
 * Imports bundled packs into Room. A pack is only (re)imported when its `version` differs from the stored one
 * (AGENT_PROMPT 4.2); the whole pack is replaced in one transaction.
 *
 * Patches are stored as rows of type `patch` and applied when the index is built (ADR-013), so that disabling
 * a pack also withdraws its patches from other packs' entities.
 */
@Inject
@SingleIn(AppScope::class)
class ContentImporter(
    private val source: ContentSource,
    private val dao: ContentDao,
) {
    suspend fun importAll(): Map<String, ImportResult> = source.packIds().associateWith { importPack(it) }

    suspend fun importPack(packId: String): ImportResult {
        val pack = HeroSheetJson.decodeFromString(ContentPack.serializer(), source.read(packId, "pack.json"))
        val existing = dao.pack(pack.id)
        val translations = readTranslations(packId)
        if (existing != null && existing.version == pack.version) {
            // Translations are not part of the pack version (the pipeline regenerates the pack without them).
            return if (syncTranslations(pack, translations)) ImportResult.IMPORTED else ImportResult.UNCHANGED
        }

        val files = pack.files.associateWith { source.read(packId, it) }
        // Validate with the same loader the app uses; a broken pack must never reach the database.
        val index = ContentLoader.load(listOf(PackFiles(pack, files)))
        if (index.problems.isNotEmpty()) {
            throw ContentImportException(
                "Pack ${pack.id} is invalid: ${index.problems.take(MAX_PROBLEMS).joinToString("; ")}",
            )
        }

        install(pack, files, index.entities.values, existing?.enabled ?: true, translations)
        return ImportResult.IMPORTED
    }

    /** Valid translation files of a bundled pack by language (ADR-030); a broken one is skipped, not fatal. */
    private suspend fun readTranslations(packId: String): Map<String, String> =
        ContentTranslation.languages
            .mapNotNull { lang ->
                val text = source.readOrNull(packId, ContentTranslation.path(lang)) ?: return@mapNotNull null
                runCatching { ContentTranslation.parse(text) }.getOrNull() ?: return@mapNotNull null
                lang to text
            }.toMap()

    /** Brings the stored translations of an unchanged pack up to date; true when something changed. */
    private suspend fun syncTranslations(pack: ContentPack, translations: Map<String, String>): Boolean {
        var changed = false
        for (lang in ContentTranslation.languages) {
            val id = ContentTranslation.rowId(pack.id, lang)
            val stored = dao.entity(id)?.json
            val text = translations[lang]
            if (stored == text) continue
            changed = true
            if (text == null) dao.deleteEntity(id) else dao.insertEntities(listOf(translationRow(pack, lang, text)))
        }
        return changed
    }

    private fun translationRow(pack: ContentPack, language: String, json: String) =
        ContentEntity(
            ContentTranslation.rowId(pack.id, language),
            pack.id,
            ContentTranslation.TYPE,
            language,
            pack.ruleset,
            json,
        )

    /** Writes an already validated pack. Patches are stored as rows (ADR-013). */
    internal suspend fun install(
        pack: ContentPack,
        files: Map<String, String>,
        entities: Collection<Entity>,
        enabled: Boolean,
        translations: Map<String, String> = emptyMap(),
    ) {
        val own = entities.filter { it.id.startsWith("${pack.id}:") }
        val rows = mutableListOf<ContentEntity>()
        var patchNo = 0
        for ((path, text) in files) {
            val root = HeroSheetJson.parseToJsonElement(text)
            val items: List<JsonElement> = if (root is JsonArray) root.toList() else listOf(root)
            for (item in items) {
                val obj = item as JsonObject
                val type = obj.getValue("type").jsonPrimitive.content
                if (type == "patch") {
                    rows +=
                        ContentEntity(
                            "patch:${pack.id}:${patchNo++}",
                            pack.id,
                            type,
                            obj.getValue("target").jsonPrimitive.content,
                            pack.ruleset,
                            obj.toString(),
                        )
                } else {
                    rows +=
                        ContentEntity(
                            id = obj.getValue("id").jsonPrimitive.content,
                            packId = pack.id,
                            type = type,
                            name = obj["name"]?.jsonPrimitive?.content.orEmpty(),
                            ruleset = obj["ruleset"]?.jsonPrimitive?.content ?: pack.ruleset,
                            json = obj.toString(),
                        )
                }
            }
            check(path.isNotEmpty())
        }
        translations.forEach { (lang, json) -> rows += translationRow(pack, lang, json) }

        val spells =
            own.filterIsInstance<SpellDef>().map {
                SpellEntity(it.id, pack.id, it.level, it.school, it.concentration, it.ritual)
            }
        val listEntries =
            own.filterIsInstance<SpellListDef>().flatMap { list ->
                list.spells.map { SpellListEntryEntity(list.id, it, pack.id) }
            }
        val subclasses = own.filterIsInstance<SubclassDef>().map { SubclassEntity(it.id, pack.id, it.classId) }

        dao.replacePack(
            pack =
                ContentPackEntity(
                    id = pack.id,
                    name = pack.name,
                    version = pack.version,
                    enabled = enabled,
                    isPrivate = pack.private,
                    license = pack.license,
                    attribution = pack.attribution.orEmpty(),
                ),
            entities = rows,
            spells = spells,
            listEntries = listEntries,
            subclasses = subclasses,
        )
    }

    private companion object {
        const val MAX_PROBLEMS = 5
    }
}
