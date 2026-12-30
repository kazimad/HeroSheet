package com.herosheet.app

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.herosheet.app.ui.HeroSheetRoot
import com.herosheet.app.ui.LocalAppGraph
import com.herosheet.presentation.content.ContentState
import com.herosheet.presentation.settings.SettingsViewModel
import com.herosheet.presentation.startup.StartupViewModel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph by lazy { (application as HeroSheetApp).graph }
    private val settingsViewModel: SettingsViewModel by viewModels {
        viewModelFactory { initializer { graph.settingsViewModel() } }
    }
    private val startupViewModel: StartupViewModel by viewModels {
        viewModelFactory { initializer { graph.startupViewModel() } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // FLAG_KEEP_SCREEN_ON only has effect while this window is visible, so no WAKE_LOCK is needed.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settingsViewModel.state.map { it.keepScreenOn }.collect { keepOn ->
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }
        }

        val bootstrap = graph.contentBootstrap
        setContent {
            val content by bootstrap.state.collectAsStateWithLifecycle()
            LaunchedEffect(content) {
                if (content == ContentState.Ready) Log.i("HeroSheet", "content ready after ${bootstrap.loadMillis} ms")
            }
            CompositionLocalProvider(LocalAppGraph provides graph) {
                HeroSheetRoot(settingsViewModel, startupViewModel, content)
            }
        }
    }
}
