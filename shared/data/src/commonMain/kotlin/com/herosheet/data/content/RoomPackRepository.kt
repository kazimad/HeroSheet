package com.herosheet.data.content

import com.herosheet.data.db.ContentDao
import com.herosheet.domain.repository.PackRepository

class RoomPackRepository(
    private val dao: ContentDao,
) : PackRepository {
    override suspend fun enabledPackIds(): List<String> = dao.enabledPackIds().sorted()
}
