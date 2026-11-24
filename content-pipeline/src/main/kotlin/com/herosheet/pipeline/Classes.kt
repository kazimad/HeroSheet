package com.herosheet.pipeline

import com.herosheet.domain.engine.SpellSlots
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.CastingProgression
import com.herosheet.domain.model.ChoiceFilter
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.ChoiceSource
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.FeatTemplate
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.Grant
import com.herosheet.domain.model.MulticlassInfo
import com.herosheet.domain.model.ProficiencyGrant
import com.herosheet.domain.model.ProficiencyTemplate
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.model.Source
import com.herosheet.domain.model.Spellcasting
import com.herosheet.domain.model.SubclassDef
import com.herosheet.domain.model.SubclassTemplate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Turns proficiency indexes of the source (`light-armor`, `skill-athletics`, ...) into our `ref:` grants. */
class ProficiencyMapper(
    private val report: Report,
) {
    fun grants(owner: String, indexes: List<String>): List<Grant> {
        val armor = mutableListOf<String>()
        val weapon = mutableListOf<String>()
        val tool = mutableListOf<String>()
        val skill = mutableListOf<String>()
        val save = mutableListOf<String>()
        for (i in indexes) {
            when {
                i == "all-armor" -> armor += listOf("light", "medium", "heavy")
                i == "light-armor" -> armor += "light"
                i == "medium-armor" -> armor += "medium"
                i == "heavy-armor" -> armor += "heavy"
                i == "shields" -> armor += "shield"
                i == "simple-weapons" -> weapon += "simple"
                i == "martial-weapons" -> weapon += "martial"
                i.startsWith("saving-throw-") -> save += i.removePrefix("saving-throw-")
                i.startsWith("skill-") -> skill += i.removePrefix("skill-")
                i.startsWith("tool-") -> tool += i.removePrefix("tool-")
                i in SPECIFIC_WEAPONS -> weapon += i
                i.endsWith("-kit") || i.endsWith("-supplies") || i.endsWith("-tools") -> tool += i
                else -> report.note("Proficiencies not mapped", "$owner: $i")
            }
        }
        return listOfNotNull(
            save.takeIf { it.isNotEmpty() }?.let { ProficiencyGrant("save", it.map { s -> "ref:save/$s" }) },
            armor.takeIf { it.isNotEmpty() }?.let { ProficiencyGrant("armor", it.map { s -> "ref:armor/$s" }) },
            weapon.takeIf { it.isNotEmpty() }?.let { ProficiencyGrant("weapon", it.map { s -> "ref:weapon/$s" }) },
            skill.takeIf { it.isNotEmpty() }?.let { ProficiencyGrant("skill", it.map { s -> "ref:skill/$s" }) },
            tool.takeIf { it.isNotEmpty() }?.let { ProficiencyGrant("tool", it.map { s -> "ref:tool/$s" }) },
        )
    }

    /** `proficiency_choices` blocks (class skills, instruments, species skills). Returns null if not representable. */
    fun choice(owner: String, choiceId: String, block: JsonObject): ChoiceGrant? {
        val options = block.obj("from")?.arr("options").orEmpty()
        val refs = options.mapNotNull { it.obj("item")?.str("index") }
        if (refs.size != options.size || refs.isEmpty()) {
            report.note("Proficiency choices not mapped", "$owner: ${block.str("desc")}")
            return null
        }
        val kind =
            when {
                refs.all { it.startsWith("skill-") } -> "skill"
                refs.all { it.startsWith("tool-") } -> "tool"
                refs.all { it in SKILL_NAMES } -> "skill"
                refs.all { it in INSTRUMENTS } -> "tool"
                else -> {
                    report.note("Proficiency choices not mapped", "$owner: ${block.str("desc")}")
                    return null
                }
            }
        val choose = block.int("choose") ?: 1
        val ids = refs.map { "ref:$kind/${it.removePrefix("skill-").removePrefix("tool-")}" }
        return ChoiceGrant(
            id = choiceId,
            prompt = "Choose $choose ${if (kind == "skill") "skill" else "tool"}${if (choose > 1) "s" else ""}",
            choose = choose,
            from = ChoiceSource(options = ids),
            grant = ProficiencyTemplate(kind),
        )
    }

    private companion object {
        val SPECIFIC_WEAPONS = setOf("scimitars", "shortswords", "hand-crossbows", "longswords", "rapiers", "whips")
        val INSTRUMENTS =
            setOf("bagpipes", "drum", "dulcimer", "flute", "horn", "lute", "lyre", "pan-flute", "shawm", "viol")
        val SKILL_NAMES =
            setOf(
                "acrobatics",
                "animal-handling",
                "arcana",
                "athletics",
                "deception",
                "history",
                "insight",
                "intimidation",
                "investigation",
                "medicine",
                "nature",
                "perception",
                "performance",
                "persuasion",
                "religion",
                "sleight-of-hand",
                "stealth",
                "survival",
            )
    }
}

