package com.herosheet.domain.repository

import kotlinx.coroutines.flow.Flow

data class PackInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    /** Private/homebrew packs can be removed; built-in ones can only be switched off. */
    val isPrivate: Boolean,
    val license: String,
    val attribution: String,
    val entityCount: Int,
)

sealed interface PackImportResult {
    data class Imported(
        val packId: String,
        val name: String,
        val entityCount: Int,
        val replaced: Boolean,
    ) : PackImportResult

    /** Nothing was stored. Every message names the file part or entity at fault. */
    data class Rejected(
        val errors: List<String>,
    ) : PackImportResult
}

/** Which content packs exist and are switched on; new characters record the enabled ones. */
interface PackRepository {
    suspend fun enabledPackIds(): List<String>

    fun observePacks(): Flow<List<PackInfo>>

    suspend fun setEnabled(packId: String, enabled: Boolean)

    /** Removes a private pack. Built-in packs are refused (returns false). */
    suspend fun delete(packId: String): Boolean

    /** Validates and installs a pack bundle (`docs/data-model/pack-bundle.md`) given as JSON text. */
    suspend fun importBundle(json: String): PackImportResult
}
