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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.content.ContentState
import com.herosheet.presentation.settings.SettingsViewModel
import android.os.Build

private enum class Tab(val label: String) { Characters("Characters"), Compendium("Compendium"), Settings("Settings") }

@Composable
fun HeroSheetTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun HeroSheetRoot(
    settingsViewModel: SettingsViewModel,
    contentState: ContentState,
) {
    HeroSheetTheme {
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
                NavigationBar {
                    Tab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { selected = index },
                            icon = {},
                            label = { Text(tab.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).let { if (Tab.entries[selected] == Tab.Characters) it else it.padding(16.dp) }) {
                when (Tab.entries[selected]) {
                    Tab.Characters -> CharactersScreen(onOpen = { screen = "sheet:$it" }, onNew = { screen = "builder" })
                    Tab.Compendium -> Placeholder("Compendium")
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

@Composable
private fun Placeholder(title: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text("Coming soon", style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Text("Settings", style = MaterialTheme.typography.headlineMedium)
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Keep screen on", style = MaterialTheme.typography.bodyLarge)
        Switch(checked = state.keepScreenOn, onCheckedChange = viewModel::onKeepScreenOnChanged)
    }
}
