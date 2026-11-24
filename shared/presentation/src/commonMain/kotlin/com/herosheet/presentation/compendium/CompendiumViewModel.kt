package com.herosheet.presentation.compendium

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.BackgroundDef
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.Entity
import com.herosheet.domain.model.FeatDef
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SubclassDef
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.repository.PackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CompendiumCategory(
    val title: String,
) {
    SPELLS("Spells"),
    CLASSES("Classes"),
    SUBCLASSES("Subclasses"),
    SPECIES("Species"),
    BACKGROUNDS("Backgrounds"),
    FEATS("Feats"),
    ITEMS("Items"),
}

data class CompendiumRow(
    val id: String,
    val name: String,
    val subtitle: String,
)

data class CompendiumFilters(
    /** Spell levels to show; empty = all. */
    val spellLevels: Set<Int> = emptySet(),
    val school: String? = null,
    val concentration: Boolean = false,
    val ritual: Boolean = false,
    /** Spells of this class only (class id), or null. */
    val spellClass: String? = null,
    val itemCategory: String? = null,
    val featCategory: String? = null,
)

data class FilterOption(
    val id: String,
    val label: String,
)

data class CompendiumUiState(
    val category: CompendiumCategory = CompendiumCategory.SPELLS,
    val query: String = "",
    val filters: CompendiumFilters = CompendiumFilters(),
    val rows: List<CompendiumRow> = emptyList(),
    val schools: List<FilterOption> = emptyList(),
    val spellClasses: List<FilterOption> = emptyList(),
    val itemCategories: List<FilterOption> = emptyList(),
    val featCategories: List<FilterOption> = emptyList(),
    val detail: CompendiumDetail? = null,
    val total: Int = 0,
)

