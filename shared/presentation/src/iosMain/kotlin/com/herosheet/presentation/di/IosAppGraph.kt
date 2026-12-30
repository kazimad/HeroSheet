package com.herosheet.presentation.di

import com.herosheet.data.di.DataGraph
import com.herosheet.data.di.PlatformPaths
import com.herosheet.data.di.createDataGraph
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.createGraphFactory

@DependencyGraph(AppScope::class)
internal interface IosAppGraph :
    AppGraph,
    UseCaseBindings {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes data: DataGraph,
        ): IosAppGraph
    }
}

/** Swift calls this once and keeps the graph for the life of the process: `IosAppGraphKt.createAppGraph(...)`. */
fun createAppGraph(databasePath: String, settingsPath: String): AppGraph {
    val paths =
        object : PlatformPaths {
            override val databasePath = databasePath
            override val settingsPath = settingsPath
        }
    return createGraphFactory<IosAppGraph.Factory>().create(createDataGraph(paths))
}
