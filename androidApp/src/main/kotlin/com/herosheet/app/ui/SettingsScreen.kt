package com.herosheet.app.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.domain.repository.PackInfo
import com.herosheet.domain.settings.ThemeMode
import com.herosheet.presentation.settings.AboutText
import com.herosheet.presentation.settings.PacksViewModel
import com.herosheet.presentation.settings.SettingsViewModel

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    packsViewModel: PacksViewModel = koinViewModelOf(),
) {
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val packs by packsViewModel.state.collectAsStateWithLifecycle()
    var about by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<PackInfo?>(null) }
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching { readText(context, uri) }
                    .onSuccess(packsViewModel::importPack)
                    .onFailure { packsViewModel.importFailed("Could not read the file: ${it.message}") }
            }
        }

    if (about) {
        BackHandler { about = false }
        AboutScreen(packs.attributions, packs.packs, onBack = { about = false })
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Keep screen on", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = settings.keepScreenOn, onCheckedChange = settingsViewModel::onKeepScreenOnChanged)
        }
        Section("Theme") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark").forEach { (m, label) ->
                    FilterChip(settings.themeMode == m, { settingsViewModel.onThemeModeChanged(m) }, label = { Text(label) })
                }
            }
        }
        Section("Content packs") {
            packs.packs.forEach { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${p.entityCount} entries · version ${p.version} · ${p.license}${if (p.isPrivate) " · private" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (p.isPrivate) TextButton({ toDelete = p }) { Text("Remove") }
                        Switch(p.enabled, { packsViewModel.setEnabled(p.id, it) })
                    }
                }
            }
            BigButton("Import pack…", { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !packs.importing)
            Text(
                "A pack bundle is one JSON file (see docs/data-model/pack-bundle.md). A switched-off pack takes no part in choices or calculations.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Section("About") { BigButton("About & legal", { about = true }) }
    }
    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Remove ${p.name}?") },
            text = { Text("Characters that use this pack keep working but will list its content as missing.") },
            confirmButton = { TextButton({ packsViewModel.delete(p.id); toDelete = null }) { Text("Remove") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancel") } },
        )
    }
    if (packs.importMessage != null || packs.importErrors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = packsViewModel::dismissImportResult,
            title = { Text(if (packs.importErrors.isEmpty()) "Pack imported" else "Could not import this file") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    packs.importMessage?.let { Text(it) }
                    packs.importErrors.forEach { Text("• $it", Modifier.padding(bottom = 4.dp)) }
                    if (packs.importErrors.isNotEmpty()) Text("Nothing was changed.", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = { TextButton(packsViewModel::dismissImportResult) { Text("OK") } },
        )
    }
}

private fun readText(
    context: Context,
    uri: android.net.Uri,
): String =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        ?: error("The file could not be opened.")

@Composable
private fun AboutScreen(
    attributions: List<Pair<String, String>>,
    packs: List<PackInfo>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TextButton(onBack) { Text("‹ Settings") }
        Text("About & legal", style = MaterialTheme.typography.headlineMedium)
        Text("${AboutText.APP_NAME} $version", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Text(AboutText.DISCLAIMER, Modifier.padding(top = 8.dp))
        Section("Content licences") {
            Text(AboutText.SRD_NOTE)
            attributions.forEach { (name, text) ->
                Text(name, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Section("Content versions") {
            packs.forEach { Text("${it.name}: ${it.version}${if (it.enabled) "" else " (off)"}") }
        }
    }
}
