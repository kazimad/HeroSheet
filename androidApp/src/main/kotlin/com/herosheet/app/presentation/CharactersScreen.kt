package com.herosheet.app.presentation

import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.characters.CharacterListItem
import com.herosheet.presentation.characters.CharactersViewModel

/**
 * Character list (docs/design/lantern.md): the character opened last on top under "Last played", the rest under "All".
 * Each card shows a monogram, the class line and an HP bar.
 */
@Composable
fun CharactersScreen(
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    viewModel: CharactersViewModel = graphViewModel { charactersViewModel() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<CharacterListItem?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                Text(stringResource(R.string.characters_title), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                if (state.items.isNotEmpty()) {
                    val n = state.items.size
                    Text(pluralStringResource(R.plurals.character_count, n, n), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            when {
                state.loading -> Text(stringResource(R.string.loading), Modifier.padding(4.dp))
                state.items.isEmpty() -> Text(stringResource(R.string.characters_empty), Modifier.padding(4.dp), style = MaterialTheme.typography.bodyLarge)
                else -> {
                    val last = state.items.firstOrNull { it.id == state.lastPlayedId }.takeIf { state.items.size > 1 }
                    val rest = state.items.filter { it.id != last?.id }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        last?.let { item ->
                            item(key = "h-last") { ListHeading(stringResource(R.string.characters_last_played)) }
                            item(key = "last-${item.id}") {
                                CharacterCard(item, highlighted = true, { onOpen(item.id) }, { viewModel.duplicate(item.id) }, { toDelete = item })
                            }
                            item(key = "h-all") { ListHeading(stringResource(R.string.characters_all)) }
                        }
                        items(rest, key = { it.id }) { item ->
                            CharacterCard(item, highlighted = false, { onOpen(item.id) }, { viewModel.duplicate(item.id) }, { toDelete = item })
                        }
                        item { Box(Modifier.padding(bottom = 88.dp)) }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            // The button hides its text from the accessibility tree, so the icon has to carry the name.
            icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_character)) },
            text = { Text(stringResource(R.string.new_character)) },
        )
    }
    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_character_title, item.name)) },
            text = { Text(stringResource(R.string.cannot_be_undone)) },
            confirmButton = { TextButton({ viewModel.delete(item.id); toDelete = null }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton({ toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ListHeading(text: String) {
    Text(
        text.uppercase(),
        Modifier.padding(start = 6.dp, top = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun CharacterCard(
    item: CharacterListItem,
    highlighted: Boolean,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = if (highlighted) cs.surfaceContainerHigh else cs.surfaceContainer,
        border = BorderStroke(1.dp, if (highlighted) cs.primary.copy(alpha = 0.5f) else cs.outlineVariant),
    ) {
        Row(
            Modifier.clickable(onClickLabel = stringResource(R.string.open_sheet), onClick = onOpen).padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .background(if (highlighted) cs.primaryContainer else cs.surfaceContainerHighest, MaterialTheme.shapes.medium)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item.name.trim().take(1).uppercase().ifEmpty { "?" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (highlighted) cs.onPrimaryContainer else cs.onSurface,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium)
                Text(item.summary, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                item.hpMax?.let { max ->
                    val hpDescription = stringResource(R.string.hit_points_of, item.hpCurrent, max)
                    Row(
                        Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) { contentDescription = hpDescription },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HpBar(item.hpCurrent, max, Modifier.weight(1f))
                        Text("${item.hpCurrent}/$max", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                    }
                }
            }
            Box {
                IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options_for, item.name)) }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.duplicate)) }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
