package com.herosheet.app.domain

/** Facts about the installed app, for the About screen. */
interface AppInfo {
    /** Empty when unknown. */
    val versionName: String
}
