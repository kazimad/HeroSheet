package com.herosheet.domain.engine

import com.herosheet.domain.model.ChoiceFilter
import com.herosheet.domain.model.ChoiceGrant
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SubclassDef

data class ChoiceOption(
    val id: String,
    val name: String,
)

/** Resolves the selectable options of a choice (explicit list, or filter over content). */
object ChoiceOptions {
    fun forChoice(choice: ChoiceGrant, index: ContentIndex): List<ChoiceOption> {
        choice.from.options?.let { ids ->
            return ids.map { id -> ChoiceOption(id, index[id]?.name ?: id.substringAfterLast('/')) }
        }
        val filter = choice.from.filter ?: return emptyList()
        val spellListIds: Set<String>? =
            filter.spellList?.let { listId ->
                index.find<SpellListDef>(listId)?.spells?.toSet() ?: emptySet()
            }
        return index.entities.values
            .filter { matches(it, filter, spellListIds) }
            .sortedBy { it.name }
            .map { ChoiceOption(it.id, it.name) }
    }

    private fun typeId(e: Entity): String =
        when (e) {
            is com.herosheet.domain.model.ClassDef -> "class"
            is SubclassDef -> "subclass"
            is com.herosheet.domain.model.SpeciesDef -> "species"
            is com.herosheet.domain.model.BackgroundDef -> "background"
            is FeatDef -> "feat"
            is SpellDef -> "spell"
            is SpellListDef -> "spell_list"
            is ItemDef -> "item"
            is com.herosheet.domain.model.ReferenceDef -> "reference"
        }

    private fun matches(e: Entity, f: ChoiceFilter, spellListIds: Set<String>?): Boolean {
        if (typeId(e) != f.type) return false
        if (f.tags.isNotEmpty() && !e.tags.containsAll(f.tags)) return false
        if (spellListIds != null && e.id !in spellListIds) return false
        if (f.category != null) {
            val category =
                when (e) {
                    is FeatDef -> e.category
                    is ItemDef -> e.category
                    else -> null
                }
            if (category != f.category) return false
        }
        if (e is SpellDef) {
            if (f.level != null && e.level != f.level) return false
            if (f.maxLevel != null && e.level > f.maxLevel) return false
        }
        return true
    }
}
