package com.herosheet.data

import androidx.room.Room
import com.herosheet.data.content.ContentSource
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import com.herosheet.data.di.DataBindings
import com.herosheet.data.di.DataGraph
import com.herosheet.data.di.PlatformPaths
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.settings.AppLanguage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** The shared data bindings with an in-memory database. Metro checks the wiring; this checks what is shared. */
@DependencyGraph(AppScope::class)
internal interface TestDataGraph :
    DataGraph,
    DataBindings {
    val database: HeroSheetDatabase

    @Provides
    fun provideContentSource(): ContentSource = DirectoryContentSource(File("content"))

    @Provides
    @SingleIn(AppScope::class)
    fun provideDatabase(): HeroSheetDatabase = buildHeroSheetDatabase(Room.inMemoryDatabaseBuilder<HeroSheetDatabase>())

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides paths: PlatformPaths,
        ): TestDataGraph
    }
}

class DataGraphTest {
    private val dir = createTempDirectory("herosheet").toFile()
    private val graph =
        createGraphFactory<TestDataGraph.Factory>().create(
            object : PlatformPaths {
                override val databasePath = "unused"
                override val settingsPath = File(dir, "settings.preferences_pb").absolutePath
            },
        )

    @AfterTest
    fun tearDown() {
        graph.database.close()
        dir.deleteRecursively()
    }

    @Test
    fun everyValueIsASingleInstance() {
        assertSame(graph.settings, graph.settings)
        assertSame(graph.characters, graph.characters)
        assertSame(graph.content, graph.content)
        assertSame(graph.packs, graph.packs)
        assertSame(graph.contentImporter, graph.contentImporter)
        assertSame(graph.contentLanguage, graph.contentLanguage)
    }

    /** The repositories must share one content cache and one language, or a change would not reach the other screens. */
    @Test
    fun contentFollowsTheLanguageAndThePackSwitch() =
        runBlocking {
            graph.contentImporter.importAll()

            suspend fun wizard() = graph.content.loadIndex(listOf("srd-2024")).find<ClassDef>("srd-2024:wizard")

            assertEquals("Wizard", assertNotNull(wizard()).name)
            graph.contentLanguage.set(AppLanguage.RUSSIAN)
            assertEquals("Волшебник", assertNotNull(wizard()).name)
            graph.packs.setEnabled("srd-2024", false)
            assertNull(wizard())
        }
}
