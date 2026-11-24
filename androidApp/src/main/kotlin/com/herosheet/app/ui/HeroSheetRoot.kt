package com.herosheet.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.content.ContentState
import com.herosheet.presentation.settings.SettingsViewModel

private const val NAV_MAX_FONT_SCALE = 1.3f

private enum class Tab(val label: String) { Characters("Characters"), Compendium("Compendium"), Settings("Settings") }

@Composable
fun HeroSheetRoot(
    settingsViewModel: SettingsViewModel,
    contentState: ContentState,
) {
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    HeroSheetTheme(settings.themeMode) {
        var selected by rememberSaveable { mutableIntStateOf(0) }
        // Full-screen flows: "builder" or "sheet:<id>"; null = the tab bar.
        var screen by rememberSaveable { mutableStateOf<String?>(null) }
        if (contentState != ContentState.Ready) {
            ContentGate(contentState)
            return@HeroSheetTheme
        }
        when {
            screen == "builder" ->
                BuilderScreen(onClose = { screen = null }, onCreated = { screen = "sheet:$it" })
            screen?.startsWith("sheet:") == true ->
                SheetScreen(screen!!.removePrefix("sheet:"), onBack = { screen = null })
            else -> Scaffold(
            bottomBar = {
                // Labels stay on one line: cap font scaling for the bar only (body text still scales fully).
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = minOf(density.fontScale, NAV_MAX_FONT_SCALE))) {
                NavigationBar {
                    Tab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = {},
                            label = { Text(tab.label, maxLines = 1) },
                        )
                    }
                }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).let { if (Tab.entries[selected] == Tab.Characters) it else it.padding(16.dp) }) {
                when (Tab.entries[selected]) {
                    Tab.Characters -> CharactersScreen(onOpen = { screen = "sheet:$it" }, onNew = { screen = "builder" })
                    Tab.Compendium -> CompendiumScreen()
                    Tab.Settings -> SettingsScreen(settingsViewModel)
                }
            }
        }
        }
    }
}

@Composable
private fun ContentGate(state: ContentState) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        when (state) {
            is ContentState.Failed -> {
                Text("Could not load game content", style = MaterialTheme.typography.titleLarge)
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            }
            else -> {
                CircularProgressIndicator()
                Text("Preparing game content…", Modifier.padding(top = 16.dp))
            }
        }
    }
}
