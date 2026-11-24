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

object CompendiumDetails {
    fun of(e: Entity, index: ContentIndex): CompendiumDetail =
        when (e) {
            is SpellDef -> spell(e, index)
            is ClassDef -> clazz(e)
            is SubclassDef -> subclass(e, index)
            is SpeciesDef -> species(e)
            is BackgroundDef -> background(e, index)
            is FeatDef -> feat(e)
            is ItemDef -> item(e)
            else ->
                CompendiumDetail(
                    e.name,
                    "",
                    emptyList(),
                    listOfNotNull(
                        e.description?.let {
                            DetailSection("Description", it)
                        },
                    ),
                )
        }

    private fun spell(s: SpellDef, index: ContentIndex): CompendiumDetail {
        val classes =
            index
                .all<SpellListDef>()
                .filter { s.id in it.spells }
                .map { it.name.removeSuffix(" Spells") }
                .sorted()
        val components =
            listOfNotNull(
                if (s.components?.v == true) "V" else null,
                if (s.components?.s == true) "S" else null,
                s.components?.m?.let { "M (${it.text})" },
            ).joinToString(", ")
        return CompendiumDetail(
            title = s.name,
            subtitle =
                (if (s.level == 0) "Cantrip" else "Level ${s.level}") + " " +
                    s.school.replaceFirstChar { it.uppercase() },
            facts =
                listOfNotNull(
                    s.castingTime?.let {
                        "Casting time: ${it.amount} ${it.unit}${it.condition?.let { c ->
                            " ($c)"
                        }.orEmpty()}"
                    },
                    s.range?.let { r -> "Range: " + (r.distance?.let { "$it ft" } ?: r.type) },
                    components.ifEmpty { null }?.let { "Components: $it" },
                    s.duration?.let { d ->
                        "Duration: " +
                            (d.amount?.let { "$it ${d.unit}" } ?: d.type.replace('_', ' '))
                    },
                    listOfNotNull(if (s.concentration) "Concentration" else null, if (s.ritual) "Ritual" else null)
                        .joinToString(" · ")
                        .ifEmpty { null },
                    classes.ifEmpty { null }?.let { "Classes: ${it.joinToString()}" },
                ),
            sections =
                listOfNotNull(
                    s.description?.let { DetailSection("Description", it) },
                    s.higherLevels?.let { DetailSection("Using a higher-level slot", it) },
                ),
        )
    }

    private fun features(list: List<Feature>) =
        list.sortedBy { it.level ?: 0 }.map { f ->
            DetailSection("${f.name}${f.level?.let { " · level $it" }.orEmpty()}", f.description)
        }

    private fun clazz(c: ClassDef): CompendiumDetail =
        CompendiumDetail(
            title = c.name,
            subtitle = "Hit die d${c.hitDie}",
            facts =
                listOfNotNull(
                    "Primary ability: ${c.primaryAbility.joinToString(
                        " & ",
                    ) { it.name }}".takeIf { c.primaryAbility.isNotEmpty() },
                    "Saving throws: ${c.savingThrows.joinToString(
                        ", ",
                    ) { it.name }}".takeIf { c.savingThrows.isNotEmpty() },
                    c.spellcasting?.let {
                        "Spellcasting: ${it.ability.name}, ${it.progression.name.lowercase()} caster"
                    },
                    "Subclass at level ${c.subclassLevel}",
                ),
            sections = features(c.features),
        )

    private fun subclass(s: SubclassDef, index: ContentIndex): CompendiumDetail =
        CompendiumDetail(
            title = s.name,
            subtitle = "${index[s.classId]?.name ?: s.classId} subclass",
            facts = emptyList(),
            sections = listOfNotNull(s.description?.let { DetailSection("Description", it) }) + features(s.features),
        )

    private fun species(s: SpeciesDef): CompendiumDetail =
        CompendiumDetail(
            title = s.name,
            subtitle = s.creatureType.replaceFirstChar { it.uppercase() },
            facts = listOf("Size: ${s.size.joinToString(" or ")}", "Speed: ${s.speed} ft"),
            sections =
                features(s.features) +
                    if (s.variants.isEmpty()) {
                        emptyList()
                    } else {
                        listOf(
                            DetailSection(
                                "Options",
                                s.variants.joinToString(
                                    "\n\n",
                                ) {
                                    "**${it.name}**\n${it.description}"
                                },
                            ),
                        )
                    },
        )

    private fun background(b: BackgroundDef, index: ContentIndex): CompendiumDetail {
        val feat =
            b.grants
                .filterIsInstance<com.herosheet.domain.model.FeatGrant>()
                .firstOrNull()
                ?.let { index[it.id]?.name }
        val skills = b.grants.filterIsInstance<com.herosheet.domain.model.ProficiencyGrant>().flatMap { it.ids }
        return CompendiumDetail(
            title = b.name,
            subtitle = "Background",
            facts =
                listOfNotNull(
                    feat?.let { "Origin feat: $it" },
                    skills.ifEmpty { null }?.let {
                        "Proficiencies: ${it.joinToString { id ->
                            id.substringAfterLast('/').replace('-', ' ')
                        }}"
                    },
                ),
            sections = listOfNotNull(b.description?.let { DetailSection("Description", it) }),
        )
    }

    private fun feat(f: FeatDef): CompendiumDetail =
        CompendiumDetail(
            title = f.name,
            subtitle =
                f.category.replace('_', ' ').replaceFirstChar { it.uppercase() } +
                    if (f.repeatable) " · repeatable" else "",
            facts =
                f.prerequisites.map {
                    "Prerequisite: " +
                        when (it.type) {
                            "level" -> "level ${it.min}"
                            "spellcasting" -> "spellcasting"
                            else -> it.text ?: it.type
                        }
                },
            sections = listOfNotNull(f.description?.let { DetailSection("Description", it) }),
        )

    private fun item(i: ItemDef): CompendiumDetail =
        CompendiumDetail(
            title = i.name,
            subtitle = i.category.replaceFirstChar { it.uppercase() },
            facts =
                listOfNotNull(
                    i.cost?.let { "Cost: ${it.amount} ${it.unit}" },
                    i.weight?.let { "Weight: $it lb" },
                    i.weapon?.let { w ->
                        "${w.kind.replaceFirstChar { c -> c.uppercase() }} ${w.range} weapon" +
                            (w.damage?.let { d -> ", ${d.dice} ${d.type.substringAfterLast('/')}" }.orEmpty()) +
                            (w.versatile?.let { v -> " (versatile $v)" }.orEmpty())
                    },
                    i.weapon
                        ?.properties
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { "Properties: ${it.joinToString()}" },
                    i.weapon?.mastery?.let { "Mastery: $it" },
                    i.armor?.let { a ->
                        "AC ${a.baseAc}" +
                            (
                                when (a.dexCap) {
                                    null -> " + Dex"
                                    0 -> ""
                                    else -> " + Dex (max ${a.dexCap})"
                                }
                            ) +
                            (a.strengthReq?.let { s -> ", Str $s" }.orEmpty()) +
                            (if (a.stealthDisadvantage) ", Stealth disadvantage" else "")
                    },
                ),
            sections = listOfNotNull(i.description?.let { DetailSection("Description", it) }),
        )
}
