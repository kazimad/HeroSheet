package com.herosheet.domain.repository

/** Which content packs are switched on; new characters record these. */
interface PackRepository {
    suspend fun enabledPackIds(): List<String>
}
