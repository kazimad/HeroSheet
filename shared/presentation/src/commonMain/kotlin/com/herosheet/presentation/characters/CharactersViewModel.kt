package com.herosheet.presentation.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.SpeciesDef
import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.repository.ContentRepository
import com.herosheet.domain.usecase.DuplicateCharacter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CharacterListItem(
    val id: String,
    val name: String,
    /** e.g. "Paladin 3 / Wizard 1 · Dwarf". */
    val summary: String,
)

data class CharactersUiState(
    val loading: Boolean = true,
    val items: List<CharacterListItem> = emptyList(),
)

class CharactersViewModel(
    private val characters: CharacterRepository,
    private val content: ContentRepository,
    private val duplicateCharacter: DuplicateCharacter,
) : ViewModel() {
    val state: StateFlow<CharactersUiState> =
        characters
            .observeAll()
            .map { list ->
                CharactersUiState(
                    loading = false,
                    items =
                        list.map { c ->
                            val index = content.loadIndex(c.packs)
                            val classes =
                                c.build.classes.joinToString(" / ") {
                                    "${index
                                        .find<ClassDef>(
                                            it.classId,
                                        )?.name ?: it.classId.substringAfter(':')} ${it.level}"
                                }
                            val species = index.find<SpeciesDef>(c.build.speciesId)?.name
                            CharacterListItem(c.id, c.name, listOfNotNull(classes, species).joinToString(" · "))
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CharactersUiState())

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
