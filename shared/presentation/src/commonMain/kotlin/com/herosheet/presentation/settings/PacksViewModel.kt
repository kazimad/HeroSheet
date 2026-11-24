package com.herosheet.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.repository.PackImportResult
import com.herosheet.domain.repository.PackInfo
import com.herosheet.domain.repository.PackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PacksUiState(
    val packs: List<PackInfo> = emptyList(),
    /** Last import outcome for the dialog: a success line or the list of errors. */
    val importMessage: String? = null,
    val importErrors: List<String> = emptyList(),
    val importing: Boolean = false,
) {
    /** Attribution texts that the About screen must show (one per pack that has one). */
    val attributions: List<Pair<String, String>>
        get() = packs.filter { it.attribution.isNotBlank() }.map { it.name to it.attribution }
}

class PacksViewModel(
    private val packs: PackRepository,
) : ViewModel() {
    private val transient = MutableStateFlow(PacksUiState())

    val state: StateFlow<PacksUiState> =
        combine(packs.observePacks(), transient) { list, t -> t.copy(packs = list) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, PacksUiState())

    fun setEnabled(packId: String, enabled: Boolean) {
        viewModelScope.launch { packs.setEnabled(packId, enabled) }
    }

    fun delete(packId: String) {
        viewModelScope.launch { packs.delete(packId) }
    }

    /** [json] is the text of the chosen file; reading it is the platform's job. */
    fun importPack(json: String) {
        transient.update { it.copy(importing = true, importMessage = null, importErrors = emptyList()) }
        viewModelScope.launch {
            when (val r = packs.importBundle(json)) {
                is PackImportResult.Imported -> {
                    val verb = if (r.replaced) "Updated" else "Imported"
                    transient.update {
                        it.copy(importing = false, importMessage = "$verb \"${r.name}\" (${r.entityCount} entries).")
                    }
                }
                is PackImportResult.Rejected -> transient.update { it.copy(importing = false, importErrors = r.errors) }
            }
        }
    }

    /** For when the platform could not even read the file. */
    fun importFailed(message: String) = transient.update { it.copy(importErrors = listOf(message), importing = false) }

    fun dismissImportResult() = transient.update { it.copy(importMessage = null, importErrors = emptyList()) }
}

/** Static text of the About / Legal screen; pack attributions come from the installed packs. */
object AboutText {
    const val APP_NAME = "HeroSheet"
    const val DISCLAIMER =
        "HeroSheet is an unofficial, offline character sheet for fifth-edition fantasy tabletop role-playing games. " +
            "It is not affiliated with or endorsed by Wizards of the Coast. Everything stays on your device: " +
            "the app makes no network requests and collects no analytics."
    const val SRD_NOTE =
        "Built-in game content comes from the System Reference Document 5.2.1 under the Creative Commons " +
            "Attribution 4.0 International License (CC-BY-4.0)."
}
