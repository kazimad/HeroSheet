package com.herosheet.presentation.content

import com.herosheet.data.content.ContentImporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ContentState {
    data object Loading : ContentState

    data object Ready : ContentState

    data class Failed(
        val message: String,
    ) : ContentState
}

/** Imports the bundled packs on start-up (a no-op when versions are unchanged) and reports progress to the UI. */
class ContentBootstrap(
    private val importer: ContentImporter,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutableState = MutableStateFlow<ContentState>(ContentState.Loading)
    val state: StateFlow<ContentState> = mutableState

    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            mutableState.value =
                try {
                    importer.importAll()
                    ContentState.Ready
                } catch (e: Exception) {
                    ContentState.Failed(e.message ?: "Content import failed")
                }
        }
    }
}
