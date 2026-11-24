package com.herosheet.data

import androidx.room.Room
import com.herosheet.data.character.RoomCharacterRepository
import com.herosheet.data.db.CharacterEntity
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.model.AbilityScoresBuild
import com.herosheet.domain.model.Character
import com.herosheet.domain.model.CharacterBuild
import com.herosheet.domain.model.ClassLevel
import com.herosheet.domain.model.Ruleset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CharacterRepositoryTest {
    private fun character(id: String) =
        Character(
            id = id,
            name = "Hero $id",
            ruleset = Ruleset.RULES_2024,
            build =
                CharacterBuild(
                    abilityScores = AbilityScoresBuild(AbilityMethod.MANUAL, Ability.entries.associateWith { 10 }),
                    speciesId = "s",
                    backgroundId = "b",
                    classes = listOf(ClassLevel("c", level = 1)),
                ),
        )

    @Test
    fun savesLoadsListsAndDeletes() =
        runBlocking {
            val db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
            var clock = 0L
            val repo = RoomCharacterRepository(db.characterDao()) { ++clock }
            repo.save(character("a"))
            repo.save(character("b"))
            assertEquals(character("a"), repo.get("a"))
            assertEquals(listOf("b", "a"), repo.observeAll().first().map { it.id })
            repo.save(character("a").copy(name = "Renamed"))
            assertEquals("Renamed", repo.get("a")?.name)
            repo.delete("a")
            assertNull(repo.get("a"))
            // A document that no longer parses is skipped instead of breaking the list.
            db.characterDao().upsert(CharacterEntity("bad", "Bad", "5e-2024", 99, "{not json"))
            assertEquals(listOf("b"), repo.observeAll().first().map { it.id })
            db.close()
        }
}
