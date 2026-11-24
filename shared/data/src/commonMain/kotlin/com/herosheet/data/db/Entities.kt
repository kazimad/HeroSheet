package com.herosheet.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Imported content pack bookkeeping (see AGENT_PROMPT §4.2). */
@Entity(tableName = "content_packs")
data class ContentPackEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    @ColumnInfo(name = "private") val isPrivate: Boolean,
    val license: String,
    val attribution: String,
)

/** Generic content entity: hot filter fields are columns, the rest lives in [json]. */
@Entity(
    tableName = "entities",
    indices = [Index(value = ["type", "ruleset"]), Index(value = ["pack_id"])],
)
data class ContentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    val type: String,
    val name: String,
    val ruleset: String,
    val json: String,
)

/** A character stored as a JSON document following the `Character` schema. */
@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ruleset: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val json: String,
)

/** Filter columns for the spell compendium; the full spell lives in [ContentEntity.json]. */
@Entity(tableName = "spells", indices = [Index(value = ["level"]), Index(value = ["pack_id"])])
data class SpellEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    val level: Int,
    val school: String,
    val concentration: Boolean,
    val ritual: Boolean,
)

/** Which spells a spell list contains. */
@Entity(
    tableName = "spell_list_entries",
    primaryKeys = ["list_id", "spell_id"],
    indices = [Index(value = ["spell_id"]), Index(value = ["pack_id"])],
)
data class SpellListEntryEntity(
    @ColumnInfo(name = "list_id") val listId: String,
    @ColumnInfo(name = "spell_id") val spellId: String,
    @ColumnInfo(name = "pack_id") val packId: String,
)

@Entity(tableName = "subclasses", indices = [Index(value = ["class_id"]), Index(value = ["pack_id"])])
data class SubclassEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "pack_id") val packId: String,
    @ColumnInfo(name = "class_id") val classId: String,
)
