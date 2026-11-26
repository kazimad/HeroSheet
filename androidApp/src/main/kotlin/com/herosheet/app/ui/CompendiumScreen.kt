package com.herosheet.app.ui

import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.compendium.CompendiumCategory
import com.herosheet.presentation.compendium.CompendiumViewModel
import com.herosheet.presentation.compendium.FilterOption

@Composable
fun CompendiumScreen(viewModel: CompendiumViewModel = koinViewModelOf()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val strings = strings
    LaunchedEffect(strings) { viewModel.setStrings(strings) }
    val f = state.filters
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.tab_compendium), style = MaterialTheme.typography.headlineMedium)
        ChipRow {
            CompendiumCategory.entries.forEach { c ->
                FilterChip(state.category == c, { viewModel.selectCategory(c) }, label = { Text(c.title(strings)) })
            }
        }
        OutlinedTextField(
            state.query,
            viewModel::setQuery,
            Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.search_in, state.category.title(strings).lowercase())) },
            singleLine = true,
        )
        when (state.category) {
            CompendiumCategory.SPELLS -> {
                ChipRow {
                    (0..9).forEach { l ->
                        FilterChip(l in f.spellLevels, { viewModel.toggleSpellLevel(l) }, label = { Text(if (l == 0) strings.spellLevel(0) else stringResource(R.string.spell_level_short, l)) })
                    }
                }
                ChipRow {
                    FilterChip(f.concentration, { viewModel.setFilters(f.copy(concentration = !f.concentration)) }, label = { Text(strings.concentration) })
                    FilterChip(f.ritual, { viewModel.setFilters(f.copy(ritual = !f.ritual)) }, label = { Text(strings.ritual) })
                    state.schools.forEach { o ->
                        FilterChip(f.school == o.id, { viewModel.setFilters(f.copy(school = if (f.school == o.id) null else o.id)) }, label = { Text(o.label) })
                    }
                }
                ChipRow {
                    state.spellClasses.forEach { o ->
                        FilterChip(f.spellClass == o.id, { viewModel.setFilters(f.copy(spellClass = if (f.spellClass == o.id) null else o.id)) }, label = { Text(o.label) })
                    }
                }
            }
            CompendiumCategory.ITEMS ->
                ChipRow { single(state.itemCategories, f.itemCategory) { viewModel.setFilters(f.copy(itemCategory = it)) } }
            CompendiumCategory.FEATS ->
                ChipRow { single(state.featCategories, f.featCategory) { viewModel.setFilters(f.copy(featCategory = it)) } }
            else -> Unit
        }
        Text(stringResource(R.string.x_of_y, state.rows.size, state.total), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(vertical = 4.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(state.rows, key = { it.id }) { row ->
                Column(Modifier.fillMaxWidth().clickable { viewModel.open(row.id) }.padding(vertical = 8.dp)) {
                    Text(row.name, style = MaterialTheme.typography.titleMedium)
                    if (row.subtitle.isNotBlank()) Text(row.subtitle, style = MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    }
    state.detail?.let { d ->
        AlertDialog(
            onDismissRequest = viewModel::closeDetail,
            title = { Column { Text(d.title); Text(d.subtitle, style = MaterialTheme.typography.labelLarge) } },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    d.facts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    d.sections.forEach { sec ->
                        Text(sec.title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(sec.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = { TextButton(viewModel::closeDetail) { Text(stringResource(R.string.close)) } },
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun single(
    options: List<FilterOption>,
    selected: String?,
    onChange: (String?) -> Unit,
) {
    options.forEach { o -> FilterChip(selected == o.id, { onChange(if (selected == o.id) null else o.id) }, label = { Text(o.label) }) }
}
