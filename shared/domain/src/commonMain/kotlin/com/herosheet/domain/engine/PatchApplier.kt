package com.herosheet.domain.engine

import com.herosheet.domain.model.Patch
import com.herosheet.domain.model.PatchOp
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Applies a content [Patch] to the raw JSON of its target (patches are resolved at import time). */
object PatchApplier {
    fun apply(target: JsonObject, patch: Patch): JsonObject {
        val keys = patch.path.split('.').filter { it.isNotEmpty() }
        require(keys.isNotEmpty()) { "patch path is empty" }
        return update(target, keys, patch)
    }

    private fun update(obj: JsonObject, keys: List<String>, patch: Patch): JsonObject {
        val key = keys.first()
        val map = obj.toMutableMap()
        if (keys.size > 1) {
            val child = obj[key] as? JsonObject ?: JsonObject(emptyMap())
            map[key] = update(child, keys.drop(1), patch)
            return JsonObject(map)
        }
        val current = obj[key]
        val value = patch.value
        when (patch.op) {
            PatchOp.APPEND -> {
                requireNotNull(value) { "append needs a value" }
                val existing = (current as? JsonArray)?.toList() ?: emptyList()
                val added = if (value is JsonArray) value.toList() else listOf(value)
                map[key] = JsonArray(existing + added)
            }
            PatchOp.REPLACE -> map[key] = requireNotNull(value) { "replace needs a value" }
            PatchOp.REMOVE -> {
                if (current is JsonArray && value != null) {
                    val gone: List<JsonElement> = if (value is JsonArray) value.toList() else listOf(value)
                    map[key] = JsonArray(current.filterNot { it in gone })
                } else {
                    map.remove(key)
                }
            }
        }
        return JsonObject(map)
    }
}
