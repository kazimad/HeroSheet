package com.herosheet.domain.engine

import com.herosheet.domain.formula.FormulaContext
import com.herosheet.domain.formula.Formulas
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityScoreGrant
import com.herosheet.domain.model.AbilityScoreTemplate
import com.herosheet.domain.model.ActionGrant
import com.herosheet.domain.model.ArmorClassGrant
import com.herosheet.domain.model.AttackGrant
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.CastingProgression
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.FeatGrant
import com.herosheet.domain.model.FeatTemplate
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.FeatureTemplate
import com.herosheet.domain.model.Grant
import com.herosheet.domain.model.GrantTemplate
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.ItemTemplate
import com.herosheet.domain.model.ModifierGrant
import com.herosheet.domain.model.ProficiencyGrant
import com.herosheet.domain.model.ProficiencyTemplate
import com.herosheet.domain.model.ResistanceGrant
import com.herosheet.domain.model.ResourceGrant
import com.herosheet.domain.model.SenseGrant
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SpeedGrant
import com.herosheet.domain.model.SpellGrant
import com.herosheet.domain.model.SpellTemplate
import com.herosheet.domain.model.SubclassDef
import com.herosheet.domain.model.SubclassTemplate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.min

/**
 * Pure rules engine implementing "How the sheet is computed" (docs/data-model/README.md §15):
 * collect active features -> apply grants -> derived values -> modifiers -> overrides.
 *
 * Unknown IDs never crash the computation: they are reported in [CharacterSheet.unresolved].
 * Malformed formulas throw [com.herosheet.domain.formula.FormulaException] naming the entity.
 */
