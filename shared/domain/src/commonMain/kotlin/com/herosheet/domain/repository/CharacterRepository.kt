package com.herosheet.domain.repository

import com.herosheet.domain.model.Character
import kotlinx.coroutines.flow.Flow

interface CharacterRepository {
    fun observeAll(): Flow<List<Character>>

    suspend fun get(id: String): Character?

    suspend fun save(character: Character)

    suspend fun delete(id: String)
}
