@file:Suppress("ktlint:standard:max-line-length")

package com.herosheet.data

import androidx.room.Room
import com.herosheet.data.content.ContentImporter
import com.herosheet.data.content.RoomContentRepository
import com.herosheet.data.content.RoomPackRepository
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.domain.model.SpellListDef
import com.herosheet.domain.model.SubclassDef
import com.herosheet.domain.repository.PackImportResult
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ContentLanguage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PackManagementTest {
    private val h = """"ruleset":"5e-2024","source":{"pack":"my-books"}"""

    private fun bundle(
        extra: String = "",
        entities: String =
            """{"id":"my-books:oath-of-vengeance","type":"subclass","name":"Oath of Vengeance",$h,
                "classId":"srd-2024:paladin","tags":["paladin"],"features":[]},
               {"type":"patch","target":"srd-2024:spell-list/paladin","op":"append","path":"spells",
                "value":["srd-2024:fireball"]}""",
        header: String = """"id":"my-books","name":"My books","version":"1","ruleset":"5e-2024","license":"private","dependsOn":["srd-2024"]""",
    ) = """{$header,"entities":[$entities]$extra}"""

    private fun withDb(block: suspend (RoomPackRepository, RoomContentRepository) -> Unit) =
        runBlocking {
            val db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
            val importer = ContentImporter(DirectoryContentSource(File("content")), db.contentDao())
            importer.importAll()
            val content = RoomContentRepository(db.contentDao())
            block(RoomPackRepository(db.contentDao(), importer, content), content)
            db.close()
        }

    private fun rejected(r: PackImportResult) = assertIs<PackImportResult.Rejected>(r).errors

    @Test
    fun bundleTranslationsApplyAndShareTheSrdOnes() =
        runBlocking {
            val db = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())
            val importer = ContentImporter(DirectoryContentSource(File("content")), db.contentDao())
            importer.importAll()
            val language = ContentLanguage()
            val content = RoomContentRepository(db.contentDao(), language)
            val packs = RoomPackRepository(db.contentDao(), importer, content)
            val entities =
                """{"id":"my-books:oath-of-vengeance","type":"subclass","name":"Oath of Vengeance",$h,
                    "description":"Choose 2 skills","classId":"srd-2024:paladin","tags":["paladin"],"features":[]}"""
            val translations = ""","translations":{"ru":{"Oath of Vengeance":"Клятва мести"},"xx":{"Oath of Vengeance":"?"}}"""
            assertIs<PackImportResult.Imported>(packs.importBundle(bundle(translations, entities)))

            language.set(AppLanguage.RUSSIAN)
            val sub =
                assertNotNull(
                    content.loadIndex(listOf("srd-2024", "my-books")).find<SubclassDef>("my-books:oath-of-vengeance"),
                )
            assertEquals("Клятва мести", sub.name)
            // Text the SRD translation covers needs no entry in the private pack.
            assertEquals("Выберите 2 навыка", sub.description)
            db.close()
        }

    @Test
    fun importsAPrivatePackWithASubclassAndAPatch() =
        withDb { packs, content ->
            val result = assertIs<PackImportResult.Imported>(packs.importBundle(bundle()))
            assertEquals(1, result.entityCount)
            assertFalse(result.replaced)
            val index = content.loadIndex(listOf("srd-2024", "my-books"))
            assertNotNull(index.find<SubclassDef>("my-books:oath-of-vengeance"))
            assertTrue("srd-2024:fireball" in index.find<SpellListDef>("srd-2024:spell-list/paladin")!!.spells)

            val info = packs.observePacks().first().single { it.id == "my-books" }
            assertTrue(info.isPrivate && info.enabled)
            assertEquals(1, info.entityCount)

            // Switching the private pack off withdraws its entity and its patch.
            packs.setEnabled("my-books", false)
            val without = content.loadIndex(listOf("srd-2024", "my-books"))
            assertEquals(null, without.find<SubclassDef>("my-books:oath-of-vengeance"))
            assertFalse("srd-2024:fireball" in without.find<SpellListDef>("srd-2024:spell-list/paladin")!!.spells)

            // Importing the same id again replaces it and keeps the switch.
            assertTrue(assertIs<PackImportResult.Imported>(packs.importBundle(bundle())).replaced)
            assertFalse(
                packs
                    .observePacks()
                    .first()
                    .single { it.id == "my-books" }
                    .enabled,
            )

            assertTrue(packs.delete("my-books"))
            assertTrue(packs.observePacks().first().none { it.id == "my-books" })
        }

    @Test
    fun disabledBuiltInPackTakesNoPartInTheIndex() =
        withDb { packs, content ->
            assertTrue(content.loadIndex(listOf("srd-2024")).entities.isNotEmpty())
            packs.setEnabled("srd-2024", false)
            assertTrue(content.loadIndex(listOf("srd-2024")).entities.isEmpty())
            assertEquals(emptyList(), packs.enabledPackIds())
            assertFalse(packs.delete("srd-2024"), "built-in packs cannot be removed")
        }

    @Test
    fun rejectsBrokenFilesWithUsefulMessages() =
        withDb { packs, _ ->
            assertTrue(rejected(packs.importBundle("{nope")).single().startsWith("The file is not valid JSON"))
            assertTrue(rejected(packs.importBundle("[]")).single().contains("one JSON object"))
            assertTrue(rejected(packs.importBundle("""{"files":["a.json"]}""")).single().contains("entities"))
            val missing = rejected(packs.importBundle("""{"entities":[]}"""))
            assertTrue(missing.any { it.contains("\"id\"") } && missing.any { it.contains("\"license\"") })

            val foreignId =
                bundle(
                    entities = """{"id":"srd-2024:paladin","type":"subclass","name":"X",$h,"classId":"srd-2024:paladin"}""",
                )
            assertTrue(rejected(packs.importBundle(foreignId)).single().contains("must start with \"my-books:\""))

            val noDep =
                bundle(
                    header = """"id":"my-books","name":"n","version":"1","ruleset":"5e-2024","license":"p","dependsOn":["nope"]""",
                )
            assertTrue(rejected(packs.importBundle(noDep)).single().contains("not installed"))

            val builtIn =
                bundle(header = """"id":"srd-2024","name":"n","version":"1","ruleset":"5e-2024","license":"p"""")
            assertTrue(rejected(packs.importBundle(builtIn)).single().contains("built-in"))

            val badPatch =
                bundle(
                    entities = """{"type":"patch","target":"srd-2024:nothing","op":"append","path":"spells","value":[]}""",
                )
            assertTrue(rejected(packs.importBundle(badPatch)).single().contains("patch target not found"))

            val badEntity =
                bundle(
                    entities = """{"id":"my-books:x","type":"spell","name":"X",$h,"level":"high","school":"evocation"}""",
                )
            assertTrue(rejected(packs.importBundle(badEntity)).single().startsWith("my-books:x"))

            val dup =
                bundle(
                    entities = """{"id":"my-books:a","type":"reference","name":"A",$h},{"id":"my-books:a","type":"reference","name":"B",$h}""",
                )
            assertTrue(rejected(packs.importBundle(dup)).single().contains("duplicate ID"))

            // Nothing was stored by any of the failed imports.
            assertTrue(packs.observePacks().first().none { it.id == "my-books" })
        }

    @Test
    fun theDocumentedExampleBundleImports() =
        withDb { packs, content ->
            val example = File("../../docs/data-model/examples/pack-bundle-example.json").readText()
            assertIs<PackImportResult.Imported>(packs.importBundle(example))
            val index = content.loadIndex(listOf("srd-2024", "example-homebrew"))
            assertTrue("example-homebrew:ember-bolt" in index.find<SpellListDef>("srd-2024:spell-list/wizard")!!.spells)
        }
}