class CharacterEngine(
    private val index: ContentIndex,
) {
    private class Variant(
        val feature: Feature,
        val classLevel: Int,
        val cls: ClassDef?,
        val sourceId: String,
    )

    private class Active(
        val key: String,
        val feature: Feature,
        val classLevel: Int,
        val cls: ClassDef?,
        val sourceId: String,
        val listed: Boolean = true,
    )

    private class Pending<T>(
        val grant: T,
        val classLevel: Int,
        val cls: ClassDef?,
        val sourceId: String,
        /** Feature or item name, shown in stat breakdowns. */
        val sourceName: String = sourceId,
        val sourceText: String = "",
    )

    fun compute(character: Character): CharacterSheet {
        val b = character.build
        val unresolved = mutableSetOf<String>()
        val warnings = mutableListOf<String>()
        val pending = mutableListOf<PendingChoice>()
        val choiceInfos = mutableListOf<ChoiceInfo>()

        fun lookup(id: String): Entity? = index[id].also { if (it == null) unresolved += id }

        fun <T : Entity> lookupAs(id: String, cast: (Entity) -> T?): T? {
            val entity = lookup(id) ?: return null
            return cast(entity) ?: run {
                unresolved += id
                warnings += "$id exists but has an unexpected type (${entity::class.simpleName})."
                null
            }
        }

        fun noteRef(id: String) {
            if (!id.startsWith("ref:")) lookup(id)
        }

        val classes = b.classes
        val totalLevel = classes.sumOf { it.level }.coerceAtLeast(1)
        if (classes.any { it.level !in 1..20 } || classes.sumOf { it.level } > 20) {
            warnings += "Class levels should be within 1..20 (total at most 20)."
        }
        val prof = 2 + (totalLevel - 1) / 4

        // 1. Collect active features.
        val active = mutableListOf<Active>()

        fun addOwner(
            id: String,
            name: String,
            grants: List<Grant>,
            level: Int,
            cls: ClassDef?,
            listed: Boolean = true,
            description: String? = null,
        ) {
            val feature = Feature(id = id, name = name, description = description.orEmpty(), grants = grants)
            active += Active(id, feature, level, cls, id, listed)
        }

        val species = lookupAs(b.speciesId) { it as? SpeciesDef }
        species?.features?.forEach { active += Active(it.id, it, totalLevel, null, species.id) }
        val size = species?.let { sizeOf(it, b.choices, choiceInfos, pending) }
        val background = lookupAs(b.backgroundId) { it as? BackgroundDef }
        background?.let { addOwner(it.id, it.name, it.grants, totalLevel, null) }

        val classDefs = classes.map { cl -> lookupAs(cl.classId) { it as? ClassDef } }
        val subclassDefs = MutableList<SubclassDef?>(classes.size) { null }
        classes.forEachIndexed { i, cl ->
            val cls = classDefs[i] ?: return@forEachIndexed
            val classGrants = if (i == 0) cls.startingGrants else cls.multiclass?.grants.orEmpty()
            if (classGrants.isNotEmpty()) {
                addOwner(cls.id, CLASS_PROFICIENCIES, classGrants, cl.level, cls, listed = false)
            }
            cls.features
                .filter { (it.level ?: 1) <= cl.level }
                .forEach { active += Active(it.id, it, cl.level, cls, cls.id) }
            val sub = cl.subclassId?.let { id -> lookupAs(id) { it as? SubclassDef } }
            subclassDefs[i] = sub
            sub
                ?.features
                ?.filter { (it.level ?: 1) <= cl.level }
                ?.forEach { active += Active(it.id, it, cl.level, cls, sub.id) }
        }
        for (ft in b.feats) {
            val feat = lookupAs(ft.id) { it as? FeatDef } ?: continue
            addOwner(feat.id, feat.name, feat.grants, totalLevel, null, description = feat.description)
        }
        // Equipped items give their grants: magic items from content, and the effects of custom items. "Equipped" stands
        // for worn and, where the item needs it, attuned (attunement slots are not tracked).
        character.state.inventory.forEachIndexed { position, entry ->
            if (!entry.equipped) return@forEachIndexed
            val item = entry.id?.let { index.find<ItemDef>(it) }
            val grants = item?.magic?.grants.orEmpty() + entry.grants
            if (grants.isEmpty()) return@forEachIndexed
            val key = item?.id ?: "custom/$position"
            addOwner("$key@item", item?.name ?: entry.name ?: "Custom item", grants, totalLevel, null, listed = false)
        }

        // Picks of feat / subclass / variant choices activate what was picked. Newly activated features may carry
        // choices of their own, so keep scanning until nothing new appears.
        // Variants a `feature` choice can activate, with the context they run in (class level for formulas).
        val variantPool = mutableMapOf<String, Variant>()
        species?.variants?.forEach { variantPool[it.id] = Variant(it, totalLevel, null, species.id) }
        classes.forEachIndexed { i, cl ->
            val cls = classDefs[i] ?: return@forEachIndexed
            cls.variants.forEach { variantPool[it.id] = Variant(it, cl.level, cls, cls.id) }
            subclassDefs[i]?.let { sub ->
                sub.variants.forEach { variantPool[it.id] = Variant(it, cl.level, cls, sub.id) }
            }
        }
        val activated = active.map { it.key }.toMutableSet()
        var scan = 0

        fun activateFeat(id: String, via: String) {
            val feat = lookupAs(id) { it as? FeatDef } ?: return
            // A feat picked or granted and also listed in build.feats counts once; repeatable ones may repeat.
            if (!feat.repeatable && b.feats.any { it.id == id }) return
            if (!activated.add(if (feat.repeatable) "${feat.id}@$via" else "${feat.id}@feat")) return
            // Every further pick of a repeatable feat has choices of its own; the first keeps the plain key.
            val key = if (active.any { it.key == feat.id }) "${feat.id}@$via" else feat.id
            val feature = Feature(feat.id, feat.name, description = feat.description.orEmpty(), grants = feat.grants)
            active += Active(key, feature, totalLevel, null, feat.id)
        }
        while (scan < active.size) {
            val a = active[scan++]
            a.feature.grants
                .filterIsInstance<FeatGrant>()
                .forEach { activateFeat(it.id, a.key) }
            for (g in a.feature.grants.filterIsInstance<ChoiceGrant>()) {
                val picks = b.choices["${a.key}#${g.id}"].orEmpty()
                when (g.grant) {
                    FeatureTemplate ->
                        picks.forEach { id ->
                            variantPool[id]?.takeIf { activated.add(it.feature.id) }?.let { v ->
                                active += Active(v.feature.id, v.feature, v.classLevel, v.cls, v.sourceId)
                            }
                        }
                    FeatTemplate -> picks.forEach { activateFeat(it, a.key) }
                    SubclassTemplate ->
                        picks.firstOrNull()?.let { id ->
                            val ci = classDefs.indexOfFirst { it?.id == a.cls?.id }
                            val sub = lookupAs(id) { it as? SubclassDef }
                            if (ci >= 0 &&
                                sub != null &&
                                classes[ci].subclassId == null &&
                                activated.add("${sub.id}@sub")
                            ) {
                                subclassDefs[ci] = sub
                                sub.variants.forEach {
                                    variantPool[it.id] = Variant(it, classes[ci].level, a.cls, sub.id)
                                }
                                sub.features
                                    .filter { (it.level ?: 1) <= classes[ci].level }
                                    .forEach { active += Active(it.id, it, classes[ci].level, a.cls, sub.id) }
                            }
                        }
                    else -> Unit
                }
            }
        }

        // `replaces`: an active feature replaces another one, which then contributes nothing.
        val replaced = active.mapNotNull { it.feature.replaces }.toSet()
        val effective = active.filter { it.feature.id !in replaced }

        // 2. Apply grants.
        val scores = Ability.entries.associateWith { b.abilityScores.base[it] ?: 10 }.toMutableMap()
        val profs = mutableMapOf<String, MutableSet<String>>()
        val expertise = mutableSetOf<String>()
        val resources = mutableListOf<Pending<ResourceGrant>>()
        val modifiers = mutableListOf<Pending<ModifierGrant>>()
        val actions = mutableListOf<Pending<ActionGrant>>()
        val speedGrants = mutableListOf<Pending<SpeedGrant>>()
        val attackGrants = mutableListOf<Pending<AttackGrant>>()
        val acGrants = mutableListOf<Pending<ArmorClassGrant>>()

        /** Proficiency id to where it comes from: choice key (null for fixed grants) and source name. */
        val profSources = mutableMapOf<String, MutableList<Pair<String?, String>>>()

        fun sourceName(a: Active) =
            if (a.listed) {
                a.feature.name
            } else {
                index[a.sourceId]?.name ?: a.feature.name
            }
        val alwaysPrepared = mutableSetOf<String>()
        val granted = mutableSetOf<String>()
        val senses = mutableMapOf<String, Int>()
        val resist = mutableSetOf<String>()

        /** Increases that go above 20 (Primal Champion), applied after every pick that stops at 20. */
        val beyondCap = mutableListOf<AbilityScoreGrant>()

        fun raise(g: AbilityScoreGrant) {
            for ((ab, amount) in g.bonus) {
                val raised = scores.getValue(ab) + amount
                scores[ab] = if (g.max != null) min(raised, maxOf(g.max, scores.getValue(ab))) else raised
            }
        }

        val expertiseKeys = mutableSetOf<String>()
        for (a in effective) {
            for (g in a.feature.grants) {
                when (g) {
                    is ProficiencyGrant -> {
                        profs.getOrPut(g.kind) { mutableSetOf() }.addAll(g.ids)
                        g.ids.forEach { profSources.getOrPut(it) { mutableListOf() } += null to sourceName(a) }
                        if (g.expertise) expertise.addAll(g.ids)
                    }
                    is ChoiceGrant -> {
                        val key = "${a.key}#${g.id}"
                        if ((g.grant as? ProficiencyTemplate)?.expertise == true) expertiseKeys += key
                        val picked = b.choices[key].orEmpty()
                        choiceInfos +=
                            ChoiceInfo(
                                key = key,
                                prompt = g.prompt,
                                choose = g.choose,
                                picked = picked,
                                options =
                                    ChoiceOptions.forChoice(g, index).map { o ->
                                        variantPool[o.id]?.let { o.copy(name = it.feature.name) } ?: o
                                    },
                                repeatable = g.grant is AbilityScoreTemplate,
                                kind = templateKind(g.grant),
                                sourceName = a.feature.name,
                            )
                        if (picked.isEmpty()) {
                            pending += PendingChoice(key, g.prompt, g.choose, 0, PendingReason.MISSING)
                            continue
                        }
                        if (picked.size != g.choose) {
                            pending +=
                                PendingChoice(
                                    key,
                                    g.prompt,
                                    g.choose,
                                    picked.size,
                                    PendingReason.INCOMPLETE,
                                    "picked ${picked.size} of ${g.choose}",
                                )
                        }
                        val offered = g.from.options
                        if (offered != null) {
                            val bad = picked.filter { it !in offered }.distinct()
                            if (bad.isNotEmpty()) {
                                pending +=
                                    PendingChoice(
                                        key,
                                        g.prompt,
                                        g.choose,
                                        picked.size,
                                        PendingReason.INVALID,
                                        "not offered: ${bad.joinToString()}",
                                    )
                            }
                        }
                        when (val t = g.grant) {
                            is ProficiencyTemplate -> {
                                profs.getOrPut(t.kind) { mutableSetOf() }.addAll(picked)
                                picked.forEach {
                                    profSources.getOrPut(it) { mutableListOf() } += key to a.feature.name
                                }
                                if (t.expertise) expertise.addAll(picked)
                            }
                            is AbilityScoreTemplate -> {
                                // Rule (ADR-006): no single score may be raised by more than +2 by one choice.
                                val perAbility = picked.groupingBy { it }.eachCount()
                                if (perAbility.values.any { it * t.amount > 2 }) {
                                    pending +=
                                        PendingChoice(
                                            key,
                                            g.prompt,
                                            g.choose,
                                            picked.size,
                                            PendingReason.INVALID,
                                            "a score cannot be raised by more than 2 with one choice",
                                        )
                                }
                                for (p in picked) {
                                    Ability.fromId(p.substringAfterLast('/'))?.let { ab ->
                                        val current = scores.getValue(ab)
                                        // Never above the cap, but never lower a score that already exceeds it.
                                        scores[ab] = min(current + t.amount, maxOf(t.max, current))
                                    }
                                }
                            }
                            is SpellTemplate -> {
                                picked.forEach(::noteRef)
                                if (t.alwaysPrepared) alwaysPrepared += picked else granted += picked
                            }
                            FeatureTemplate -> picked.filter { it !in variantPool }.forEach(::noteRef)
                            FeatTemplate, SubclassTemplate, ItemTemplate -> picked.forEach(::noteRef)
                        }
                    }
                    is AbilityScoreGrant ->
                        if ((g.max ?: 0) > ABILITY_CAP) beyondCap += g else raise(g)
                    is SpellGrant -> {
                        g.ids.forEach { lookup(it) }
                        if (g.alwaysPrepared) alwaysPrepared += g.ids else granted += g.ids
                    }
                    is ResourceGrant ->
                        resources += Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name)
                    is ModifierGrant -> modifiers += Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name)
                    is SenseGrant -> senses[g.sense] = maxOf(senses[g.sense] ?: 0, g.range)
                    is SpeedGrant -> speedGrants += Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name)
                    is ResistanceGrant -> resist += g.damageTypes
                    is FeatGrant -> Unit // activated while collecting features
                    is ActionGrant ->
                        actions +=
                            Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name, a.feature.description)
                    is AttackGrant -> attackGrants += Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name)
                    is ArmorClassGrant -> acGrants += Pending(g, a.classLevel, a.cls, a.feature.id, a.feature.name)
                }
            }
        }

        beyondCap.forEach(::raise)

        fun ctx(classLevel: Int, cls: ClassDef?): FormulaContext {
            val vars =
                mutableMapOf(
                    "level" to totalLevel.toDouble(),
                    "class_level" to classLevel.toDouble(),
                    "prof" to prof.toDouble(),
                )
            for (ab in Ability.entries) {
                vars[ab.id] = scores.getValue(ab).toDouble()
                vars["${ab.id}_mod"] = mod(scores.getValue(ab)).toDouble()
            }
            val spellAbility =
                cls?.spellcasting?.ability
                    ?: classDefs.firstNotNullOfOrNull { it?.spellcasting?.ability }
            if (spellAbility != null) vars["spell_mod"] = mod(scores.getValue(spellAbility)).toDouble()
            val cols =
                cls?.let { c ->
                    c.columns.mapValues { (_, cells) -> cells.getOrNull(classLevel - 1)?.asDouble() }
                }
            return FormulaContext(vars, cols)
        }

        fun eval(formula: String, classLevel: Int, cls: ClassDef?, entityId: String): Int =
            Formulas.evaluateInt(formula, ctx(classLevel, cls), entityId)

        // Worn armor and Shield: some modifiers and AC formulas depend on them.
        val unresolvedInventory = mutableListOf<String>()
        var armor: ItemDef? = null
        var shieldBonus = 0
        val shieldParts = mutableListOf<StatPart>()
        for (entry in character.state.inventory.filter { it.equipped && it.id != null }) {
            val item = index.find<ItemDef>(entry.id!!)
            if (item == null) {
                unresolvedInventory += entry.id
                continue
            }
            when {
                item.category == "armor" && item.armor != null -> armor = item
                item.category == "shield" -> {
                    val bonus = item.armor?.baseAc ?: 2
                    shieldBonus += bonus
                    shieldParts += StatPart(item.name, bonus)
                }
            }
        }
        val heavyArmor = armor?.armor?.dexCap == 0
        val holdsShield = shieldParts.isNotEmpty()

        /** Whether a `when` condition holds; null for one the engine does not know. */
        fun holds(condition: String): Boolean? =
            when (condition) {
                // Auras apply only to the character itself in the MVP (ADR-008).
                "aura" -> true
                "armored" -> armor != null
                "unarmored" -> armor == null
                "unarmored_no_shield" -> armor == null && !holdsShield
                "no_heavy_armor" -> !heavyArmor
                else -> null
            }

        // 3. Derived values.
        val mods = Ability.entries.associateWith { mod(scores.getValue(it)) }

        val modTotals = mutableMapOf<String, Int>()
        val modParts = mutableMapOf<String, MutableList<StatPart>>()
        val conditional = mutableListOf<ConditionalModifier>()
        for (m in modifiers) {
            val value = eval(m.grant.value, m.classLevel, m.cls, m.sourceId)
            val cond = m.grant.condition
            val applies = if (cond == null) true else holds(cond)
            if (applies == false) continue
            if (applies == true) {
                modTotals[m.grant.target] = (modTotals[m.grant.target] ?: 0) + value
                modParts.getOrPut(m.grant.target) { mutableListOf() } += StatPart(m.sourceName, value)
            } else {
                conditional += ConditionalModifier(m.grant.target, value, cond.orEmpty(), m.sourceId)
            }
        }

        fun modOf(target: String) = modTotals[target] ?: 0
        val overrides = character.overrides.associate { it.target to it.value }

        fun ov(target: String, computed: Int) = overrides[target] ?: computed

        /** Base parts, then the unconditional modifiers on [target], then a manual override if there is one. */
        fun parts(target: String, base: List<StatPart>): List<StatPart> =
            base + modParts[target].orEmpty() +
                listOfNotNull(
                    overrides[target]?.let {
                        StatPart("Manual override", it, StatPartKind.OVERRIDE, StatTerm.MANUAL_OVERRIDE)
                    },
                )

        // Hit points.
        var hp = 0
        val hitDice = mutableMapOf<Int, Int>()
        classes.forEachIndexed { i, cl ->
            val cls = classDefs[i] ?: return@forEachIndexed
            val die = cls.hitDie
            hitDice[die] = (hitDice[die] ?: 0) + cl.level
            for (lvl in 1..cl.level) {
                val base =
                    when {
                        i == 0 && lvl == 1 -> die
                        cl.hpRolls.size >= lvl -> cl.hpRolls[lvl - 1]
                        else -> die / 2 + 1
                    }
                hp += base + mods.getValue(Ability.CON)
            }
        }
        val hpMax = ov("hp_max", hp + modOf("hp_max"))

        // Saves and skills.
        val saveProfs = profs["save"].orEmpty()
        val saves =
            Ability.entries.associateWith { ab ->
                ov(
                    "save:${ab.id}",
                    mods.getValue(ab) + (if ("ref:save/${ab.id}" in saveProfs) prof else 0) + modOf("save:${ab.id}"),
                )
            }
        val skillProfs = profs["skill"].orEmpty()
        val skills =
            SKILL_ABILITIES.mapKeys { "ref:skill/${it.key}" }.entries.associate { (id, ab) ->
                val short = id.substringAfterLast('/')
                val proficient = id in skillProfs
                val expert = id in expertise
                val bonus =
                    mods.getValue(ab) + (
                        if (expert) {
                            prof * 2
                        } else if (proficient) {
                            prof
                        } else {
                            0
                        }
                    ) +
                        modOf("skill:$short") + modOf("skill:$id") +
                        if (proficient || expert) 0 else modOf("skill:unproficient")
                id to SkillBonus(id, ab, ov("skill:$short", bonus), proficient || expert, expert)
            }

        // Spellcasting.
        val casterEntries =
            classes.mapIndexedNotNull { i, cl ->
                classDefs[i]?.let { cls ->
                    (cls.spellcasting ?: subclassDefs[i]?.spellcasting)?.let { sc -> Triple(cl, cls, sc) }
                }
            }
        val slotCasters =
            casterEntries.filter {
                it.third.progression in
                    setOf(CastingProgression.FULL, CastingProgression.HALF, CastingProgression.THIRD)
            }
        val multiclassCasting = slotCasters.size > 1
        val casterLevel =
            slotCasters.sumOf { (cl, _, sc) ->
                SpellSlots.casterLevel(sc.progression, cl.level, character.ruleset, multiclassCasting)
            }
        val slots = SpellSlots.forCasterLevel(casterLevel)
        val pact =
            casterEntries.firstOrNull { it.third.progression == CastingProgression.PACT }?.let { (cl, cls, _) ->
                val count =
                    cls.columns["pact_slots"]
                        ?.getOrNull(cl.level - 1)
                        ?.asDouble()
                        ?.toInt()
                val level =
                    cls.columns["pact_slot_level"]
                        ?.getOrNull(cl.level - 1)
                        ?.asDouble()
                        ?.toInt()
                if (count != null && level != null && count > 0) PactSlots(count, level) else null
            }
        val casting =
            casterEntries.map { (cl, cls, sc) ->
                val abilityMod = mods.getValue(sc.ability)
                ClassSpellcasting(
                    classId = cls.id,
                    ability = sc.ability,
                    spellDc = ov("spell_dc", 8 + prof + abilityMod + modOf("spell_dc")),
                    spellAttack = ov("spell_attack", prof + abilityMod + modOf("spell_attack")),
                    cantripsKnown = sc.cantripsKnown.getOrNull(cl.level - 1),
                    spellsPrepared =
                        when (val sp = sc.spellsPrepared) {
                            null, JsonNull -> null
                            is JsonArray -> sp.getOrNull(cl.level - 1)?.let { (it as? JsonPrimitive)?.intOrNull }
                            is JsonPrimitive -> eval(sp.content, cl.level, cls, cls.id)
                            else -> null
                        },
                    spellList = sc.spellList,
                )
            }

        // Resources, actions, speed.
        val resourceInfos =
            resources.map { r ->
                ResourceInfo(
                    id = r.grant.id,
                    name = r.grant.name.ifEmpty { r.sourceName },
                    max = eval(r.grant.max, r.classLevel, r.cls, r.sourceId),
                    recharge = r.grant.recharge,
                    die = r.grant.die,
                    sourceId = r.sourceId,
                )
            }
        val actionInfos =
            actions.map { a ->
                ActionInfo(
                    name = a.grant.name.ifEmpty { a.sourceName },
                    actionType = a.grant.actionType,
                    description = a.grant.description.ifEmpty { a.sourceText },
                    maxUses = a.grant.uses?.let { eval(it.max, a.classLevel, a.cls, a.sourceId) },
                    recharge = a.grant.uses?.recharge,
                    resourceId = a.grant.uses?.resourceId,
                    sourceId = a.sourceId,
                )
            }
        val speeds = mutableMapOf("walk" to (species?.speed ?: 30))
        var walkBase =
            StatPart(
                species?.name?.let { "Species: $it" } ?: "Default speed",
                speeds.getValue("walk"),
                StatPartKind.BASE,
                if (species != null) StatTerm.SPECIES else StatTerm.DEFAULT_SPEED,
                species?.name,
            )
        for (s in speedGrants.filter { it.grant.mode == "walk" }) {
            speeds["walk"] = eval(s.grant.value, s.classLevel, s.cls, s.sourceId)
            walkBase = StatPart(s.sourceName, speeds.getValue("walk"), StatPartKind.BASE)
        }
        speeds["walk"] = ov("speed", speeds.getValue("walk") + modOf("speed"))
        // Other modes come after walking, so "equal to your Speed" includes every bonus to it.
        val movementParts = mutableMapOf<String, StatPart>()
        for (s in speedGrants.filter { it.grant.mode != "walk" }) {
            val value =
                Formulas.evaluateInt(
                    s.grant.value,
                    ctx(s.classLevel, s.cls).withVariable("speed", speeds.getValue("walk").toDouble()),
                    s.sourceId,
                )
            if (value > (speeds[s.grant.mode] ?: 0)) {
                speeds[s.grant.mode] = value
                movementParts[StatKeys.movement(s.grant.mode)] = StatPart(s.sourceName, value, StatPartKind.BASE)
            }
        }

        // Armor class from equipped inventory.
        val dex = mods.getValue(Ability.DEX)
        // The best Unarmored Defense style formula that beats the plain 10 + Dexterity.
        val acFormula =
            if (armor != null) {
                null
            } else {
                acGrants
                    .filter { it.grant.shield || !holdsShield }
                    .map { it.sourceName to eval(it.grant.value, it.classLevel, it.cls, it.sourceId) }
                    .filter { it.second > 10 + dex }
                    .maxByOrNull { it.second }
            }
        val baseAc =
            armor?.armor?.let { a -> a.baseAc + (a.dexCap?.let { if (it == 0) 0 else min(dex, it) } ?: dex) }
                ?: acFormula?.second
                ?: (10 + dex)
        val ac = ov("ac", baseAc + shieldBonus + modOf("ac"))
        val acBase =
            armor?.armor?.let { a ->
                val dexPart =
                    when (val cap = a.dexCap) {
                        0 ->
                            StatPart(
                                "Dexterity modifier (not added with heavy armor)",
                                0,
                                term = StatTerm.DEX_MODIFIER_HEAVY_ARMOR,
                            )
                        null -> StatPart("Dexterity modifier", dex, term = StatTerm.DEX_MODIFIER)
                        else -> {
                            val max = if (cap >= 0) "+$cap" else "$cap"
                            StatPart(
                                "Dexterity modifier (max $max)",
                                min(dex, cap),
                                term = StatTerm.DEX_MODIFIER_MAX,
                                arg = max,
                            )
                        }
                    }
                listOfNotNull(StatPart(armor!!.name, a.baseAc, StatPartKind.BASE), dexPart)
            }
                ?: acFormula?.let { listOf(StatPart(it.first, it.second, StatPartKind.BASE)) }
                ?: listOf(
                    StatPart("Unarmored", 10, StatPartKind.BASE, StatTerm.UNARMORED),
                    StatPart("Dexterity modifier", dex, term = StatTerm.DEX_MODIFIER),
                )
        val breakdown =
            mapOf(
                StatKeys.AC to parts("ac", acBase + shieldParts),
                StatKeys.INITIATIVE to
                    parts(
                        "initiative",
                        listOf(
                            StatPart(
                                "Dexterity modifier",
                                mods.getValue(Ability.DEX),
                                StatPartKind.BASE,
                                StatTerm.DEX_MODIFIER,
                            ),
                        ),
                    ),
                StatKeys.SPEED to parts("speed", listOf(walkBase)),
                StatKeys.PROFICIENCY to
                    listOf(
                        StatPart(
                            "Character level $totalLevel",
                            prof,
                            StatPartKind.BASE,
                            StatTerm.CHARACTER_LEVEL,
                            "$totalLevel",
                        ),
                    ),
            ) + movementParts.mapValues { listOf(it.value) }

        val attacks =
            attackGrants.filter { a -> a.grant.condition?.let { holds(it) } != false }.map { a ->
                val ability =
                    when (a.grant.ability) {
                        "dex" -> dex
                        "finesse" -> maxOf(dex, mods.getValue(Ability.STR))
                        else -> mods.getValue(Ability.STR)
                    }
                AttackInfo(
                    name = a.grant.name.ifEmpty { a.sourceName },
                    toHit = ability + prof + modOf("attack"),
                    count = a.grant.count,
                    die = eval(a.grant.die, a.classLevel, a.cls, a.sourceId),
                    damageBonus = ability + modOf("damage"),
                    damageType = a.grant.damageType,
                    unarmed = a.grant.unarmed,
                    sourceId = a.sourceId,
                )
            }

        // A proficiency the character already has is wasted when picked again; the pickers say so.
        val choicesWithSources =
            choiceInfos.map { info ->
                if (info.kind != "proficiency") return@map info
                if (info.key in expertiseKeys) {
                    // Expertise goes on top of a proficiency, so only skills the character has are offered.
                    val skills = profs["skill"].orEmpty()
                    return@map info.copy(
                        options =
                            info.options.filter { o ->
                                !o.id.startsWith("ref:skill/") ||
                                    o.id in info.picked ||
                                    (o.id in skills && o.id !in expertise)
                            },
                    )
                }
                val taken =
                    info.options
                        .mapNotNull { o ->
                            profSources[o.id]?.firstOrNull { it.first != info.key }?.let { o.id to it.second }
                        }.toMap()
                if (taken.isEmpty()) info else info.copy(alreadyHas = taken)
            }

        val features =
            effective
                .filter { it.listed }
                .map {
                    ActiveFeature(
                        it.feature.id,
                        it.feature.name,
                        it.feature.description,
                        it.feature.level,
                        it.sourceId,
                        it.feature.hidden,
                    )
                }

        return CharacterSheet(
            level = totalLevel,
            proficiencyBonus = prof,
            abilityScores = scores,
            abilityMods = mods,
            hpMax = hpMax,
            hitDice = hitDice,
            saves = saves,
            proficiencies = profs,
            expertise = expertise,
            skills = skills,
            initiative = ov("initiative", mods.getValue(Ability.DEX) + modOf("initiative")),
            armorClass = ac,
            breakdown = breakdown,
            speeds = speeds,
            senses = senses,
            resistances = resist,
            resources = resourceInfos,
            spellSlots = slots,
            pactSlots = pact,
            spellcasting = casting,
            alwaysPrepared = alwaysPrepared,
            grantedSpells = granted,
            actions = actionInfos,
            features = features,
            attackModifier = modOf("attack"),
            damageModifier = modOf("damage"),
            conditionalModifiers = conditional,
            pendingChoices = pending,
            choices = choicesWithSources,
            attacks = attacks,
            rangedAttackModifier = modOf("attack:ranged"),
            unresolved = unresolved.sorted(),
            unresolvedInventory = unresolvedInventory.distinct(),
            warnings = warnings,
            size = size,
        )
    }

    /**
     * The character's size. A species with several sizes (Human, Tiefling: Small or Medium) asks for one with a
     * regular choice keyed `<speciesId>#size`, so the builder and "Needs decision" offer it like any other choice.
     */
    private fun sizeOf(
        species: SpeciesDef,
        choices: Map<String, List<String>>,
        choiceInfos: MutableList<ChoiceInfo>,
        pending: MutableList<PendingChoice>,
    ): String? {
        val sizes = species.size
        if (sizes.size <= 1) return sizes.firstOrNull() ?: "medium"
        val key = "${species.id}#$SIZE_CHOICE"
        val prompt = SIZE_PROMPT
        val picked = choices[key].orEmpty()
        choiceInfos +=
            ChoiceInfo(
                key = key,
                prompt = prompt,
                choose = 1,
                picked = picked,
                options = sizes.map { ChoiceOption("$SIZE_REF$it", it.replaceFirstChar(Char::uppercase)) },
                repeatable = false,
                kind = SIZE_CHOICE,
                sourceName = species.name,
            )
        val chosen = picked.singleOrNull()?.removePrefix(SIZE_REF)
        if (chosen in sizes) return chosen
        pending +=
            if (picked.isEmpty()) {
                PendingChoice(key, prompt, 1, 0, PendingReason.MISSING)
            } else {
                PendingChoice(key, prompt, 1, picked.size, PendingReason.INVALID, "pick one of ${sizes.joinToString()}")
            }
        return null
    }

    private fun JsonPrimitive.asDouble(): Double? =
        if (this is JsonNull) {
            null
        } else {
            doubleOrNull
                ?: contentOrNull?.toDoubleOrNull()
        }

    private fun templateKind(t: GrantTemplate): String =
        when (t) {
            is ProficiencyTemplate -> "proficiency"
            is AbilityScoreTemplate -> "ability_score"
            is SpellTemplate -> "spell"
            FeatTemplate -> "feat"
            FeatureTemplate -> "feature"
            SubclassTemplate -> "subclass"
            ItemTemplate -> "item"
        }

    companion object {
        /** Engine-made texts (not content); the UI translates them (ADR-029). */
        const val SIZE_PROMPT = "Choose your size"
        const val CLASS_PROFICIENCIES = "Class proficiencies"
        const val SIZE_CHOICE = "size"
        const val SIZE_REF = "ref:size/"
        private const val ABILITY_CAP = 20

        /** Ability modifier: floor((score - 10) / 2). */
        fun mod(score: Int): Int = (score - 10).floorDiv(2)

        /** Standard skill list and governing abilities (core rules). */
        val SKILL_ABILITIES: Map<String, Ability> =
            mapOf(
                "acrobatics" to Ability.DEX,
                "animal-handling" to Ability.WIS,
                "arcana" to Ability.INT,
                "athletics" to Ability.STR,
                "deception" to Ability.CHA,
                "history" to Ability.INT,
                "insight" to Ability.WIS,
                "intimidation" to Ability.CHA,
                "investigation" to Ability.INT,
                "medicine" to Ability.WIS,
                "nature" to Ability.INT,
                "perception" to Ability.WIS,
                "performance" to Ability.CHA,
                "persuasion" to Ability.CHA,
                "religion" to Ability.INT,
                "sleight-of-hand" to Ability.DEX,
                "stealth" to Ability.DEX,
                "survival" to Ability.WIS,
            )
    }
}
