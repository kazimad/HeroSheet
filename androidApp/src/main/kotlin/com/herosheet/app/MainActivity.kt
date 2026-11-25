package com.herosheet.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.util.Log
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.herosheet.app.ui.HeroSheetRoot
import com.herosheet.presentation.content.ContentBootstrap
import com.herosheet.presentation.content.ContentState
import com.herosheet.presentation.settings.SettingsViewModel
import com.herosheet.presentation.startup.StartupViewModel
import org.koin.core.context.GlobalContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val settingsViewModel: SettingsViewModel by viewModel()
    private val startupViewModel: StartupViewModel by viewModel()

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

        val bootstrap = GlobalContext.get().get<ContentBootstrap>()
        setContent {
            val content by bootstrap.state.collectAsStateWithLifecycle()
            LaunchedEffect(content) {
                if (content == ContentState.Ready) Log.i("HeroSheet", "content ready after ${bootstrap.loadMillis} ms")
            }
            HeroSheetRoot(settingsViewModel, startupViewModel, content)
        }
    }
}