class CompendiumViewModel(
    private val content: ContentRepository,
    private val packs: PackRepository,
) : ViewModel() {
    private val mutable = MutableStateFlow(CompendiumUiState())
    val state: StateFlow<CompendiumUiState> = mutable

    private var index: ContentIndex = ContentIndex.EMPTY

    init {
        // Reload when packs are switched, imported or removed.
        viewModelScope.launch {
            packs
                .observePacks()
                .map { list -> list.filter { it.enabled }.map { it.id to it.version } }
                .distinctUntilChanged()
                .collect {
                    index = content.loadIndex(packs.enabledPackIds())
                    mutable.update { s -> s.copy(detail = null) }
                    refresh()
                }
        }
    }

    fun selectCategory(category: CompendiumCategory) {
        mutable.update { it.copy(category = category, filters = CompendiumFilters(), detail = null) }
        refresh()
    }

    fun setQuery(query: String) {
        mutable.update { it.copy(query = query) }
        refresh()
    }

    fun setFilters(filters: CompendiumFilters) {
        mutable.update { it.copy(filters = filters) }
        refresh()
    }

    fun toggleSpellLevel(level: Int) {
        val f = mutable.value.filters
        setFilters(f.copy(spellLevels = if (level in f.spellLevels) f.spellLevels - level else f.spellLevels + level))
    }

    // Single-purpose setters: SwiftUI cannot conveniently call `copy` on the filters data class.
    fun isSpellLevelSelected(level: Int): Boolean = level in mutable.value.filters.spellLevels

    fun toggleConcentration() = setFilters(mutable.value.filters.let { it.copy(concentration = !it.concentration) })

    fun toggleRitual() = setFilters(mutable.value.filters.let { it.copy(ritual = !it.ritual) })

    fun toggleSchool(id: String) =
        setFilters(
            mutable.value.filters.let {
                it.copy(
                    school =
                        if (it.school ==
                            id
                        ) {
                            null
                        } else {
                            id
                        },
                )
            },
        )

    fun toggleSpellClass(id: String) =
        setFilters(mutable.value.filters.let { it.copy(spellClass = if (it.spellClass == id) null else id) })

    fun toggleItemCategory(id: String) =
        setFilters(mutable.value.filters.let { it.copy(itemCategory = if (it.itemCategory == id) null else id) })

    fun toggleFeatCategory(id: String) =
        setFilters(mutable.value.filters.let { it.copy(featCategory = if (it.featCategory == id) null else id) })

    fun open(id: String) {
        val entity = index[id] ?: return
        mutable.update { it.copy(detail = CompendiumDetails.of(entity, index)) }
    }

    fun closeDetail() = mutable.update { it.copy(detail = null) }

    private fun refresh() {
        val s = mutable.value
        val f = s.filters
        val classSpells: Set<String>? =
            f.spellClass?.let { classId ->
                val listId = (index[classId] as? ClassDef)?.spellcasting?.spellList
                (index[listId.orEmpty()] as? com.herosheet.domain.model.SpellListDef)?.spells?.toSet().orEmpty()
            }
        val all: List<Entity> =
            when (s.category) {
                CompendiumCategory.SPELLS -> index.all<SpellDef>()
                CompendiumCategory.CLASSES -> index.all<ClassDef>()
                CompendiumCategory.SUBCLASSES -> index.all<SubclassDef>()
                CompendiumCategory.SPECIES -> index.all<SpeciesDef>()
                CompendiumCategory.BACKGROUNDS -> index.all<BackgroundDef>()
                CompendiumCategory.FEATS -> index.all<FeatDef>()
                CompendiumCategory.ITEMS -> index.all<ItemDef>()
            }
        val rows =
            all
                .filter { it.name.contains(s.query.trim(), ignoreCase = true) }
                .filter { matches(it, f, classSpells) }
                .sortedWith(compareBy({ (it as? SpellDef)?.level ?: 0 }, { it.name }))
                .map { CompendiumRow(it.id, it.name, subtitle(it)) }
        mutable.update {
            it.copy(
                rows = rows,
                total = all.size,
                schools =
                    index
                        .all<SpellDef>()
                        .map { sp ->
                            sp.school
                        }.distinct()
                        .sorted()
                        .map { sc -> FilterOption(sc, sc.cap()) },
                spellClasses =
                    index
                        .all<ClassDef>()
                        .filter { c ->
                            c.spellcasting != null
                        }.sortedBy { c -> c.name }
                        .map { c -> FilterOption(c.id, c.name) },
                itemCategories =
                    index
                        .all<ItemDef>()
                        .map { i ->
                            i.category
                        }.distinct()
                        .sorted()
                        .map { c -> FilterOption(c, c.cap()) },
                featCategories =
                    index
                        .all<FeatDef>()
                        .map { ft ->
                            ft.category
                        }.distinct()
                        .sorted()
                        .map { c -> FilterOption(c, c.replace('_', ' ').cap()) },
            )
        }
    }

    private fun matches(e: Entity, f: CompendiumFilters, classSpells: Set<String>?): Boolean =
        when (e) {
            is SpellDef ->
                (f.spellLevels.isEmpty() || e.level in f.spellLevels) &&
                    (f.school == null || e.school == f.school) &&
                    (!f.concentration || e.concentration) &&
                    (!f.ritual || e.ritual) &&
                    (classSpells == null || e.id in classSpells)
            is ItemDef -> f.itemCategory == null || e.category == f.itemCategory
            is FeatDef -> f.featCategory == null || e.category == f.featCategory
            else -> true
        }

    private fun subtitle(e: Entity): String =
        when (e) {
            is SpellDef -> (if (e.level == 0) "Cantrip" else "Level ${e.level}") + " · " + e.school.cap()
            is ClassDef -> "Hit die d${e.hitDie}"
            is SubclassDef -> index[e.classId]?.name.orEmpty()
            is SpeciesDef -> "${e.size.joinToString("/") { it.cap() }} · speed ${e.speed}"
            is FeatDef -> e.category.replace('_', ' ').cap()
            is ItemDef -> e.category.cap() + (e.cost?.let { " · ${it.amount} ${it.unit}" } ?: "")
            else -> ""
        }

    private fun String.cap() = replaceFirstChar { it.uppercase() }
}
