package com.herosheet.app.di

import com.herosheet.data.di.DataGraph
import com.herosheet.presentation.di.AppGraph
import com.herosheet.presentation.di.UseCaseBindings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes

/** The app's object graph (ADR-035). `HeroSheetApp` creates the only instance. */
@DependencyGraph(AppScope::class)
interface AndroidAppGraph :
    AppGraph,
    UseCaseBindings {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes data: DataGraph,
        ): AndroidAppGraph
    }
}
