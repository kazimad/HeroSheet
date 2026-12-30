package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.domain.engine.ContentLoader
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.engine.PackFiles
import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.repository.PackImportResult
import com.herosheet.domain.repository.PackInfo
import com.herosheet.domain.repository.PackRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Pack management: switching packs on and off, removing private ones, and importing pack bundles. */
@Inject
@SingleIn(AppScope::class)
class RoomPackRepository(
    private val dao: ContentDao,
    private val importer: ContentImporter,
    private val content: RoomContentRepository,
) : PackRepository {
    override suspend fun enabledPackIds(): List<String> = dao.enabledPackIds().sorted()

    override fun observePacks(): Flow<List<PackInfo>> =
        combine(dao.observePacks(), dao.observeEntityCounts()) { packs, counts ->
            val byPack = counts.associate { it.packId to it.n }
            packs.map {
                PackInfo(
                    it.id,
                    it.name,
                    it.version,
                    it.enabled,
                    it.isPrivate,
                    it.license,
                    it.attribution,
                    byPack[it.id] ?: 0,
                )
            }
        }

    override suspend fun setEnabled(packId: String, enabled: Boolean) {
        dao.setEnabled(packId, enabled)
        content.invalidate()
    }

    override suspend fun delete(packId: String): Boolean {
        val pack = dao.pack(packId) ?: return false
        if (!pack.isPrivate) return false
        dao.deletePack(packId)
        content.invalidate()
        return true
    }

    override suspend fun importBundle(json: String): PackImportResult {
        val errors = mutableListOf<String>()

        fun reject(): PackImportResult.Rejected = PackImportResult.Rejected(errors.take(MAX_ERRORS))

        if (json.length >
            MAX_BYTES
        ) {
            return PackImportResult.Rejected(listOf("The file is larger than ${MAX_BYTES / MEGABYTE} MB."))
        }
        val root =
            try {
                HeroSheetJson.parseToJsonElement(json)
            } catch (e: Exception) {
                return PackImportResult.Rejected(
                    listOf("The file is not valid JSON: ${e.message?.lineSequence()?.first()}"),
                )
            }
        val obj =
            root as? JsonObject
                ?: return PackImportResult.Rejected(listOf("The file must contain one JSON object (a pack bundle)."))
        if ("files" in obj && "entities" !in obj) {
            return PackImportResult.Rejected(
                listOf(
                    "This looks like a pack.json that lists files. Import a bundle with an \"entities\" array instead.",
                ),
            )
        }

        fun text(key: String) = (obj[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        val id = text("id")
        val name = text("name")
        val version = text("version")
        val ruleset = text("ruleset")
        val license = text("license")
        if (id == null ||
            !ID.matches(id)
        ) {
            errors +=
                "\"id\" is required: lowercase letters, digits and dashes, 2-41 characters (e.g. \"my-books\")."
        }
        if (name.isNullOrBlank()) errors += "\"name\" is required."
        if (version.isNullOrBlank()) errors += "\"version\" is required."
        if (ruleset !in
            setOf("5e-2024", "5e-2014", "mixed")
        ) {
            errors += "\"ruleset\" must be \"5e-2024\", \"5e-2014\" or \"mixed\"."
        }
        if (license.isNullOrBlank()) errors += "\"license\" is required (for private content, say so)."
        val entities = obj["entities"] as? JsonArray
        if (entities == null) errors += "\"entities\" must be an array of entities and patches."
        if (errors.isNotEmpty() || id == null || entities == null) return reject()

        val existing = dao.pack(id)
        if (existing != null &&
            !existing.isPrivate
        ) {
            return PackImportResult.Rejected(listOf("\"$id\" is a built-in pack and cannot be replaced."))
        }
        val dependsOn = (obj["dependsOn"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val installed = dao.observePackIds()
        dependsOn.filter { it !in installed }.forEach { errors += "Depends on pack \"$it\", which is not installed." }

        entities.forEachIndexed { i, item -> checkEntity(id, i, item, errors) }
        if (errors.isNotEmpty()) return reject()

        val pack =
            ContentPack(
                id = id,
                name = name!!,
                version = version!!,
                ruleset = ruleset!!,
                license = license!!,
                attribution = text("attribution"),
                private = true,
                dependsOn = dependsOn,
                files = listOf(BUNDLE_FILE),
            )
        val body = entities.toString()
        // Load the pack together with what it depends on, exactly as the app will.
        val deps =
            dependsOn.map { dep ->
                val rows = dao.entitiesOf(listOf(dep)).joinToString(",", "[", "]") { it.json }
                PackFiles(
                    ContentPack(dep, dep, "", "mixed", "", files = listOf(BUNDLE_FILE)),
                    mapOf(BUNDLE_FILE to rows),
                )
            }
        val others =
            dao.enabledPackIds().filter { it != id && it !in dependsOn }.map { other ->
                val rows = dao.entitiesOf(listOf(other)).joinToString(",", "[", "]") { it.json }
                PackFiles(
                    ContentPack(other, other, "", "mixed", "", files = listOf(BUNDLE_FILE)),
                    mapOf(
                        BUNDLE_FILE to rows,
                    ),
                )
            }
        val index = ContentLoader.load(deps + others + PackFiles(pack, mapOf(BUNDLE_FILE to body)))
        index.problems.forEach { errors += it }
        if (errors.isNotEmpty()) return reject()

        // Optional translations of the pack's text by language (ADR-030): {"ru": {"English text": "Перевод"}}.
        val translations =
            (obj["translations"] as? JsonObject)
                .orEmpty()
                .filterKeys { it in ContentTranslation.languages }
                .mapNotNull { (lang, dict) -> (dict as? JsonObject)?.let { lang to it.toString() } }
                .toMap()
        importer.install(
            pack,
            mapOf(BUNDLE_FILE to body),
            index.entities.values,
            existing?.enabled ?: true,
            translations,
        )
        content.invalidate()
        return PackImportResult.Imported(
            id,
            pack.name,
            index.entities.values.count { it.id.startsWith("$id:") },
            replaced =
                existing != null,
        )
    }

    private fun checkEntity(packId: String, position: Int, item: JsonElement, errors: MutableList<String>) {
        val where = "entities[$position]"
        val e = item as? JsonObject
        val type = (e?.get("type") as? JsonPrimitive)?.contentOrNull
        if (e == null || type == null) {
            errors += "$where: every entry needs a \"type\"."
            return
        }
        if (type == "patch") return
        val entityId = (e["id"] as? JsonPrimitive)?.contentOrNull
        if (entityId == null) {
            errors += "$where ($type): \"id\" is missing."
            return
        }
        if (!entityId.startsWith("$packId:")) {
            errors += "$where: id \"$entityId\" must start with \"$packId:\" so it cannot overwrite other packs."
            return
        }
        val ruleset = (e["ruleset"] as? JsonPrimitive)?.contentOrNull
        if (ruleset == null ||
            runCatching { HeroSheetJson.decodeFromJsonElement(Ruleset.serializer(), JsonPrimitive(ruleset)) }.isFailure
        ) {
            errors += "$where ($entityId): \"ruleset\" must be \"5e-2024\" or \"5e-2014\"."
        }
        // Full decoding happens in ContentLoader below; decode here too so the message names the entity.
        try {
            HeroSheetJson.decodeFromJsonElement(
                com.herosheet.domain.model.Entity
                    .serializer(),
                e.jsonObject,
            )
        } catch (ex: Exception) {
            errors += "$entityId: ${ex.message?.lineSequence()?.first()}"
        }
    }

    private companion object {
        val ID = Regex("^[a-z0-9][a-z0-9-]{1,40}$")
        const val BUNDLE_FILE = "bundle.json"
        const val MAX_ERRORS = 20
        const val MEGABYTE = 1024 * 1024
        const val MAX_BYTES = 5 * MEGABYTE
    }
}
