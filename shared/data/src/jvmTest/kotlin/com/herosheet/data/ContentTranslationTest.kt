package com.herosheet.data

import androidx.room.Room
import com.herosheet.data.content.ContentImporter
import com.herosheet.data.content.ContentTranslation
import com.herosheet.data.content.ImportResult
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.domain.engine.HeroSheetJson
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.ReferenceDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ContentLanguage
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Pack content in the UI language (ADR-030). */
class ContentTranslationTest {
    private lateinit var db: HeroSheetDatabase
    private val language = ContentLanguage()

    @BeforeTest
    fun setUp() {
        db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
    }

    @AfterTest
    fun tearDown() = db.close()

    @Test
    fun translatesOnlyTextFields() {
        val json =
            HeroSheetJson.parseToJsonElement(
                """{"id":"x:fire","name":"Fire","type":"Fire","list":[{"text":"Fire"}]}""",
            )
        val out = ContentTranslation.apply(json, mapOf("Fire" to "Огонь")).toString()
        assertEquals("""{"id":"x:fire","name":"Огонь","type":"Fire","list":[{"text":"Огонь"}]}""", out)
    }

    @Test
    fun indexFollowsTheContentLanguage() =
        runBlocking {
            ContentImporter(DirectoryContentSource(File("content")), db.contentDao()).importAll()
            val repo = RoomContentRepository(db.contentDao(), language)

            val en = repo.loadIndex(listOf("srd-2024"))
            assertEquals("Wizard", assertNotNull(en.find<ClassDef>("srd-2024:wizard")).name)

            language.set(AppLanguage.RUSSIAN)
            val ru = repo.loadIndex(listOf("srd-2024"))
            assertTrue(ru.problems.isEmpty(), ru.problems.toString())
            assertEquals("Волшебник", assertNotNull(ru.find<ClassDef>("srd-2024:wizard")).name)
            assertEquals("Огненный шар", assertNotNull(ru.find<SpellDef>("srd-2024:fireball")).name)
            assertEquals("Ослеплённый", assertNotNull(ru.find<ReferenceDef>("srd-2024:condition/blinded")).name)
            // Ids, numbers and links stay as they are.
            assertEquals(en.entities.keys, ru.entities.keys)
        }

    @Test
    fun bundledTranslationCoversEveryText() {
        val dictionary = ContentTranslation.parse(File("content/srd-2024/i18n/ru.json").readText())
        val keys = setOf("name", "description", "text", "prompt", "higherLevels", "condition")
        val missing = mutableListOf<String>()

        fun walk(e: kotlinx.serialization.json.JsonElement) {
            when (e) {
                is kotlinx.serialization.json.JsonObject ->
                    e.forEach { (k, v) ->
                        val text = (v as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
                        if (k in keys && text != null) {
                            if (text !in dictionary) missing += text
                        } else {
                            walk(v)
                        }
                    }
                is kotlinx.serialization.json.JsonArray -> e.forEach(::walk)
                else -> Unit
            }
        }
        File("content/srd-2024")
            .walkTopDown()
            .filter { it.isFile && it.extension == "json" && it.name != "pack.json" && it.parentFile.name != "i18n" }
            .forEach { walk(HeroSheetJson.parseToJsonElement(it.readText())) }
        assertTrue(missing.isEmpty(), "Untranslated: ${missing.take(5)}")
    }

    @Test
    fun changedTranslationIsPickedUpWithoutANewPackVersion() =
        runBlocking {
            val importer = ContentImporter(DirectoryContentSource(File("content")), db.contentDao())
            importer.importAll()
            val dao = db.contentDao()
            val id = ContentTranslation.rowId("srd-2024", "ru")
            dao.insertEntities(listOf(assertNotNull(dao.entity(id)).copy(json = "{}")))
            assertEquals(mapOf("srd-2024" to ImportResult.IMPORTED), importer.importAll())
            assertTrue(assertNotNull(dao.entity(id)).json.length > 1000)
            assertEquals(mapOf("srd-2024" to ImportResult.UNCHANGED), importer.importAll())
        }
}