class ClassConverter(
    private val text: TextCleaner,
    private val report: Report,
    private val proficiencies: ProficiencyMapper,
    private val equipment: EquipmentOptions,
) {
    fun convert(
        classes: List<JsonObject>,
        subclasses: List<JsonObject>,
        features: List<JsonObject>,
        levels: List<JsonObject>,
        spellListIds: Set<String>,
    ): Pair<List<ClassDef>, List<SubclassDef>> {
        val levelsByClass = levels.filter { it.obj("subclass") == null }.groupBy { it.idx("class")!! }
        val featureIds = mutableSetOf<String>()
        val classDefs =
            classes.map { c ->
                val index = c.str("index")!!
                val classFeatures = features.filter { it.idx("class") == index && it.obj("subclass") == null }
                classDef(
                    c,
                    classFeatures,
                    levelsByClass[index].orEmpty().sortedBy { it.int("level") },
                    featureIds,
                    spellListIds,
                )
            }
        val subclassDefs =
            subclasses.map { s ->
                val classIndex = s.idx("class")!!
                val own = features.filter { it.idx("subclass") == s.str("index") }
                subclass(s, classIndex, own, featureIds)
            }
        // The class's subclass choice is only meaningful once we know which subclass level the data uses.
        val firstLevel =
            subclassDefs.groupBy { it.classId }.mapValues { (_, v) ->
                v.minOf { sub ->
                    sub.features.minOf { f ->
                        f.level
                            ?: 3
                    }
                }
            }
        return classDefs.map { cd ->
            val level = firstLevel[cd.id] ?: cd.subclassLevel
            cd.copy(subclassLevel = level)
        } to subclassDefs
    }

    private fun classDef(
        c: JsonObject,
        classFeatures: List<JsonObject>,
        levels: List<JsonObject>,
        featureIds: MutableSet<String>,
        spellListIds: Set<String>,
    ): ClassDef {
        val index = c.str("index")!!
        val name = c.str("name")!!
        if (levels.size != 20) report.note("Classes: level rows", "$name has ${levels.size} level rows (expected 20)")

        val starting = mutableListOf<Grant>()
        c.arr("saving_throws").mapNotNull { it.str("index") }.takeIf { it.isNotEmpty() }?.let { saves ->
            starting += ProficiencyGrant("save", saves.map { "ref:save/$it" })
        }
        starting +=
            proficiencies.grants(
                name,
                c
                    .arr("proficiencies")
                    .mapNotNull {
                        it.str("index")
                    }.filterNot { it.startsWith("saving-throw-") },
            )
        c.arr("proficiency_choices").forEachIndexed { i, block ->
            val choiceId =
                if (block
                        .obj("from")
                        ?.arr("options")
                        ?.firstOrNull()
                        ?.obj("item")
                        ?.str("index")
                        ?.startsWith("skill-") ==
                    true
                ) {
                    "skills"
                } else {
                    "tools-$i"
                }
            proficiencies.choice(name, choiceId, block)?.let { starting += it }
        }

        val multi = c.obj("multi_classing")
        val requirements =
            multi
                ?.arr("prerequisites")
                .orEmpty()
                .mapNotNull { p ->
                    val ability = Ability.fromId(p.idx("ability_score").orEmpty()) ?: return@mapNotNull null
                    ability to (p.int("minimum_score") ?: return@mapNotNull null)
                }.toMap()
        if (multi?.get("prerequisite_options") != null) {
            report.note(
                "Multiclass requirements not mapped (alternatives)",
                "$name: needs one of several ability scores",
            )
        }
        val multiGrants =
            proficiencies.grants(
                "$name (multiclass)",
                multi?.arr("proficiencies").orEmpty().mapNotNull {
                    it.str("index")
                },
            )

        val spellcasting = c.obj("spellcasting")?.let { spellcasting(name, it, levels, index, spellListIds) }
        val usedColumns =
            columns(levels) +
                if (spellcasting?.progression == CastingProgression.PACT) pactColumns(levels) else emptyMap()

        val features =
            classFeatures
                .sortedWith(compareBy({ levelOf(it) }, { it.str("name") }))
                .map { feature(it, name, index, featureIds) }

        report.count("classes")
        return ClassDef(
            id = id(index),
            name = name,
            ruleset = Ruleset.RULES_2024,
            source = Source(PACK_ID),
            hitDie = c.int("hit_die")!!,
            primaryAbility =
                c.obj("primary_ability")?.arr("ability_scores").orEmpty().mapNotNull {
                    Ability.fromId(it.str("index").orEmpty())
                },
            savingThrows = c.arr("saving_throws").mapNotNull { Ability.fromId(it.str("index").orEmpty()) },
            subclassLevel = 3,
            startingGrants = starting,
            multiclass = MulticlassInfo(requirements, multiGrants),
            startingEquipment = equipment.convert(name, c.arr("starting_equipment_options")),
            spellcasting = spellcasting,
            columns = usedColumns,
            features = features,
        )
    }

    private fun spellcasting(
        name: String,
        sc: JsonObject,
        levels: List<JsonObject>,
        index: String,
        spellListIds: Set<String>,
    ): Spellcasting? {
        val ability = Ability.fromId(sc.idx("spellcasting_ability").orEmpty())
        if (ability == null) {
            report.note("Classes: spellcasting not mapped", "$name: no ability")
            return null
        }
        val rows = levels.map { it.obj("spellcasting") }
        val slots =
            rows.map { r ->
                (1..9).map { r?.int("spell_slots_level_$it") ?: 0 }.dropLastWhile { it == 0 }
            }
        val progression = detectProgression(name, slots)

        fun table(key: String): List<Int> = rows.map { it?.int(key) ?: 0 }
        val prepared = table("prepared_spells")
        val cantrips = table("cantrips_known")
        val listId = id("spell-list/$index")
        if (listId !in spellListIds) report.note("Classes: spell list missing", "$name -> $listId")
        return Spellcasting(
            ability = ability,
            progression = progression,
            preparation = "prepared",
            spellList = listId,
            cantripsKnown = if (cantrips.any { it > 0 }) cantrips else emptyList(),
            spellsPrepared = if (prepared.any { it > 0 }) JsonArray(prepared.map(::JsonPrimitive)) else null,
        )
    }

    /** The source gives slots per level, not a progression name; find the table that reproduces all 20 rows. */
    private fun detectProgression(name: String, slots: List<List<Int>>): CastingProgression {
        for (p in listOf(CastingProgression.FULL, CastingProgression.HALF, CastingProgression.THIRD)) {
            val matches =
                slots.indices.all { i ->
                    val cl = SpellSlots.casterLevel(p, i + 1, Ruleset.RULES_2024, multiclass = false)
                    SpellSlots.forCasterLevel(cl) == slots[i]
                }
            if (matches) {
                report.count("spellcasting: $p")
                return p
            }
        }
        if (slots.all { row -> row.count { n -> n > 0 } == 1 }) {
            report.count("spellcasting: PACT")
            return CastingProgression.PACT
        }
        report.note("Classes: casting progression does not match any known table (ADR-007)", name)
        return CastingProgression.NONE
    }

    /** Pact Magic slots are not a shared table: the engine reads `pact_slots` / `pact_slot_level` from the class. */
    private fun pactColumns(levels: List<JsonObject>): Map<String, List<JsonPrimitive>> {
        val rows =
            levels.map { l ->
                val sc = l.obj("spellcasting")
                (1..9).firstNotNullOfOrNull { lvl ->
                    sc?.int("spell_slots_level_$lvl")?.takeIf { it > 0 }?.let {
                        lvl to
                            it
                    }
                }
            }
        return mapOf(
            "pact_slots" to rows.map { JsonPrimitive(it?.second ?: 0) },
            "pact_slot_level" to rows.map { JsonPrimitive(it?.first ?: 0) },
        )
    }

    private fun columns(levels: List<JsonObject>): Map<String, List<JsonPrimitive>> {
        val perLevel = levels.map { flatten(it.obj("class_specific")) }
        val keys = perLevel.flatMap { it.keys }.toSortedSet()
        return keys
            .associateWith { k -> perLevel.map { it[k] ?: JsonNull } }
            .mapValues { (_, v) -> v.map { it as JsonPrimitive } }
    }

    private fun flatten(o: JsonObject?, prefix: String = ""): Map<String, JsonElement> {
        if (o == null) return emptyMap()
        val out = LinkedHashMap<String, JsonElement>()
        for ((k, v) in o) {
            when (v) {
                is JsonObject -> out += flatten(v, "$prefix${k}_")
                is JsonPrimitive -> out["$prefix$k"] = v
                else -> report.note("Class columns not mapped", "$prefix$k")
            }
        }
        return out
    }

    private fun levelOf(f: JsonObject): Int =
        f.obj("level")?.int("level") ?: f
            .obj("level")
            ?.str("index")
            ?.substringAfterLast('-')
            ?.toIntOrNull() ?: 1

    private fun feature(f: JsonObject, owner: String, ownerIndex: String, usedIds: MutableSet<String>): Feature {
        val index = f.str("index")!!
        var key = "$ownerIndex/${index.removePrefix("$ownerIndex-")}"
        val level = levelOf(f)
        if (!usedIds.add(key)) {
            key = "$key-$level"
            check(usedIds.add(key)) { "Duplicate feature id $key" }
        }
        val description = text.clean(f.str("description").orEmpty())
        val grants =
            featureGrants(
                owner,
                f.str("name")!!,
                description,
                ownerIndex,
                subclassChoice =
                    f.obj("subclass") == null,
            )
        report.count("features: ${if (grants.isEmpty()) "description only" else "with grants"}")
        return Feature(id = id(key), name = f.str("name")!!, level = level, description = description, grants = grants)
    }

    /**
     * Only structural cases are mapped: the subclass pick, and the feat picks that the feature text names outright
     * ("gain the Ability Score Improvement feat", "a Fighting Style feat", "an Epic Boon feat").
     */
    private fun featureGrants(
        owner: String,
        name: String,
        description: String,
        classIndex: String,
        subclassChoice: Boolean,
    ): List<Grant> {
        if (subclassChoice && name == "$owner Subclass") {
            return listOf(
                ChoiceGrant(
                    id = "subclass",
                    prompt = "Choose your $owner subclass",
                    choose = 1,
                    from = ChoiceSource(filter = ChoiceFilter(type = "subclass", tags = listOf(classIndex))),
                    grant = SubclassTemplate,
                ),
            )
        }
        val category =
            when {
                "Ability Score Improvement feat" in description -> "general"
                "Fighting Style feat" in description -> "fighting_style"
                "Epic Boon feat" in description -> "epic_boon"
                else -> null
            }
        return if (category == null) {
            emptyList()
        } else {
            listOf(
                ChoiceGrant(
                    id = "feat-$category",
                    prompt = "Choose a ${category.replace('_', ' ')} feat",
                    choose = 1,
                    from = ChoiceSource(filter = ChoiceFilter(type = "feat", category = category)),
                    grant = FeatTemplate,
                ),
            )
        }
    }

    private fun subclass(
        s: JsonObject,
        classIndex: String,
        own: List<JsonObject>,
        usedIds: MutableSet<String>,
    ): SubclassDef {
        val index = s.str("index")!!
        val fromFeatures =
            own
                .sortedWith(
                    compareBy({ levelOf(it) }, { it.str("name") }),
                ).map { feature(it, s.str("name")!!, index, usedIds) }
        val features =
            fromFeatures.ifEmpty {
                report.note("Subclasses: used embedded features", s.str("name")!!)
                s.arr("features").map { f ->
                    Feature(
                        id = id("$index/${slug(f.str("name")!!)}"),
                        name = f.str("name")!!,
                        level = f.int("level"),
                        description = text.clean(f.str("description").orEmpty()),
                    )
                }
            }
        report.count("subclasses")
        return SubclassDef(
            id = id(index),
            name = s.str("name")!!,
            ruleset = Ruleset.RULES_2024,
            source = Source(PACK_ID),
            description = s.str("description")?.let(text::clean),
            tags = listOf(classIndex),
            classId = id(classIndex),
            features = features,
        )
    }
}
