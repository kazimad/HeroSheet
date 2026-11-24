package com.herosheet.pipeline

import com.herosheet.domain.model.CastingTime
import com.herosheet.domain.model.MaterialComponent
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.Source
import com.herosheet.domain.model.SpellComponents
import com.herosheet.domain.model.SpellDamage
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellDuration
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SpellRange
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class SpellConverter(
    private val text: TextCleaner,
    private val report: Report,
) {
    fun convert(src: List<JsonObject>): Pair<List<SpellDef>, List<SpellListDef>> {
        val spells = src.map(::spell)
        val lists = LinkedHashMap<String, MutableList<String>>()
        for (s in src.sortedBy { it.str("index") }) {
            for (c in s.arr("classes")) {
                lists.getOrPut(c.str("index")!!) { mutableListOf() } += id(s.str("index")!!)
            }
        }
        val spellLists =
            lists.toSortedMap().map { (cls, ids) ->
                SpellListDef(
                    id = id("spell-list/$cls"),
                    name = "${cls.replaceFirstChar { it.uppercase() }} Spells",
                    ruleset = Ruleset.RULES_2024,
                    source = Source(PACK_ID),
                    spells = ids,
                )
            }
        return spells to spellLists
    }

    private fun spell(s: JsonObject): SpellDef {
        val index = s.str("index")!!
        val name = s.str("name")!!
        val rangeText = s.str("range").orEmpty()
        // Nine spells have their components appended to the range ("Touch Component: V, S") and an empty list.
        val glued = Regex("^(.*?) Component: ([VSM, ]+)$").find(rangeText)
        val rangeOnly = glued?.groupValues?.get(1) ?: rangeText
        val componentLetters =
            (s["components"] as? JsonArray)?.map { (it as JsonPrimitive).content }?.toSet()
                ?: emptySet()
        val letters =
            if (glued != null && componentLetters.isEmpty()) {
                report.count("spells: components recovered from range text")
                glued.groupValues[2]
                    .split(",")
                    .map { it.trim() }
                    .toSet()
            } else {
                componentLetters
            }
        val material = s.str("material")
        val damage = s.obj("damage")
        val higher = s.str("higher_level")

        return SpellDef(
            id = id(index),
            name = name,
            ruleset = Ruleset.RULES_2024,
            source = Source(PACK_ID),
            description = text.clean(s.str("description").orEmpty()),
            level = s.int("level")!!,
            school = s.idx("school")!!,
            castingTime = castingTime(name, s.str("casting_time").orEmpty()),
            range = range(name, rangeOnly),
            components =
                SpellComponents(
                    v = "V" in letters,
                    s = "S" in letters,
                    m = if ("M" in letters) material(material.orEmpty()) else null,
                ),
            duration = duration(name, s.str("duration").orEmpty()),
            concentration = s.bool("concentration") == true,
            ritual = s.bool("ritual") == true,
            higherLevels = higher?.let(text::clean),
            attack = s.str("attack_type"),
            damage = damage?.let(::damageOf) ?: emptyList(),
        )
    }

    private fun damageOf(d: JsonObject): List<SpellDamage> {
        val type = d.idx("damage_type") ?: return emptyList()
        val byLevel = d.obj("damage_at_slot_level") ?: return emptyList()
        // Only the base dice are structured in the source; how damage scales is in the prose, not invented here.
        val dice =
            byLevel.entries
                .minByOrNull { it.key.toInt() }
                ?.value
                ?.let { (it as JsonPrimitive).content }
        return if (dice == null) emptyList() else listOf(SpellDamage(dice = dice, type = "ref:damage/$type"))
    }

    private fun material(textValue: String): MaterialComponent {
        val cost = Regex("(\\d[\\d,]*)\\+?\\s*GP", RegexOption.IGNORE_CASE).find(textValue)?.groupValues?.get(1)
        return MaterialComponent(
            text = textValue,
            cost = cost?.replace(",", "")?.toIntOrNull(),
            consumed = Regex("consum", RegexOption.IGNORE_CASE).containsMatchIn(textValue),
        )
    }

    private fun castingTime(spell: String, raw: String): CastingTime? {
        val head = raw.substringBefore(", which you take ").trim()
        val condition = raw.substringAfter(", which you take ", "").ifBlank { null }
        val simple =
            when (head) {
                "Action" -> CastingTime(1, "action")
                "Bonus Action" -> CastingTime(1, "bonus")
                "Reaction" -> CastingTime(1, "reaction")
                else -> {
                    val m = Regex("^(\\d+) (minute|hour)s?$").find(head)
                    m?.let { CastingTime(it.groupValues[1].toInt(), it.groupValues[2]) }
                }
            }
        if (simple == null) {
            report.note("Spells: casting time not structured (kept in description only)", "$spell: \"$raw\"")
            return null
        }
        return simple.copy(condition = condition)
    }

    private fun range(spell: String, raw: String): SpellRange? {
        val feet = Regex("^(\\d+) feet$").find(raw)
        return when {
            raw == "Self" -> SpellRange("self")
            raw == "Touch" -> SpellRange("touch")
            raw == "Sight" -> SpellRange("sight")
            raw == "Unlimited" -> SpellRange("unlimited")
            raw == "Special" -> SpellRange("special")
            feet != null -> SpellRange("ranged", feet.groupValues[1].toInt())
            raw == "1 mile" -> SpellRange("ranged", FEET_PER_MILE)
            else -> {
                val miles = Regex("^(\\d+) miles?$").find(raw)
                if (miles != null) {
                    SpellRange("ranged", miles.groupValues[1].toInt() * FEET_PER_MILE)
                } else {
                    report.note("Spells: range not structured", "$spell: \"$raw\"")
                    null
                }
            }
        }
    }

    private fun duration(spell: String, raw: String): SpellDuration? {
        val body =
            raw
                .lowercase()
                .removePrefix(
                    "concentration, ",
                ).removePrefix("concentration ")
                .removePrefix("up to ")
                .trim()
        val timed = Regex("^(\\d+) (round|minute|hour|day)s?$").find(body)
        return when {
            raw.equals("Instantaneous", ignoreCase = true) -> SpellDuration("instant")
            raw.startsWith("Until dispelled") -> SpellDuration("until_dispelled")
            raw == "Special" -> SpellDuration("special")
            timed != null -> SpellDuration("timed", timed.groupValues[1].toInt(), timed.groupValues[2])
            else -> {
                report.note("Spells: duration not structured", "$spell: \"$raw\"")
                null
            }
        }
    }

    private companion object {
        const val FEET_PER_MILE = 5280
    }
}
