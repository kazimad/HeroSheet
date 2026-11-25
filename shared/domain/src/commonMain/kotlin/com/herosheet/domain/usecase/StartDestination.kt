package com.herosheet.domain.usecase

import com.herosheet.domain.repository.CharacterRepository
import com.herosheet.domain.settings.AppSettings
import kotlinx.coroutines.flow.first

/** Where the app opens on launch. */
sealed interface StartDestination {
    /** Open this character's sheet: the remembered one, or the first one when none (valid) is remembered. */
    data class OpenCharacter(
        val id: String,
    ) : StartDestination

    /** There are no characters yet: show the character list (with "New character"). */
    data object CharacterList : StartDestination
}

/**
 * Decides the start screen: the sheet of the remembered character; if none is remembered (first launch after an
 * update) or it was deleted (the stale id is cleared), the sheet of the first character; the list only when there are
 * no characters at all.
 */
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
        val first = characters.observeAll().first().firstOrNull()
        return if (first == null) StartDestination.CharacterList else StartDestination.OpenCharacter(first.id)
    }
}

/** Remembers the character whose sheet was opened (null forgets it). */
class RememberLastCharacter(
    private val settings: AppSettings,
) {
    suspend operator fun invoke(id: String?) = settings.setLastCharacterId(id)
}
