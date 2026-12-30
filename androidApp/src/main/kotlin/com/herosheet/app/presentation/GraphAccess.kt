package com.herosheet.app.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.herosheet.app.di.AndroidAppGraph

/** The app graph for the screens; `MainActivity` provides it. */
val LocalAppGraph = staticCompositionLocalOf<AndroidAppGraph> { error("No AndroidAppGraph provided") }

/** The screen's view model: [create] runs once, then the activity's `ViewModelStore` keeps the result. */
@Composable
inline fun <reified T : ViewModel> graphViewModel(
    key: String? = null,
    crossinline create: AndroidAppGraph.() -> T,
): T {
    val graph = LocalAppGraph.current
    return viewModel(key = key) { graph.create() }
}
