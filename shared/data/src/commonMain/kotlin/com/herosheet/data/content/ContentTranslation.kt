package com.herosheet.data.content

import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.settings.AppLanguage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Pack content in another language (ADR-030). A translation is a JSON object that maps the English text of a name,
 * description, prompt... to its translation: `{"Fireball": "Огненный шар", ...}`. It lives in the pack as
 * `i18n/<language>.json` (a bundle carries it under `"translations"`), is stored as an entity row of type [TYPE] and is
 * applied when the content index is built. Text that has no entry, or whose English text changed, stays English.
 */
object ContentTranslation {
    const val TYPE = "i18n"

    /** Languages a pack can be translated into: every UI language but English. */
    val languages: List<String> = AppLanguage.entries.filter { it != AppLanguage.ENGLISH }.map { it.tag }

    /** Fields whose text is translated. Ids, slugs, dice and formulas never are. */
    private val keys = setOf("name", "description", "text", "prompt", "higherLevels", "condition")

    fun rowId(packId: String, language: String) = "$TYPE:$packId:$language"

    fun path(language: String) = "i18n/$language.json"

    /** Parses a translation; entries that are not strings are ignored. Throws on invalid JSON. */
    fun parse(json: String): Map<String, String> = dictionary(HeroSheetJson.parseToJsonElement(json))

    fun dictionary(element: JsonElement): Map<String, String> =
        (element as? JsonObject)
            .orEmpty()
            .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let { k to it } }
            .toMap()

    /** [element] with the translatable fields replaced from [dictionary]. */
    fun apply(element: JsonElement, dictionary: Map<String, String>): JsonElement =
        when (element) {
            is JsonObject ->
                JsonObject(
                    element.mapValues { (key, value) ->
                        val text = (value as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                        if (key in keys && text != null) {
                            dictionary[text]?.let(::JsonPrimitive) ?: value
                        } else {
                            apply(value, dictionary)
                        }
                    },
                )
            is JsonArray -> JsonArray(element.map { apply(it, dictionary) })
            else -> element
        }
}
