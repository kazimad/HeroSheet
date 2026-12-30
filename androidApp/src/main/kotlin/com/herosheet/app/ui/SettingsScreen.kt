package com.herosheet.app.ui

import com.herosheet.domain.settings.AppLanguage
import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.FlowRow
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
    packsViewModel: PacksViewModel = graphViewModel { packsViewModel() },
) {
    val settings by settingsViewModel.state.collectAsStateWithLifecycle()
    val packs by packsViewModel.state.collectAsStateWithLifecycle()
    var about by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<PackInfo?>(null) }
    val context = LocalContext.current
    val readFailed = stringResource(R.string.read_file_failed)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching { readText(context, uri) }
                    .onSuccess(packsViewModel::importPack)
                    .onFailure { packsViewModel.importFailed(readFailed.format(it.message.orEmpty())) }
            }
        }

    if (about) {
        BackHandler { about = false }
        AboutScreen(packs.attributions, packs.packs, onBack = { about = false })
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.keep_screen_on), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = settings.keepScreenOn, onCheckedChange = settingsViewModel::onKeepScreenOnChanged)
        }
        Section(stringResource(R.string.theme)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark).forEach { (m, label) ->
                    FilterChip(settings.themeMode == m, { settingsViewModel.onThemeModeChanged(m) }, label = { Text(stringResource(label)) })
                }
            }
        }
        Section(stringResource(R.string.language)) {
            // Language names stay in their own language, so they can be found whatever the current one is.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to stringResource(R.string.language_system), AppLanguage.ENGLISH to "English", AppLanguage.RUSSIAN to "Русский")
                    .forEach { (language, label) ->
                        FilterChip(settings.language == language, { settingsViewModel.onLanguageChanged(language) }, label = { Text(label) })
                    }
            }
        }
        Section(stringResource(R.string.content_packs)) {
            packs.packs.forEach { p ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                pluralStringResource(R.plurals.pack_entries, p.entityCount, p.entityCount) + " · " +
                                    stringResource(R.string.pack_version, p.version) + " · " + p.license +
                                    if (p.isPrivate) " · " + stringResource(R.string.pack_private) else "",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        if (p.isPrivate) TextButton({ toDelete = p }) { Text(stringResource(R.string.remove)) }
                        Switch(p.enabled, { packsViewModel.setEnabled(p.id, it) })
                    }
                }
            }
            BigButton(stringResource(R.string.import_pack), { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }, enabled = !packs.importing)
            Text(
                stringResource(R.string.import_pack_hint),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Section(stringResource(R.string.about)) { BigButton(stringResource(R.string.about_legal), { about = true }) }
    }
    toDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.remove_pack_title, p.name)) },
            text = { Text(stringResource(R.string.remove_pack_text)) },
            confirmButton = { TextButton({ packsViewModel.delete(p.id); toDelete = null }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton({ toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (packs.importMessage != null || packs.importErrors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = packsViewModel::dismissImportResult,
            title = { Text(stringResource(if (packs.importErrors.isEmpty()) R.string.pack_imported else R.string.import_failed)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    packs.importMessage?.let { Text(it.text()) }
                    packs.importErrors.forEach { Text("• $it", Modifier.padding(bottom = 4.dp)) }
                    if (packs.importErrors.isNotEmpty()) Text(stringResource(R.string.nothing_changed), style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = { TextButton(packsViewModel::dismissImportResult) { Text(stringResource(R.string.ok)) } },
        )
    }
}

private fun readText(
    context: Context,
    uri: android.net.Uri,
): String =
    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
        ?: error("The file could not be opened")

@Composable
private fun AboutScreen(
    attributions: List<Pair<String, String>>,
    packs: List<PackInfo>,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackIconButton(onBack)
        Text(stringResource(R.string.about_legal), style = MaterialTheme.typography.headlineMedium)
        Text("${AboutText.APP_NAME} $version", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Text(strings.aboutDisclaimer, Modifier.padding(top = 8.dp))
        Section(stringResource(R.string.content_licences)) {
            Text(strings.aboutSrdNote)
            attributions.forEach { (name, text) ->
                Text(name, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Section(stringResource(R.string.content_versions)) {
            val off = stringResource(R.string.pack_off)
            packs.forEach { Text("${it.name}: ${it.version}${if (it.enabled) "" else " ($off)"}") }
        }
    }
}
