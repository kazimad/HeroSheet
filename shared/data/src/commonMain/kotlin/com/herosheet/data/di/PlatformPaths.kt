package com.herosheet.data.di

/** Platform-specific storage locations, supplied by each app at DI start-up. */
interface PlatformPaths {
    /** Absolute path of the Room database file. */
    val databasePath: String

    /** Absolute path of the settings DataStore file (must end in `.preferences_pb`). */
    val settingsPath: String
}
