package com.herosheet.pipeline

import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityScoreTemplate
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.ChoiceSource
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.FeatGrant
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.FeatureTemplate
import com.herosheet.domain.model.Grant
import com.herosheet.domain.model.Prerequisite
import com.herosheet.domain.model.Recharge
import com.herosheet.domain.model.ResistanceGrant
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.SenseGrant
import com.herosheet.domain.model.Source
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SpellGrant
import com.herosheet.domain.model.Uses
import kotlinx.serialization.json.JsonObject

class FeatConverter(
    private val text: TextCleaner,
    private val report: Report,
) {
    fun convert(feats: List<JsonObject>): List<FeatDef> =
        feats.map { f ->
            val category =
                when (val t = f.str("type")) {
                    "fighting-style" -> "fighting_style"
                    "epic-boon" -> "epic_boon"
                    "origin", "general" -> t
                    else -> {
                        report.note("Feats: unknown category", "${f.str("name")}: $t")
                        "other"
                    }
                }
            report.count("feats: $category")
            FeatDef(
                id = id(f.str("index")!!),
                name = f.str("name")!!,
                ruleset = Ruleset.RULES_2024,
                source = Source(PACK_ID),
                description = text.clean(f.str("description").orEmpty()),
                category = category,
                prerequisites = prerequisites(f),
                repeatable = f.str("repeatable") != null,
                grants = if (f.str("index") == "ability-score-improvement") listOf(asiChoice()) else emptyList(),
            )
        }

    /** The feat's text: "Increase one ability score by 2, or two by 1" (ADR-006 rule: at most +2 per score). */
    private fun asiChoice() =
        ChoiceGrant(
            id = "asi",
            prompt = "Increase one score by 2, or two scores by 1",
            choose = 2,
            from = ChoiceSource(options = Ability.entries.map { "ref:ability/${it.id}" }),
            grant = AbilityScoreTemplate(1),
        )

    private fun prerequisites(f: JsonObject): List<Prerequisite> {
        val p = f.obj("prerequisites") ?: return emptyList()
        val out = mutableListOf<Prerequisite>()
        p.int("minimum_level")?.let { out += Prerequisite(type = "level", min = it) }
        p.str("feature_named")?.let { named ->
            out +=
                if (named == "Spellcasting") {
                    Prerequisite(type = "spellcasting")
                } else {
                    Prerequisite(type = "text", text = "Requires the $named feature")
                }
        }
        val known = setOf("minimum_level", "feature_named")
        (p.keys - known).forEach { report.note("Feats: prerequisite not mapped", "${f.str("name")}: $it") }
        return out
    }
}

class BackgroundConverter(
    private val text: TextCleaner,
    private val report: Report,
    private val proficiencies: ProficiencyMapper,
    private val equipment: EquipmentOptions,
) {
    fun convert(backgrounds: List<JsonObject>): List<BackgroundDef> =
        backgrounds.map { b ->
            val name = b.str("name")!!
            val abilities = b.arr("ability_scores").mapNotNull { Ability.fromId(it.str("index").orEmpty()) }
            val grants = mutableListOf<Grant>()
            grants +=
                ChoiceGrant(
                    id = "asi",
                    prompt =
                        "Increase one score by 2 and another by 1, or three scores by 1 " +
                            "(${abilities.joinToString(", ") { it.id.uppercase() }})",
                    choose = 3,
                    from = ChoiceSource(options = abilities.map { "ref:ability/${it.id}" }),
                    grant = AbilityScoreTemplate(1),
                )
            val feat = b.obj("feat")
            feat?.str("index")?.let { grants += FeatGrant(id(it)) }
            grants += proficiencies.grants(name, b.arr("proficiencies").mapNotNull { it.str("index") })
            report.count("backgrounds")
            val featNote = feat?.str("note")?.let { " ($it)" }.orEmpty()
            BackgroundDef(
                id = id(b.str("index")!!),
                name = name,
                ruleset = Ruleset.RULES_2024,
                source = Source(PACK_ID),
                description = feat?.let { "Origin feat: ${it.str("name")}$featNote." },
                grants = grants,
                startingEquipment = equipment.convert(name, b.arr("equipment_options")),
            )
        }
}

/**
 * Sizes the 5e-database data gets wrong. SRD 5.2.1 says the Human is "Medium ... or Small ..., chosen when you select
 * this species", but the data only lists Medium.
 */
private val SIZE_OVERRIDES = mapOf("human" to listOf("small", "medium"))

