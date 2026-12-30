package com.herosheet.data.di

import androidx.room.Room
import com.herosheet.data.BundleContentSource
import com.herosheet.data.content.ContentSource
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraphFactory

@DependencyGraph(AppScope::class)
internal interface IosDataGraph :
    DataGraph,
    DataBindings {
    @Provides
    fun provideContentSource(): ContentSource = BundleContentSource()

    @Provides
    @SingleIn(AppScope::class)
    fun provideDatabase(paths: PlatformPaths): HeroSheetDatabase =
        buildHeroSheetDatabase(Room.databaseBuilder<HeroSheetDatabase>(name = paths.databasePath))

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides paths: PlatformPaths,
        ): IosDataGraph
    }
}

/** Call once per process: the database and the settings file must have a single owner. */
fun createDataGraph(paths: PlatformPaths): DataGraph = createGraphFactory<IosDataGraph.Factory>().create(paths)
