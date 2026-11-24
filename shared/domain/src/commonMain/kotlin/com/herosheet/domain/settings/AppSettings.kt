package com.herosheet.domain.settings

import kotlinx.coroutines.flow.Flow

/** Local, non-content app settings. Implemented in the data layer. */
interface AppSettings {
    /** Keep the screen awake while the app is in the foreground. Default: true. */
    val keepScreenOn: Flow<Boolean>

    suspend fun setKeepScreenOn(enabled: Boolean)
}
