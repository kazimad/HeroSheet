package com.herosheet.data.character

import com.herosheet.data.db.CharacterDao
import com.herosheet.data.db.CharacterEntity
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.Ruleset
import com.herosheet.domain.repository.CharacterRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/** Stores each character as one JSON document (`Character` schema). */
class RoomCharacterRepository(
    private val dao: CharacterDao,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : CharacterRepository {
    override fun observeAll(): Flow<List<Character>> = dao.observeAll().map { rows -> rows.mapNotNull(::decode) }

    override suspend fun get(id: String): Character? = dao.get(id)?.let(::decode)

    override suspend fun save(character: Character) {
        dao.upsert(
            CharacterEntity(
                id = character.id,
                name = character.name,
                ruleset = if (character.ruleset == Ruleset.RULES_2014) "5e-2014" else "5e-2024",
                updatedAt = now(),
                json = HeroSheetJson.encodeToString(Character.serializer(), character),
            ),
        )
    }

    override suspend fun delete(id: String) = dao.delete(id)

    // A document that no longer parses must not take the whole list down.
    private fun decode(row: CharacterEntity): Character? =
        runCatching { HeroSheetJson.decodeFromString(Character.serializer(), row.json) }.getOrNull()
}
