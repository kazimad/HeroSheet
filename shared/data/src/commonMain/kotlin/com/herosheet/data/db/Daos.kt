package com.herosheet.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentPackDao {
    @Query("SELECT * FROM content_packs")
    fun observeAll(): Flow<List<ContentPackEntity>>

    @Query("SELECT * FROM content_packs WHERE id = :id")
    suspend fun get(id: String): ContentPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pack: ContentPackEntity)
}

@Dao
interface CharacterDao {
    @Query("SELECT * FROM characters ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<CharacterEntity>>

    @Query("SELECT * FROM characters WHERE id = :id")
    suspend fun get(id: String): CharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(character: CharacterEntity)

    @Query("DELETE FROM characters WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
abstract class ContentDao {
    /** Entities and patches of the packs; translations (type `i18n`, ADR-030) are read with [translationsOf]. */
    @Query("SELECT * FROM entities WHERE pack_id IN (:packIds) AND type != 'i18n'")
    abstract suspend fun entitiesOf(packIds: List<String>): List<ContentEntity>

    @Query("SELECT * FROM entities WHERE pack_id IN (:packIds) AND type = 'i18n' AND name = :language")
    abstract suspend fun translationsOf(packIds: List<String>, language: String): List<ContentEntity>

    @Query("SELECT * FROM entities WHERE id = :id")
    abstract suspend fun entity(id: String): ContentEntity?

    @Query("DELETE FROM entities WHERE id = :id")
    abstract suspend fun deleteEntity(id: String)

    @Query(
        "SELECT COUNT(*) FROM entities WHERE type = :type AND pack_id IN (SELECT id FROM content_packs WHERE enabled = 1)",
    )
    abstract suspend fun countEnabled(type: String): Int

    @Query("SELECT * FROM content_packs WHERE id = :id")
    abstract suspend fun pack(id: String): ContentPackEntity?

    @Query("SELECT id FROM content_packs")
    abstract suspend fun observePackIds(): List<String>

    @Query("SELECT id FROM content_packs WHERE enabled = 1")
    abstract suspend fun enabledPackIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertPack(pack: ContentPackEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertEntities(rows: List<ContentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSpells(rows: List<SpellEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSpellListEntries(rows: List<SpellListEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertSubclasses(rows: List<SubclassEntity>)

    @Query("DELETE FROM entities WHERE pack_id = :packId")
    abstract suspend fun deleteEntities(packId: String)

    @Query("DELETE FROM spells WHERE pack_id = :packId")
    abstract suspend fun deleteSpells(packId: String)

    @Query("DELETE FROM spell_list_entries WHERE pack_id = :packId")
    abstract suspend fun deleteSpellListEntries(packId: String)

    @Query("DELETE FROM subclasses WHERE pack_id = :packId")
    abstract suspend fun deleteSubclasses(packId: String)

    @Query("UPDATE content_packs SET enabled = :enabled WHERE id = :id")
    abstract suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("SELECT * FROM content_packs ORDER BY private, name")
    abstract fun observePacks(): Flow<List<ContentPackEntity>>

    @Query("SELECT pack_id, COUNT(*) AS n FROM entities WHERE type NOT IN ('patch', 'i18n') GROUP BY pack_id")
    abstract fun observeEntityCounts(): Flow<List<PackCount>>

    @Query("DELETE FROM content_packs WHERE id = :id")
    abstract suspend fun deletePackRow(id: String)

    @Transaction
    open suspend fun deletePack(id: String) {
        deleteEntities(id)
        deleteSpells(id)
        deleteSpellListEntries(id)
        deleteSubclasses(id)
        deletePackRow(id)
    }

    /** Replaces everything a pack owns in one transaction, so a failed import leaves the old content intact. */
    @Transaction
    open suspend fun replacePack(
        pack: ContentPackEntity,
        entities: List<ContentEntity>,
        spells: List<SpellEntity>,
        listEntries: List<SpellListEntryEntity>,
        subclasses: List<SubclassEntity>,
    ) {
        deleteEntities(pack.id)
        deleteSpells(pack.id)
        deleteSpellListEntries(pack.id)
        deleteSubclasses(pack.id)
        insertPack(pack)
        insertEntities(entities)
        insertSpells(spells)
        insertSpellListEntries(listEntries)
        insertSubclasses(subclasses)
    }
}

data class PackCount(
    @androidx.room.ColumnInfo(name = "pack_id") val packId: String,
    val n: Int,
)
