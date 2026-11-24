package com.herosheet.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.presentation.characters.CharacterListItem
import com.herosheet.presentation.characters.CharactersViewModel

@Composable
fun CharactersScreen(
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    viewModel: CharactersViewModel = koinViewModelOf(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<CharacterListItem?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Text("Characters", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(vertical = 16.dp))
            when {
                state.loading -> Text("Loading…")
                state.items.isEmpty() -> Text("No characters yet. Create your first one.", style = MaterialTheme.typography.bodyLarge)
                else ->
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.items, key = { it.id }) { item ->
                            CharacterRow(item, onOpen = { onOpen(item.id) }, onDuplicate = { viewModel.duplicate(item.id) }, onDelete = { toDelete = item })
                        }
                        item { Box(Modifier.padding(bottom = 88.dp)) }
                    }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNew,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Text("New character") }
    }
    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete ${item.name}?") },
            text = { Text("This cannot be undone.") },
            confirmButton = { TextButton({ viewModel.delete(item.id); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CharacterRow(
    item: CharacterListItem,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleLarge)
                Text(item.summary, style = MaterialTheme.typography.bodyMedium)
            }
            Box {
                TextButton({ menu = true }, Modifier.padding(0.dp)) { Text("•••") }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
