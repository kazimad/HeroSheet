package com.herosheet.pipeline

import com.herosheet.domain.model.ArmorInfo
import com.herosheet.domain.model.Cost
import com.herosheet.domain.model.EquipmentChoice
import com.herosheet.domain.model.EquipmentItem
import com.herosheet.domain.model.EquipmentOption
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.ReferenceDef
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.Source
import com.herosheet.domain.model.SpellDamage
import com.herosheet.domain.model.WeaponInfo
import kotlinx.serialization.json.JsonObject

fun itemId(index: String) = id("item/$index")

fun categoryId(index: String) = id("category/$index")

class ItemConverter(
    private val text: TextCleaner,
    private val report: Report,
) {
    fun convert(equipment: List<JsonObject>, categories: List<JsonObject>): Pair<List<ItemDef>, List<ReferenceDef>> {
        val items = equipment.map(::item)
        val refs =
            categories.map {
                ReferenceDef(
                    id = categoryId(it.str("index")!!),
                    name = it.str("name")!!,
                    ruleset = Ruleset.RULES_2024,
                    source = Source(PACK_ID),
                    kind = "equipment_category",
                )
            }
        return items to refs
    }

    private fun item(e: JsonObject): ItemDef {
        val index = e.str("index")!!
        val cats = e.arr("equipment_categories").mapNotNull { it.str("index") }.toSet()
        val category =
            when {
                "shields" in cats -> "shield"
                "armor" in cats -> "armor"
                "weapons" in cats -> "weapon"
                "tools" in cats ||
                    "artisans-tools" in cats ||
                    "musical-instruments" in cats ||
                    "gaming-sets" in cats -> "tool"
                "equipment-packs" in cats -> "pack"
                else -> "gear"
            }
        report.count("items: $category")
        val cost = e.obj("cost")?.let { c -> c.int("quantity")?.let { Cost(it, c.str("unit") ?: "gp") } }
        val description =
            listOfNotNull(
                e.str("description"),
                e.arr("contents").takeIf { it.isNotEmpty() }?.let { contents ->
                    "Contents: " +
                        contents.joinToString(", ") {
                            val qty = it.int("quantity") ?: 1
                            val name = it.obj("item")?.str("name") ?: "?"
                            if (qty > 1) "$name ($qty)" else name
                        }
                },
            ).joinToString("\n").ifBlank { null }?.let(text::clean)

        return ItemDef(
            id = itemId(index),
            name = e.str("name")!!,
            ruleset = Ruleset.RULES_2024,
            source = Source(PACK_ID),
            description = description,
            tags = cats.sorted(),
            category = category,
            cost = cost,
            weight = e["weight"].double()?.takeIf { it > 0 },
            weapon = if (category == "weapon") weapon(e, cats) else null,
            armor = if (category == "armor" || category == "shield") armor(e, cats, category) else null,
        )
    }

    private fun weapon(e: JsonObject, cats: Set<String>): WeaponInfo? {
        val dmg = e.obj("damage")
        val kind =
            when {
                "simple-weapons" in cats -> "simple"
                "martial-weapons" in cats -> "martial"
                else -> null
            }
        if (dmg == null || kind == null) {
            report.note("Items: weapon without damage or kind", e.str("index")!!)
            return null
        }
        val range = e.obj("range")
        return WeaponInfo(
            kind = kind,
            range = if ("ranged-weapons" in cats) "ranged" else "melee",
            damage = SpellDamage(dmg.str("damage_dice")!!, "ref:damage/${dmg.idx("damage_type")}"),
            versatile = e.obj("two_handed_damage")?.str("damage_dice"),
            properties = e.arr("properties").mapNotNull { it.str("index") },
            mastery = e.idx("mastery"),
            normalRange = range?.int("normal"),
            longRange = range?.int("long"),
        )
    }

    private fun armor(e: JsonObject, cats: Set<String>, category: String): ArmorInfo? {
        val ac = e.obj("armor_class")
        if (ac == null) {
            report.note("Items: armor without armor_class", e.str("index")!!)
            return null
        }
        val kind =
            when {
                category == "shield" -> null
                "light-armor" in cats -> "light"
                "medium-armor" in cats -> "medium"
                "heavy-armor" in cats -> "heavy"
                else -> null
            }
        // dex_bonus=false -> no Dexterity modifier at all (cap 0); true without max_bonus -> the full modifier.
        val dexCap =
            when {
                category == "shield" -> null
                ac.bool("dex_bonus") != true -> 0
                else -> ac.int("max_bonus")
            }
        return ArmorInfo(
            kind = kind,
            baseAc = ac.int("base")!!,
            dexCap = dexCap,
            strengthReq = e.int("str_minimum")?.takeIf { it > 0 },
            stealthDisadvantage = e.bool("stealth_disadvantage") == true,
        )
    }
}

/** Starting-equipment option sets (classes and backgrounds): "(A) ... or (B) 150 GP". */
class EquipmentOptions(
    private val report: Report,
) {
    fun convert(owner: String, choices: List<JsonObject>): List<EquipmentChoice> =
        choices.map { choice ->
            val options =
                choice.obj("from")?.arr("options").orEmpty().mapIndexedNotNull { i, option ->
                    option(owner, ('A' + i).toString(), option)
                }
            EquipmentChoice(choose = choice.int("choose") ?: 1, options = options)
        }

    private fun option(owner: String, label: String, o: JsonObject): EquipmentOption? {
        val parts =
            when (o.str("option_type")) {
                "multiple" -> o.arr("items")
                else -> listOf(o)
            }
        val items = mutableListOf<EquipmentItem>()
        var gold: Int? = null
        for (p in parts) {
            when (p.str("option_type")) {
                "counted_reference" -> {
                    val of = p.obj("of")!!
                    val index = of.str("index")!!
                    val isCategory = of.str("url").orEmpty().contains("equipment-categories")
                    items += EquipmentItem(if (isCategory) categoryId(index) else itemId(index), p.int("count") ?: 1)
                }
                "money" ->
                    if (p.str("unit") == "gp") {
                        gold = (gold ?: 0) + (p.int("count") ?: 0)
                    } else {
                        report.note("Equipment: money unit not mapped", "$owner: ${p.str("unit")}")
                    }
                else ->
                    report.note(
                        "Equipment: part of an option not mapped (left out of the option)",
                        "$owner option $label: ${p.str("option_type")}",
                    )
            }
        }
        return EquipmentOption(label, items, gold)
    }
}
