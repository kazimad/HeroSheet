package com.herosheet.app.presentation

import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRail
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.content.ContentState
import com.herosheet.domain.usecase.StartDestination
import com.herosheet.presentation.settings.SettingsViewModel
import com.herosheet.presentation.startup.StartupViewModel

private const val NAV_MAX_FONT_SCALE = 1.3f

private enum class Tab(
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    Characters(R.string.characters_title, Icons.Filled.Person),
    Compendium(R.string.tab_compendium, BookIcon),
    Settings(R.string.settings_title, Icons.Filled.Settings),
}

@Composable
fun HeroSheetRoot(
    settingsViewModel: SettingsViewModel,
    startupViewModel: StartupViewModel,
    contentState: ContentState,
) {
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val layout = rememberWindowLayout()
    HeroSheetTheme(settings.themeMode) {
        ProvideAppLanguage(settings.language) {
        CompositionLocalProvider(LocalWindowLayout provides layout) {
            var selected by rememberSaveable { mutableIntStateOf(0) }
            // Full-screen flows: "builder" or "sheet:<id>"; null = the tabs.
            var screen by rememberSaveable { mutableStateOf<String?>(null) }
            // Wide layout: the character shown next to the list. Survives folding/unfolding (activity recreation).
            var openCharacter by rememberSaveable { mutableStateOf<String?>(null) }
            if (contentState != ContentState.Ready) {
                ContentGate(contentState)
                return@CompositionLocalProvider
            }
            val open: (String) -> Unit = { id ->
                startupViewModel.remember(id)
                if (layout.isWide) openCharacter = id else screen = "sheet:$id"
            }
            // Start on the sheet of the last opened character (the list only when there are no characters). Once per process: the flag is
            // saved, and the ViewModel resolves only once, so rotating or folding does not reopen anything.
            val start by startupViewModel.state.collectAsStateWithLifecycle()
            var startHandled by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(start) {
                val destination = start.destination ?: return@LaunchedEffect
                if (startHandled) return@LaunchedEffect
                startHandled = true
                when (destination) {
                    is StartDestination.OpenCharacter -> open(destination.id)
                    StartDestination.CharacterList -> Unit
                }
            }
            when {
                screen == "builder" ->
                    BuilderScreen(onClose = { screen = null }, onCreated = { id -> screen = null; selected = 0; open(id) })
                screen?.startsWith("sheet:") == true ->
                    SheetScreen(screen!!.removePrefix("sheet:"), onBack = { screen = null })
                layout.isWide -> WideTabs(selected, { selected = it }) {
                    TabContent(Tab.entries[selected], settingsViewModel, onNew = { screen = "builder" }, wide = true, openCharacter, open)
                }
                else -> CompactTabs(selected, { selected = it }) {
                    TabContent(Tab.entries[selected], settingsViewModel, onNew = { screen = "builder" }, wide = false, null, open)
                }
            }
        }
        }
    }
}

@Composable
private fun TabContent(
    tab: Tab,
    settingsViewModel: SettingsViewModel,
    onNew: () -> Unit,
    wide: Boolean,
    openCharacter: String?,
    onOpen: (String) -> Unit,
) {
    when (tab) {
        Tab.Characters ->
            if (wide) {
                // List and the selected character side by side (split at the hinge on a foldable).
                TwoPane(
                    first = { CharactersScreen(onOpen = onOpen, onNew = onNew) },
                    second = {
                        if (openCharacter == null) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.select_character), style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            SheetScreen(openCharacter, onBack = null)
                        }
                    },
                    firstFraction = 0.35f,
                )
            } else {
                CharactersScreen(onOpen = onOpen, onNew = onNew)
            }
        Tab.Compendium -> Column(Modifier.fillMaxSize().padding(16.dp)) { CompendiumScreen() }
        Tab.Settings -> Column(Modifier.fillMaxSize().padding(16.dp)) { SettingsScreen(settingsViewModel) }
    }
}

/** Folded / narrow: bottom navigation bar. */
@Composable
private fun CompactTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold(
        bottomBar = {
            // Labels stay on one line: cap font scaling for the bar only (body text still scales fully).
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = minOf(density.fontScale, NAV_MAX_FONT_SCALE))) {
                NavigationBar {
                    Tab.entries.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selected == index,
                            onClick = { onSelect(index) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label), maxLines = 1) },
                            // Selection in the accent colour; secondaryContainer (the default) is the "magic" role.
                            colors =
                                NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

/** Unfolded / wide: navigation rail on the side, content uses the full width. */
@Composable
private fun WideTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    Scaffold { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = minOf(density.fontScale, NAV_MAX_FONT_SCALE))) {
                NavigationRail {
                    Tab.entries.forEachIndexed { index, tab ->
                        NavigationRailItem(
                            selected = selected == index,
                            onClick = { onSelect(index) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.label), maxLines = 1) },
                            colors =
                                NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxSize()) { content() }
        }
    }
}

@Composable
private fun ContentGate(state: ContentState) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        when (state) {
            is ContentState.Failed -> {
                Text(stringResource(R.string.content_failed), style = MaterialTheme.typography.titleLarge)
                Text(state.message, style = MaterialTheme.typography.bodyMedium)
            }
            else -> {
                CircularProgressIndicator()
                Text(stringResource(R.string.content_preparing), Modifier.padding(top = 16.dp))
            }
        }
    }
}