class SpeciesConverter(
    private val text: TextCleaner,
    private val report: Report,
    private val proficiencies: ProficiencyMapper,
) {
    fun convert(species: List<JsonObject>, subspecies: List<JsonObject>, traits: List<JsonObject>): List<SpeciesDef> {
        val traitByIndex = traits.associateBy { it.str("index")!! }
        return species.map { s ->
            val index = s.str("index")!!
            val sizes =
                SIZE_OVERRIDES[index]?.also {
                    report.note(
                        "Species: size corrected from the SRD text",
                        "${s.str("name")}: $it",
                    )
                }
                    ?: s.str("size")?.let { listOf(it.lowercase()) }
                    ?: s
                        .obj("size_options")
                        ?.obj("from")
                        ?.arr("options")
                        .orEmpty()
                        .mapNotNull { it.str("size")?.lowercase() }
            val features =
                s.arr("traits").mapNotNull { ref ->
                    traitByIndex[ref.str("index")]?.let { feature(it, index) }
                }
            val variants =
                subspecies.filter { it.idx("species") == index }.map { sub ->
                    variant(sub, index, traitByIndex)
                }
            report.count("species")
            if (variants.isNotEmpty()) report.count("species variants (subspecies)", variants.size)
            val lineage =
                variants.takeIf { it.isNotEmpty() }?.let { vs ->
                    val title = vs.first().name.substringBefore(":")
                    Feature(
                        id = id("$index/lineage"),
                        name = title,
                        description = "Choose one: ${vs.joinToString(", ") { it.name.substringAfter(": ") }}.",
                        grants =
                            listOf(
                                ChoiceGrant(
                                    id = "lineage",
                                    prompt = "Choose your $title",
                                    choose = 1,
                                    from = ChoiceSource(options = vs.map { it.id }),
                                    grant = FeatureTemplate,
                                ),
                            ),
                    )
                }
            SpeciesDef(
                id = id(index),
                name = s.str("name")!!,
                ruleset = Ruleset.RULES_2024,
                source = Source(PACK_ID),
                creatureType = s.str("type")?.lowercase() ?: "humanoid",
                size = sizes.ifEmpty { listOf("medium") },
                speed = s.int("speed") ?: 30,
                features = listOfNotNull(lineage) + features,
                variants = variants,
            )
        }
    }

    private fun variant(sub: JsonObject, speciesIndex: String, traitByIndex: Map<String, JsonObject>): Feature {
        val traits = sub.arr("traits").mapNotNull { traitByIndex[it.str("index")] }
        val grants = traits.flatMap { traitGrants(speciesIndex, it) }
        report.count("variants: ${if (grants.isEmpty()) "description only" else "with grants"}")
        return Feature(
            id = id("$speciesIndex/${sub.str("index")}"),
            name = sub.str("name")!!,
            description =
                traits.joinToString("\n") { "**${it.str("name")}.** ${text.clean(it.str("description").orEmpty())}" },
            grants = grants,
        )
    }

    private fun feature(trait: JsonObject, speciesIndex: String): Feature {
        val grants = traitGrants(speciesIndex, trait)
        report.count("traits: ${if (grants.isEmpty()) "description only" else "with grants"}")
        return Feature(
            id = id("$speciesIndex/${trait.str("index")}"),
            name = trait.str("name")!!,
            description = text.clean(trait.str("description").orEmpty()),
            grants = grants,
        )
    }

    /** Only data that is structured in the source (spells, proficiency choices) or stated literally in a trait. */
    private fun traitGrants(speciesIndex: String, trait: JsonObject): List<Grant> {
        val out = mutableListOf<Grant>()
        val name = trait.str("name").orEmpty()
        val description = trait.str("description").orEmpty()
        Regex("Darkvision with a range of (\\d+) feet").find(description)?.let {
            out += SenseGrant("darkvision", it.groupValues[1].toInt())
        }
        Regex("^Damage Resistance: (\\w+)$").find(name)?.let {
            out += ResistanceGrant(listOf("ref:damage/${it.groupValues[1].lowercase()}"))
        }
        trait.obj("proficiency_choices")?.let { block ->
            proficiencies.choice("$speciesIndex/$name", "skill", block)?.let { out += it }
        }
        for (sp in trait.arr("spells")) {
            val spell = sp.idx("spell") ?: continue
            val uses =
                when (sp.str("uses")) {
                    null -> null
                    "Proficiency Bonus" ->
                        when (sp.str("recovery")) {
                            "Long Rest" -> Uses("prof", Recharge.LONG_REST)
                            else -> {
                                report.note("Species spells: recovery not mapped", "$name: ${sp.str("recovery")}")
                                null
                            }
                        }
                    else -> {
                        report.note("Species spells: uses not mapped", "$name: ${sp.str("uses")}")
                        null
                    }
                }
            out += SpellGrant(ids = listOf(id(spell)), alwaysPrepared = true, uses = uses)
        }
        trait.int("speed")?.let {
            report.note("Species: speed trait not mapped (description only)", "$speciesIndex/$name: $it ft")
        }
        return out
    }
}
