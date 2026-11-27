package com.herosheet.presentation.compendium

import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SubclassDef
import com.herosheet.presentation.i18n.Strings
import com.herosheet.presentation.i18n.refName
import com.herosheet.presentation.sheet.rangeLabel

data class DetailSection(
    val title: String,
    val text: String,
)

/** A read-only page for one piece of content: a few fact lines and titled text sections. */
data class CompendiumDetail(
    val title: String,
    val subtitle: String,
    val facts: List<String>,
    val sections: List<DetailSection>,
)

/** One paragraph for a short preview under an option's name: its description, else its facts, else its first section. */
fun CompendiumDetail.preview(strings: Strings): String =
    (
        sections.firstOrNull { it.title == strings.description }?.text
            ?: facts.joinToString(" · ").ifBlank { sections.firstOrNull()?.text ?: subtitle }
    ).replace("**", "")
        .replace(Regex("\\s+"), " ")
        .trim()

object CompendiumDetails {
    /**
     * The page describing a choice option: an entity, an inline variant (maneuver, lineage...) or the item behind a
     * tool or weapon reference. Null when there is nothing to read (skills, abilities, plain lists).
     */
    fun forOption(id: String, index: ContentIndex, strings: Strings): CompendiumDetail? {
        val entity = index[id] ?: index.refItem(id)
        val detail =
            if (entity != null) {
                of(entity, index, strings)
            } else {
                index.variant(id)?.let { v ->
                    CompendiumDetail(
                        v.name,
                        "",
                        emptyList(),
                        listOfNotNull(
                            v.description.takeIf { it.isNotBlank() }?.let { DetailSection(strings.description, it) },
                        ),
                    )
                }
            }
        return detail?.takeIf { it.facts.isNotEmpty() || it.sections.isNotEmpty() }
    }

    fun of(e: Entity, index: ContentIndex, strings: Strings): CompendiumDetail =
        when (e) {
            is SpellDef -> spell(e, index, strings)
            is ClassDef -> clazz(e, strings)
            is SubclassDef -> subclass(e, index, strings)
            is SpeciesDef -> species(e, strings)
            is BackgroundDef -> background(e, index, strings)
            is FeatDef -> feat(e, strings)
            is ItemDef -> item(e, strings)
            else ->
                CompendiumDetail(
                    e.name,
                    "",
                    emptyList(),
                    listOfNotNull(
                        e.description?.let {
                            DetailSection(strings.description, it)
                        },
                    ),
                )
        }

    private fun spell(s: SpellDef, index: ContentIndex, strings: Strings): CompendiumDetail {
        // Class names, not list names: "Wizard Spells" is translated as a whole and can't be cut to the class.
        val classesByList =
            index
                .all<ClassDef>()
                .mapNotNull { c ->
                    c.spellcasting?.spellList?.let { it to c.name }
                }.toMap()
        val classes =
            index
                .all<SpellListDef>()
                .filter { s.id in it.spells }
                .map { classesByList[it.id] ?: it.name.removeSuffix(" Spells") }
                .distinct()
                .sorted()
        val components = strings.components(s.components?.v == true, s.components?.s == true, s.components?.m?.text)
        return CompendiumDetail(
            title = s.name,
            subtitle = strings.spellLevel(s.level) + " · " + strings.school(s.school),
            facts =
                listOfNotNull(
                    s.castingTime?.let {
                        "${strings.castingTimeLabel}: ${strings.castingTime(it.amount, it.unit)}" +
                            it.condition?.let { c -> " ($c)" }.orEmpty()
                    },
                    s.rangeLabel(strings)?.let { "${strings.rangeLabel}: $it" },
                    components.ifEmpty { null }?.let { "${strings.componentsLabel}: $it" },
                    s.duration?.let { d -> "${strings.durationLabel}: ${strings.duration(d.amount, d.unit, d.type)}" },
                    listOfNotNull(
                        if (s.concentration) strings.concentration else null,
                        if (s.ritual) strings.ritual else null,
                    ).joinToString(" · ")
                        .ifEmpty { null },
                    classes.ifEmpty { null }?.let { "${strings.classesLabel}: ${it.joinToString()}" },
                ),
            sections =
                listOfNotNull(
                    s.description?.let { DetailSection(strings.description, it) },
                    s.higherLevels?.let { DetailSection(strings.higherLevelSlot, it) },
                ),
        )
    }

    private fun features(list: List<Feature>, strings: Strings) =
        list.sortedBy { it.level ?: 0 }.map { f ->
            DetailSection(f.level?.let { strings.featureAtLevel(f.name, it) } ?: f.name, f.description)
        }

