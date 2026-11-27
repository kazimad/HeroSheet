package com.herosheet.domain.engine

import com.herosheet.domain.model.ContentPack
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.Patch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Shared JSON configuration for content and characters. Unknown keys (e.g. `i18n`) are ignored. */
val HeroSheetJson: Json =
    Json {
        ignoreUnknownKeys = true
        classDiscriminator = "type"
        encodeDefaults = false
        explicitNulls = false
        isLenient = false
    }

/** A pack manifest together with the text of its files (path as listed in `pack.json` -> JSON text). */
class PackFiles(
    val pack: ContentPack,
    val files: Map<String, String>,
)

/** Parses packs and applies patches. Pure: file access is the caller's business. */
object ContentLoader {
    fun load(packs: List<PackFiles>): ContentIndex {
        val problems = mutableListOf<String>()
        val raw = LinkedHashMap<String, JsonObject>()
        val patches = mutableListOf<Pair<String, Patch>>()

        for (pf in packs) {
            for (path in pf.pack.files) {
                val text = pf.files[path]
                if (text == null) {
                    problems += "${pf.pack.id}: file listed in pack.json not found: $path"
                    continue
                }
                val items: List<JsonElement> =
                    try {
                        when (val root = HeroSheetJson.parseToJsonElement(text)) {
                            is JsonArray -> root.toList()
                            else -> listOf(root)
                        }
                    } catch (e: Exception) {
                        problems += "${pf.pack.id}/$path: invalid JSON: ${e.message}"
                        continue
                    }
                for (item in items) {
                    val obj = item as? JsonObject
                    if (obj == null) {
                        problems += "${pf.pack.id}/$path: expected an object"
                        continue
                    }
                    val type = obj["type"]?.jsonPrimitive?.content
                    if (type == "patch") {
                        try {
                            patches += pf.pack.id to HeroSheetJson.decodeFromJsonElement(Patch.serializer(), obj)
                        } catch (e: Exception) {
                            problems += "${pf.pack.id}/$path: invalid patch: ${e.message}"
                        }
                        continue
                    }
                    val id = obj["id"]?.jsonPrimitive?.content
                    when {
                        id == null -> problems += "${pf.pack.id}/$path: entity without id"
                        id in raw -> problems += "duplicate ID: $id"
                        else -> raw[id] = obj
                    }
                }
            }
        }

        val featureOwners: Map<String, String> by lazy {
            buildMap {
                raw.forEach { (id, obj) -> PatchApplier.featureIds(obj).forEach { put(it, id) } }
            }
        }

        for ((packId, patch) in patches) {
            val target = raw[patch.target]
            // The target is an entity, or a feature or variant declared inside one.
            val owner = if (target == null) featureOwners[patch.target] else null
            if (target == null && owner == null) {
                problems += "$packId: patch target not found: ${patch.target}"
                continue
            }
            try {
                if (target != null) {
                    raw[patch.target] = PatchApplier.apply(target, patch)
                } else {
                    raw[owner!!] = PatchApplier.applyToFeature(raw.getValue(owner), patch)
                }
            } catch (e: Exception) {
                problems += "$packId: patch on ${patch.target} failed: ${e.message}"
            }
        }

        val entities = LinkedHashMap<String, Entity>()
        for ((id, obj) in raw) {
            try {
                entities[id] = HeroSheetJson.decodeFromJsonElement(Entity.serializer(), obj)
            } catch (e: Exception) {
                problems += "invalid entity $id: ${e.message}"
            }
        }
        return ContentIndex(entities, problems)
    }
}
