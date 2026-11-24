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

    companion object {
        val EMPTY = ContentIndex(emptyMap())
    }
}
