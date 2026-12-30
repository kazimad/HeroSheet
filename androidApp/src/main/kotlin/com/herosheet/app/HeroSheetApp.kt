package com.herosheet.app

import android.app.Application
import com.herosheet.app.data.AndroidPlatformPaths
import com.herosheet.app.di.AndroidAppGraph
import com.herosheet.data.di.createDataGraph
import dev.zacsweers.metro.createGraphFactory

class HeroSheetApp : Application() {
    lateinit var graph: AndroidAppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        val data = createDataGraph(this, AndroidPlatformPaths(this))
        graph = createGraphFactory<AndroidAppGraph.Factory>().create(this, data)
        graph.contentBootstrap.start()
    }
}
