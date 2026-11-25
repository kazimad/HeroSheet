package com.herosheet.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.herosheet.domain.model.ClassDef
import com.herosheet.domain.model.CoinUnit
import com.herosheet.presentation.sheet.CustomEffect
import com.herosheet.presentation.sheet.CustomEffectGroup
import com.herosheet.presentation.sheet.customItemSummary
import com.herosheet.presentation.sheet.availableSpellRows
import com.herosheet.presentation.sheet.canPickSpell
import com.herosheet.presentation.sheet.label
import com.herosheet.presentation.sheet.spellCounts
import com.herosheet.domain.model.ItemDef
import com.herosheet.domain.model.SpellDef
import com.herosheet.domain.model.SpellListDef
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Actions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActionsTab(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    Section("Attacks") {
        state.attacks().forEach { a ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.titleMedium)
                        Text(listOfNotNull(a.damage.ifBlank { null }, a.note).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(signed(a.toHit), style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
    Section("Resources") {
        if (s.resources.isEmpty()) Text("This character has no tracked resources.")
        s.resources.forEach { r ->
            val used = c.state.resourcesUsed[r.id] ?: 0
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(r.name, style = MaterialTheme.typography.titleSmall)
                    Text("${rechargeLabel(r.recharge.name)}${r.die?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                }
                BigButton("−", { vm.spend(r.id, 1) }, enabled = used < r.max, description = "Use one ${r.name}")
                Text("${r.max - used}/${r.max}", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                BigButton("+", { vm.spend(r.id, -1) }, enabled = used > 0, description = "Restore one ${r.name}")
            }
        }
    }
    Section("Actions") {
        if (s.actions.isEmpty()) Text("No special actions.")
        s.actions.forEach { a ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("${a.name} · ${a.actionType}", style = MaterialTheme.typography.titleSmall)
                    if (a.description.isNotBlank()) Text(a.description, style = MaterialTheme.typography.bodyMedium)
                    a.resourceId?.let { id ->
                        val max = s.resourcesMax[id] ?: 0
                        val used = c.state.resourcesUsed[id] ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${max - used}/$max uses", Modifier.weight(1f))
                            BigButton("Use", { vm.spend(id, 1) }, enabled = used < max)
                        }
                    }
                }
            }
        }
    }
}

private fun rechargeLabel(name: String) =
    when (name) {
        "SHORT_REST" -> "Short Rest"
        "LONG_REST" -> "Long Rest"
        "DAWN" -> "Dawn"
        "TURN" -> "Each turn"
        else -> "—"
    }

// ---------------------------------------------------------------- Spells

@Composable
internal fun ManageSpellsDialog(
    state: SheetUiState,
    vm: SheetViewModel,
    onClose: () -> Unit,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    val available = state.availableSpellRows()
    var picked by remember { mutableStateOf(c.state.preparedSpells.toSet()) }
    var query by remember { mutableStateOf("") }
    val counts = state.spellCounts(picked)
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Column {
                Text("Manage spells")
                Text(counts.label(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search") }, singleLine = true)
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    available.filter { it.name.contains(query, ignoreCase = true) }.forEach { sp ->
                        val canPick = state.canPickSpell(picked, sp.id)
                        SelectRow(
                            text = sp.name,
                            selected = sp.id in picked,
                            radio = false,
                            enabled = canPick,
                            supporting = (if (sp.level == 0) "Cantrip" else "Level ${sp.level}") + if (canPick) "" else " · limit reached",
                            onClick = { picked = if (sp.id in picked) picked - sp.id else picked + sp.id },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton({ vm.setPrepared(picked.toList()); onClose() }) { Text("Save") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- Features

@Composable
fun FeaturesTab(state: SheetUiState) {
    val s = state.sheet ?: return
    Section("Proficiencies & senses") {
        s.proficiencies.filterKeys { it != "save" && it != "skill" }.forEach { (kind, ids) ->
            Text("${kind.replaceFirstChar { it.uppercase() }}: ${ids.joinToString { prettyId(it) }}", style = MaterialTheme.typography.bodyMedium)
        }
        if (s.senses.isNotEmpty()) Text("Senses: ${s.senses.entries.joinToString { "${it.key} ${it.value} ft" }}")
        if (s.resistances.isNotEmpty()) Text("Resistances: ${s.resistances.joinToString { prettyId(it) }}")
        Text("Speed: ${s.speeds.entries.joinToString { "${it.key} ${it.value} ft" }}")
    }
    Section("Features") {
        s.features.filter { !it.hidden }.sortedWith(compareBy({ it.level ?: 0 }, { it.name })).forEach { f ->
            var open by remember(f.id) { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable(onClickLabel = if (open) "Collapse" else "Expand") { open = !open }) {
                Column(Modifier.padding(12.dp)) {
                    Text("${f.name}${f.level?.let { " · level $it" } ?: ""}", style = MaterialTheme.typography.titleSmall)
                    Text(state.nameOf(f.sourceId), style = MaterialTheme.typography.labelSmall)
                    if (open && f.description.isNotBlank()) Text(f.description, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Inventory

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryTab(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    var adding by remember { mutableStateOf(false) }
    Text("Armor Class ${s.armorClass}", style = MaterialTheme.typography.titleMedium)
    if (s.unresolvedInventory.isNotEmpty()) {
        Text("Some equipped items are not in the loaded content, so AC may be inaccurate.", color = MaterialTheme.colorScheme.error)
    }
    var moreCoins by rememberSaveable { mutableStateOf(false) }
    Section("Coins") {
        val shown = if (moreCoins) CoinUnit.entries.reversed() else listOf(CoinUnit.GP, CoinUnit.SP, CoinUnit.CP)
        shown.forEach { unit -> CoinRow(unit, c.state.currency.amount(unit)) { vm.adjustCurrency(unit, it) } }
        TextButton({ moreCoins = !moreCoins }) { Text(if (moreCoins) "Hide electrum and platinum" else "Show electrum and platinum") }
    }
    Section("Items") {
        if (c.state.inventory.isEmpty()) Text("Nothing carried.")
        c.state.inventory.forEachIndexed { i, e ->
            val def = e.id?.let { state.index[it] as? ItemDef }
            Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                FlowRow(
                    Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(def?.name ?: e.name ?: "Item", style = MaterialTheme.typography.titleSmall)
                        Text(
                            listOfNotNull(
                                def?.category,
                                def?.armor?.let { "AC ${it.baseAc}" },
                                def?.weapon?.damage?.let { "${it.dice}" },
                                customItemSummary(e.grants).takeIf { it.isNotEmpty() },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    BigButton("−", { vm.setQuantity(i, e.qty - 1) }, enabled = e.qty > 1, description = "Decrease quantity")
                    Text("×${e.qty}", Modifier.padding(horizontal = 6.dp))
                    BigButton("+", { vm.setQuantity(i, e.qty + 1) }, description = "Increase quantity")
                    Switch(e.equipped, { vm.toggleEquipped(i) }, Modifier.padding(start = 8.dp).semantics { contentDescription = "Equipped: ${def?.name ?: e.name ?: "item"}" })
                    TextButton({ vm.removeItem(i) }, Modifier.semantics { contentDescription = "Remove ${def?.name ?: e.name ?: "item"}" }) { Text("✕") }
                }
            }
        }
        BigButton("Add item", { adding = true }, Modifier.padding(top = 8.dp))
    }
    if (adding) AddItemDialog(state, vm) { adding = false }
}

@Composable
private fun AddItemDialog(
    state: SheetUiState,
    vm: SheetViewModel,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf(false) }
    val items = remember(state.index) { state.index.all<ItemDef>().sortedBy { it.name } }
    if (custom) {
        CustomItemDialog(query.trim(), onAdd = { name, effects -> vm.addCustomItem(name, effects); onClose() }, onClose = onClose)
        return
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Add item") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search or type a custom name") }, singleLine = true)
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    items.filter { it.name.contains(query, ignoreCase = true) }.take(40).forEach { item ->
                        SelectRow(item.name, false, { vm.addItem(item.id, item.name); onClose() }, supporting = item.category)
                    }
                }
            }
        },
        confirmButton = { TextButton({ custom = true }) { Text("Custom item…") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

/** A custom item: a name and bonuses to stats, applied while the item is equipped. */
@Composable
private fun CustomItemDialog(
    initialName: String,
    onAdd: (String, Map<String, Int>) -> Unit,
    onClose: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var effects by rememberSaveable(stateSaver = EffectsSaver) { mutableStateOf(emptyMap<String, Int>()) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Custom item") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                var group: CustomEffectGroup? = null
                CustomEffect.entries.forEach { effect ->
                    if (effect.group != group) {
                        group = effect.group
                        Text(effect.group.title, Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                    }
                    val value = effects[effect.key] ?: 0
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(effect.label, Modifier.weight(1f))
                        BigButton("−", { effects = effects + (effect.key to (value - 1).coerceAtLeast(CustomEffect.MIN)) }, description = "Decrease ${effect.label}")
                        Text(
                            if (value > 0) "+$value" else "$value",
                            Modifier.widthIn(min = 44.dp).padding(horizontal = 4.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        BigButton("+", { effects = effects + (effect.key to (value + 1).coerceAtMost(CustomEffect.MAX)) }, description = "Increase ${effect.label}")
                    }
                }
            }
        },
        confirmButton = { TextButton({ onAdd(name, effects) }, enabled = name.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

private val EffectsSaver =
    androidx.compose.runtime.saveable.Saver<Map<String, Int>, ArrayList<String>>(
        save = { map -> ArrayList(map.map { "${it.key}=${it.value}" }) },
        restore = { list -> list.associate { it.substringBefore('=') to it.substringAfter('=').toInt() } },
    )

// ---------------------------------------------------------------- Notes

@Composable
fun NotesTab(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val profile = state.character?.profile ?: return
    DebouncedField("Notes", profile.notes.orEmpty(), vm::setNotes)
    DebouncedField("Backstory", profile.backstory.orEmpty(), vm::setBackstory)
}

/** Text is kept locally while typing and saved shortly after the last keystroke. */
@Composable
private fun DebouncedField(
    label: String,
    initial: String,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    LaunchedEffect(text) {
        if (text != initial) {
            delay(SAVE_DELAY_MS)
            onSave(text)
        }
    }
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().padding(bottom = 12.dp), label = { Text(label) }, minLines = 5)
}

private const val SAVE_DELAY_MS = 600L

@Composable
private fun CoinRow(
    unit: CoinUnit,
    amount: Int,
    onAdjust: (Int) -> Unit,
) {
    val name = unit.label.lowercase()
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "$amount ${unit.name.lowercase()}",
            Modifier.widthIn(min = 96.dp).semantics { contentDescription = "$amount $name pieces" },
            style = MaterialTheme.typography.titleMedium,
        )
        BigButton("−10", { onAdjust(-10) }, enabled = amount > 0, description = "Remove 10 $name")
        BigButton("−1", { onAdjust(-1) }, enabled = amount > 0, description = "Remove 1 $name")
        BigButton("+1", { onAdjust(1) }, description = "Add 1 $name")
        BigButton("+10", { onAdjust(10) }, description = "Add 10 $name")
    }
}
