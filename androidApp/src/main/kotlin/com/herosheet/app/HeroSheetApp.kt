package com.herosheet.app

import android.app.Application
import com.herosheet.app.di.AndroidAppGraph
import com.herosheet.data.di.PlatformPaths
import com.herosheet.data.di.createDataGraph
import dev.zacsweers.metro.createGraphFactory

class HeroSheetApp : Application() {
    lateinit var graph: AndroidAppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        val paths =
            object : PlatformPaths {
                override val databasePath = "herosheet.db"
                override val settingsPath = filesDir.resolve("settings.preferences_pb").absolutePath
            }
        graph = createGraphFactory<AndroidAppGraph.Factory>().create(createDataGraph(this, paths))
        graph.contentBootstrap.start()
    }
}
