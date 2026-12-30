package com.herosheet.data.di

import android.content.Context
import androidx.room.Room
import com.herosheet.data.AssetContentSource
import com.herosheet.data.content.ContentSource
import com.herosheet.data.db.HeroSheetDatabase
import com.herosheet.data.db.buildHeroSheetDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraphFactory

@DependencyGraph(AppScope::class)
internal interface AndroidDataGraph :
    DataGraph,
    DataBindings {
    @Provides
    fun provideContentSource(context: Context): ContentSource = AssetContentSource(context.assets)

    @Provides
    @SingleIn(AppScope::class)
    fun provideDatabase(context: Context, paths: PlatformPaths): HeroSheetDatabase =
        buildHeroSheetDatabase(Room.databaseBuilder<HeroSheetDatabase>(context = context, name = paths.databasePath))

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides context: Context,
            @Provides paths: PlatformPaths,
        ): AndroidDataGraph
    }
}

/** Call once per process: the database and the settings file must have a single owner. */
fun createDataGraph(context: Context, paths: PlatformPaths): DataGraph =
    createGraphFactory<AndroidDataGraph.Factory>().create(context.applicationContext, paths)
