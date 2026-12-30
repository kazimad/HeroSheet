package com.herosheet.app.data

import android.content.Context
import com.herosheet.data.di.PlatformPaths

/** Where the app keeps its data on Android. */
class AndroidPlatformPaths(
    context: Context,
) : PlatformPaths {
    /** Room puts a bare file name into the app's database folder. */
    override val databasePath = "herosheet.db"
    override val settingsPath: String = context.filesDir.resolve("settings.preferences_pb").absolutePath
}
