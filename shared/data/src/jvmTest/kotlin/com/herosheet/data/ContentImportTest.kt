package com.herosheet.data

import androidx.room.Room
import com.herosheet.data.content.ContentImporter
import com.herosheet.data.content.ImportResult
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.SpellDef
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class ContentImportTest {
    private lateinit var db: HeroSheetDatabase
    private lateinit var importer: ContentImporter
    private val source = DirectoryContentSource(File("content"))

    @BeforeTest
    fun setUp() {
        db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
        importer = ContentImporter(source, db.contentDao())
    }

    @AfterTest
    fun tearDown() = db.close()

    @Test
    fun importsTheSrdWithTheExpectedCounts() =
        runBlocking {
            assertEquals(mapOf("srd-2024" to ImportResult.IMPORTED), importer.importAll())
            val dao = db.contentDao()
            assertEquals(12, dao.countEnabled("class"))
            assertEquals(12, dao.countEnabled("subclass"))
            assertEquals(9, dao.countEnabled("species"))
            assertEquals(4, dao.countEnabled("background"))
            assertEquals(17, dao.countEnabled("feat"))
            assertEquals(339, dao.countEnabled("spell"))
            val pack = assertNotNull(dao.pack("srd-2024"))
            assertTrue(pack.attribution.contains("Creative Commons Attribution 4.0"))
            assertEquals("CC-BY-4.0", pack.license)
            assertFalse(pack.isPrivate)
        }

    @Test
    fun secondRunWithSameVersionDoesNotReimport() =
        runBlocking {
            importer.importAll()
            val dao = db.contentDao()
            // A marker row would vanish if the pack were replaced again.
            dao.insertEntities(
                listOf(
                    com.herosheet.data.db
                        .ContentEntity("marker", "srd-2024", "reference", "m", "5e-2024", "{}"),
                ),
            )
            assertEquals(mapOf("srd-2024" to ImportResult.UNCHANGED), importer.importAll())
            assertEquals(1, dao.entitiesOf(listOf("srd-2024")).count { it.id == "marker" })
        }

    @Test
    fun changedVersionReplacesThePackAndKeepsItsEnabledFlag() =
        runBlocking {
            importer.importAll()
            val dao = db.contentDao()
            dao.setEnabled("srd-2024", false)
            dao.insertPack(assertNotNull(dao.pack("srd-2024")).copy(version = "old"))
            assertEquals(ImportResult.IMPORTED, importer.importPack("srd-2024"))
            assertFalse(assertNotNull(dao.pack("srd-2024")).enabled)
            assertEquals(0, dao.countEnabled("class"))
        }

    @Test
    fun repositoryBuildsAWorkingIndex() =
        runBlocking {
            importer.importAll()
            val index = RoomContentRepository(db.contentDao()).loadIndex(listOf("srd-2024"))
            assertEquals(emptyList(), index.problems)
            val paladin = assertNotNull(index.find<ClassDef>("srd-2024:paladin"))
            assertEquals(10, paladin.hitDie)
            assertEquals(339, index.all<SpellDef>().size)
            assertEquals(
                emptyList(),
                RoomContentRepository(db.contentDao())
                    .loadIndex(emptyList())
                    .entities.keys
                    .toList(),
            )
        }

    @Test
    fun buildingTheFullIndexStaysFast() =
        runBlocking {
            importer.importAll()
            val repo = RoomContentRepository(db.contentDao())
            val took = measureTime { repo.loadIndex(listOf("srd-2024")) }
            // The brief budgets 2 s for a cold start on a mid-range phone; the index is a small part of it.
            assertTrue(took < 3.seconds, "index build took $took")
            val cached = measureTime { repo.loadIndex(listOf("srd-2024")) }
            assertTrue(cached < 100.milliseconds, "cached lookup took $cached")
        }
}
