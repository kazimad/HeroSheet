package com.herosheet.presentation.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.settings.AppSettings
import com.herosheet.domain.settings.ContentLanguage
import com.herosheet.domain.usecase.DuplicateCharacter
import com.herosheet.presentation.sheet.classLine
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CharacterListItem(
    val id: String,
    val name: String,
    /** e.g. "Paladin 3 · Oath of Devotion / Wizard 1 · Dwarf". */
    val summary: String,
    val hpCurrent: Int = 0,
    /** Null when the sheet could not be computed (missing content). */
    val hpMax: Int? = null,
)

data class CharactersUiState(
    val loading: Boolean = true,
    val items: List<CharacterListItem> = emptyList(),
    /** The character opened last, shown first under "Last played"; null when it no longer exists. */
    val lastPlayedId: String? = null,
)

@Inject
class CharactersViewModel(
    private val characters: CharacterRepository,
    private val content: ContentRepository,
    private val duplicateCharacter: DuplicateCharacter,
    private val settings: AppSettings,
    language: ContentLanguage = ContentLanguage(),
) : ViewModel() {
    val state: StateFlow<CharactersUiState> =
        // The language only changes the content names in the summaries (ADR-030).
        combine(characters.observeAll(), settings.lastCharacterId, language.current) { list, lastId, _ ->
            val items =
                list.map { c ->
                    val index = content.loadIndex(c.packs)
                    val classes = classLine(c, index)
                    val species = index.find<SpeciesDef>(c.build.speciesId)?.name
                    // HP max is derived (class, level, CON, feats), so the list runs the engine like the sheet does.
                    val hpMax = runCatching { CharacterEngine(index).compute(c).hpMax }.getOrNull()
                    CharacterListItem(
                        c.id,
                        c.name,
                        listOfNotNull(classes, species).joinToString(" · "),
                        c.state.hp.current,
                        hpMax,
                    )
                }
            CharactersUiState(
                loading = false,
                items = items,
                lastPlayedId =
                    lastId?.takeIf { id ->
                        items.any {
                            it.id ==
                                id
                        }
                    },
            )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CharactersUiState())

    fun delete(id: String) {
        viewModelScope.launch { characters.delete(id) }
    }

    fun duplicate(id: String) {
        viewModelScope.launch { characters.get(id)?.let { characters.save(duplicateCharacter(it)) } }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
