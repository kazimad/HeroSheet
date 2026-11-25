package com.herosheet.domain.usecase

import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.settings.AppSettings
import kotlinx.coroutines.flow.first

/** Where the app opens on launch. */
sealed interface StartDestination {
    /** The saved character still exists: open its sheet. */
    data class OpenCharacter(
        val id: String,
    ) : StartDestination

    /** No characters at all: go straight to the character builder. */
    data object NewCharacter : StartDestination

    /** Characters exist but none is remembered (or the remembered one was deleted). */
    data object CharacterList : StartDestination
}

/** Decides the start screen from the remembered character and what is stored; clears a stale id. */
class ResolveStartDestination(
    private val settings: AppSettings,
    private val characters: CharacterRepository,
) {
    suspend operator fun invoke(): StartDestination {
        val saved = settings.lastCharacterId.first()
        if (saved != null) {
            if (characters.get(saved) != null) return StartDestination.OpenCharacter(saved)
            settings.setLastCharacterId(null)
        }
        val none = characters.observeAll().first().isEmpty()
        return if (none) StartDestination.NewCharacter else StartDestination.CharacterList
    }
}

/** Remembers the character whose sheet was opened (null forgets it). */
class RememberLastCharacter(
    private val settings: AppSettings,
) {
    suspend operator fun invoke(id: String?) = settings.setLastCharacterId(id)
}
