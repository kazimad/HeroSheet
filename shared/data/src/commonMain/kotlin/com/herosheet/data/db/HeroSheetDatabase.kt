package com.herosheet.data.db

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(
    entities = [
        ContentPackEntity::class,
        ContentEntity::class,
        CharacterEntity::class,
        SpellEntity::class,
        SpellListEntryEntity::class,
        SubclassEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(HeroSheetDatabaseConstructor::class)
abstract class HeroSheetDatabase : RoomDatabase() {
    abstract fun contentPackDao(): ContentPackDao

    abstract fun characterDao(): CharacterDao

    abstract fun contentDao(): ContentDao
}

// Room generates the `actual` implementations of this constructor.
@Suppress("KotlinNoActualForExpect", "NO_ACTUAL_FOR_EXPECT")
expect object HeroSheetDatabaseConstructor : RoomDatabaseConstructor<HeroSheetDatabase> {
    override fun initialize(): HeroSheetDatabase
}

fun buildHeroSheetDatabase(builder: RoomDatabase.Builder<HeroSheetDatabase>): HeroSheetDatabase =
    builder
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
