package com.herosheet.app.di

import android.content.Context
import com.herosheet.app.data.PackageAppInfo
import com.herosheet.app.data.UriPackFileReader
import com.herosheet.app.domain.AppInfo
import com.herosheet.app.domain.PackFileReader
import com.herosheet.data.di.DataGraph
import com.herosheet.presentation.di.AppGraph
import com.herosheet.presentation.di.UseCaseBindings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Binds
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Provides

/** The app's object graph (ADR-035). `HeroSheetApp` creates the only instance. */
@DependencyGraph(AppScope::class)
interface AndroidAppGraph :
    AppGraph,
    UseCaseBindings {
    val packFileReader: PackFileReader
    val appInfo: AppInfo

    @Binds
    val UriPackFileReader.bindPackFileReader: PackFileReader

    @Binds
    val PackageAppInfo.bindAppInfo: AppInfo

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides context: Context,
            @Includes data: DataGraph,
        ): AndroidAppGraph
    }
}