    private fun clazz(c: ClassDef, strings: Strings): CompendiumDetail =
        CompendiumDetail(
            title = c.name,
            subtitle = strings.hitDie(c.hitDie),
            facts =
                listOfNotNull(
                    "${strings.primaryAbilityLabel}: ${c.primaryAbility.joinToString(" & ") { strings.ability(it) }}"
                        .takeIf { c.primaryAbility.isNotEmpty() },
                    "${strings.savingThrowsLabel}: ${c.savingThrows.joinToString(", ") { strings.ability(it) }}"
                        .takeIf { c.savingThrows.isNotEmpty() },
                    c.spellcasting?.let {
                        "${strings.spellcastingLabel}: ${strings.ability(it.ability)}, " +
                            strings.casterProgression(it.progression.name.lowercase())
                    },
                    strings.subclassAtLevel(c.subclassLevel),
                ),
            sections = features(c.features, strings),
        )

    private fun subclass(s: SubclassDef, index: ContentIndex, strings: Strings): CompendiumDetail =
        CompendiumDetail(
            title = s.name,
            subtitle = strings.subclassOf(index[s.classId]?.name ?: s.classId),
            facts = emptyList(),
            sections =
                listOfNotNull(s.description?.let { DetailSection(strings.description, it) }) +
                    features(s.features, strings),
        )

    private fun species(s: SpeciesDef, strings: Strings): CompendiumDetail =
        CompendiumDetail(
            title = s.name,
            subtitle = strings.creatureType(s.creatureType),
            facts =
                listOf(
                    "${strings.sizeLabel}: ${s.size.joinToString(strings.or) { strings.size(it) }}",
                    "${strings.speedLabel}: ${strings.feet(s.speed)}",
                ),
            sections =
                features(s.features, strings) +
                    if (s.variants.isEmpty()) {
                        emptyList()
                    } else {
                        listOf(
                            DetailSection(
                                strings.options,
                                s.variants.joinToString(
                                    "\n\n",
                                ) {
                                    "**${it.name}**\n${it.description}"
                                },
                            ),
                        )
                    },
        )

    private fun background(b: BackgroundDef, index: ContentIndex, strings: Strings): CompendiumDetail {
        val feat =
            b.grants
                .filterIsInstance<com.herosheet.domain.model.FeatGrant>()
                .firstOrNull()
                ?.let { index[it.id]?.name }
        val skills = b.grants.filterIsInstance<com.herosheet.domain.model.ProficiencyGrant>().flatMap { it.ids }
        return CompendiumDetail(
            title = b.name,
            subtitle = strings.background,
            facts =
                listOfNotNull(
                    feat?.let { "${strings.originFeatLabel}: $it" },
                    skills.ifEmpty { null }?.let {
                        "${strings.proficienciesLabel}: ${it.joinToString { id ->
                            strings.refName(id, index.refItemName(id) ?: id.substringAfterLast('/').replace('-', ' '))
                        }}"
                    },
                ),
            sections = listOfNotNull(b.description?.let { DetailSection(strings.description, it) }),
        )
    }

    private fun feat(f: FeatDef, strings: Strings): CompendiumDetail =
        CompendiumDetail(
            title = f.name,
            subtitle = strings.featCategory(f.category) + if (f.repeatable) " · ${strings.repeatable}" else "",
            facts =
                f.prerequisites.map {
                    "${strings.prerequisiteLabel}: " +
                        when (it.type) {
                            "level" -> strings.prerequisiteLevel(it.min ?: 0)
                            "spellcasting" -> strings.prerequisiteSpellcasting
                            else -> it.text ?: it.type
                        }
                },
            sections = listOfNotNull(f.description?.let { DetailSection(strings.description, it) }),
        )

    private fun item(i: ItemDef, strings: Strings): CompendiumDetail =
        CompendiumDetail(
            title = i.name,
            subtitle = strings.itemCategory(i.category),
            facts =
                listOfNotNull(
                    i.cost?.let { "${strings.costLabel}: ${it.amount} ${strings.coinAbbr(it.unit)}" },
                    i.weight?.let { "${strings.weightLabel}: ${strings.pounds(it.toString())}" },
                    i.weapon?.let { w ->
                        strings.weaponLine(w.kind, w.range) +
                            (
                                w.damage
                                    ?.let { d ->
                                        ", ${strings.dice(d.dice)} ${strings.damageType(d.type)}"
                                    }.orEmpty()
                            ) +
                            (w.versatile?.let { v -> " (${strings.versatileLower(strings.dice(v))})" }.orEmpty())
                    },
                    i.weapon
                        ?.properties
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { "${strings.propertiesLabel}: ${it.joinToString { p -> strings.weaponProperty(p) }}" },
                    i.weapon?.mastery?.let { "${strings.masteryLabel}: ${strings.weaponMastery(it)}" },
                    i.armor?.let { a -> strings.armorLine(a.baseAc, a.dexCap, a.strengthReq, a.stealthDisadvantage) },
                ),
            sections = listOfNotNull(i.description?.let { DetailSection(strings.description, it) }),
        )
}
