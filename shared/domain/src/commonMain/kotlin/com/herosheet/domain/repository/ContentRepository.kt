package com.herosheet.domain.repository

import com.herosheet.domain.engine.ContentIndex

/** Source of content for the engine. Implemented in the data layer (Room) from stage 3. */
fun interface ContentRepository {
    /** Entities of the given packs, after patches. Disabled packs must not be passed in. */
    suspend fun loadIndex(packIds: List<String>): ContentIndex
}
