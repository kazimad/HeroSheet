package com.herosheet.domain.engine

import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.Feature
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SubclassDef

/** All entities of the enabled packs, after patches. */
class ContentIndex(
    val entities: Map<String, Entity>,
    /** Non-fatal problems found while loading (bad files, duplicate IDs, unknown patch targets). */
    val problems: List<String> = emptyList(),
) {
    operator fun get(id: String): Entity? = entities[id]

    inline fun <reified T : Entity> find(id: String): T? = entities[id] as? T

    inline fun <reified T : Entity> all(): List<T> = entities.values.filterIsInstance<T>()

    private val itemsBySlug: Map<String, Entity> by lazy {
        entities.values.filter { ":item/" in it.id }.associateBy { it.id.substringAfterLast('/') }
    }

    /**
     * Name of the item a tool or weapon reference stands for ("ref:tool/thieves-tools" -> the Thieves' Tools item,
     * "ref:weapon/longswords" -> Longsword), so the name comes in the content language; null when there is no such item.
     */
    fun refItemName(id: String): String? = refItem(id)?.name

    /** The item a tool or weapon reference stands for, see [refItemName]. */
    fun refItem(id: String): Entity? {
        if (!id.startsWith("ref:tool/") && !id.startsWith("ref:weapon/")) return null
        val slug = id.substringAfterLast('/')
        val candidates =
            listOf(
                slug,
                slug.removeSuffix("s"),
                slug.replace("ers-", "er-"),
                slug.removeSuffix("-set") + "s",
            )
        return candidates.firstNotNullOfOrNull { itemsBySlug[it] }
    }

    /**
     * Whether weapon [proficiencies] cover [item]: its category ("simple", "martial"), category and range
     * ("martial-ranged") or the weapon itself ("ref:weapon/shortswords").
     */
    fun isProficientWith(proficiencies: Set<String>, item: ItemDef): Boolean {
        val weapon = item.weapon ?: return false
        return "ref:weapon/${weapon.kind}" in proficiencies ||
            "ref:weapon/${weapon.kind}-${weapon.range}" in proficiencies ||
            proficiencies.any { refItem(it)?.id == item.id }
    }

    private val variantsById: Map<String, Feature> by lazy {
        entities.values
            .flatMap {
                when (it) {
                    is ClassDef -> it.variants
                    is SubclassDef -> it.variants
                    is SpeciesDef -> it.variants
                    else -> emptyList()
                }
            }.associateBy { it.id }
    }

    /** An option declared inside a class, subclass or species (maneuver, invocation, lineage); not an entity. */
    fun variant(id: String): Feature? = variantsById[id]

    /** Display name of a choice option: entity, inline variant, or the item behind a tool or weapon reference. */
    fun optionName(id: String): String? = entities[id]?.name ?: variant(id)?.name ?: refItemName(id)

    companion object {
        val EMPTY = ContentIndex(emptyMap())
    }
}
