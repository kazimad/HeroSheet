package com.herosheet.domain.engine

import com.herosheet.domain.model.Entity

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
    fun refItemName(id: String): String? {
        if (!id.startsWith("ref:tool/") && !id.startsWith("ref:weapon/")) return null
        val slug = id.substringAfterLast('/')
        val candidates =
            listOf(
                slug,
                slug.removeSuffix("s"),
                slug.replace("ers-", "er-"),
                slug.removeSuffix("-set") + "s",
            )
        return candidates.firstNotNullOfOrNull { itemsBySlug[it]?.name }
    }

    companion object {
        val EMPTY = ContentIndex(emptyMap())
    }
}
