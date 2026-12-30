package com.herosheet.app.presentation

import androidx.compose.material3.CardDefaults
import com.herosheet.presentation.sheet.inventoryRows
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.animateContentSize
import com.herosheet.app.R
import com.herosheet.domain.engine.ContentIndex
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.pluralStringResource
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
    Section(stringResource(R.string.attacks)) {
        state.attacks(strings).forEach { a ->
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
    Section(stringResource(R.string.resources)) {
        if (s.resources.isEmpty()) Text(stringResource(R.string.no_resources))
        s.resources.forEach { r ->
            val used = c.state.resourcesUsed[r.id] ?: 0
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(r.name, style = MaterialTheme.typography.titleSmall)
                    Text("${strings.recharge(r.recharge)}${r.die?.let { " · ${strings.dice(it)}" } ?: ""}", style = MaterialTheme.typography.bodySmall)
                }
                BigButton("−", { vm.spend(r.id, 1) }, enabled = used < r.max, description = stringResource(R.string.use_one, r.name))
                Text("${r.max - used}/${r.max}", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                BigButton("+", { vm.spend(r.id, -1) }, enabled = used > 0, description = stringResource(R.string.restore_one, r.name))
            }
        }
    }
    Section(stringResource(R.string.tab_actions)) {
        if (s.actions.isEmpty()) Text(stringResource(R.string.no_actions))
        s.actions.sortedBy { ACTION_ORDER.indexOf(it.actionType) }.forEach { a ->
            var open by rememberSaveable(a.sourceId, a.name) { mutableStateOf(false) }
            val toggle = stringResource(if (open) R.string.collapse else R.string.expand)
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(onClickLabel = toggle) { open = !open }) {
                Column(Modifier.padding(12.dp).animateContentSize()) {
                    Text("${a.name} · ${actionTypeLabel(a.actionType)}", style = MaterialTheme.typography.titleSmall)
                    if (a.description.isNotBlank()) {
                        // Feature texts can be long; the card shows the start until it is opened.
                        Text(
                            a.description.replace("**", ""),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (open) Int.MAX_VALUE else ACTION_PREVIEW_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    a.resourceId?.let { id ->
                        val max = s.resourcesMax[id] ?: 0
                        val used = c.state.resourcesUsed[id] ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pluralStringResource(R.plurals.uses_left, max, max - used, max), Modifier.weight(1f))
                            BigButton(stringResource(R.string.use), { vm.spend(id, 1) }, enabled = used < max)
                        }
                    }
                }
            }
        }
    }
}

private val ACTION_ORDER = listOf("action", "bonus", "reaction", "free")

private const val ACTION_PREVIEW_LINES = 3

@Composable
private fun actionTypeLabel(type: String) = strings.actionType(type)

@Composable
private fun proficiencyKind(kind: String) =
    when (kind) {
        "armor" -> stringResource(R.string.prof_armor)
        "weapon" -> stringResource(R.string.prof_weapon)
        "tool" -> stringResource(R.string.prof_tool)
        "language" -> stringResource(R.string.prof_language)
        else -> kind.replaceFirstChar { it.uppercase() }
    }

@Composable
@ReadOnlyComposable
private fun movementOrSense(key: String) = strings.movementOrSense(key)

// ---------------------------------------------------------------- Spells

@Composable
internal fun ManageSpellsDialog(
    state: SheetUiState,
    vm: SheetViewModel,
    onClose: () -> Unit,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    val available = state.availableSpellRows(strings)
    var picked by remember { mutableStateOf(c.state.preparedSpells.toSet()) }
    var query by remember { mutableStateOf("") }
    val counts = state.spellCounts(picked)
    FullScreenDialog(
        title = stringResource(R.string.manage_spells),
        onClose = onClose,
        actions = {
            BigButton(stringResource(R.string.cancel), onClose, outlined = true)
            PrimaryButton(stringResource(R.string.save), { vm.setPrepared(picked.toList()); onClose() })
        },
    ) {
        Text(counts.label(strings), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search)) }, singleLine = true)
        available.filter { it.name.contains(query, ignoreCase = true) }.forEach { sp ->
            key(sp.id) {
                val canPick = state.canPickSpell(picked, sp.id)
                OptionRow(
                    name = sp.name,
                    selected = sp.id in picked,
                    radio = false,
                    enabled = canPick,
                    detail = rememberOptionDetail(sp.id, state.index),
                    note = strings.spellLevel(sp.level) + if (canPick) "" else " · " + stringResource(R.string.limit_reached),
                    onClick = { picked = if (sp.id in picked) picked - sp.id else picked + sp.id },
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Features

@Composable
fun FeaturesTab(state: SheetUiState) {
    val s = state.sheet ?: return
    Section(stringResource(R.string.proficiencies_senses)) {
        s.proficiencies.filterKeys { it != "save" && it != "skill" }.forEach { (kind, ids) ->
            Text("${proficiencyKind(kind)}: ${ids.map { termName(it, state.index) }.joinToString()}", style = MaterialTheme.typography.bodyMedium)
        }
        if (s.senses.isNotEmpty()) Text(stringResource(R.string.senses_line, s.senses.entries.map { "${movementOrSense(it.key)} ${strings.feet(it.value)}" }.joinToString()))
        if (s.resistances.isNotEmpty()) Text(stringResource(R.string.resistances_line, s.resistances.map { termName(it) }.joinToString()))
        Text(stringResource(R.string.speed_line, s.speeds.entries.map { "${movementOrSense(it.key)} ${strings.feet(it.value)}" }.joinToString()))
    }
    Section(stringResource(R.string.tab_features)) {
        s.features.filter { !it.hidden }.sortedWith(compareBy({ it.level ?: 0 }, { it.name })).forEach { f ->
            var open by remember(f.id) { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().padding(vertical = 3.dp).clickable(onClickLabel = stringResource(if (open) R.string.collapse else R.string.expand)) { open = !open }) {
                Column(Modifier.padding(12.dp)) {
                    Text(f.level?.let { strings.featureAtLevel(f.name, it) } ?: f.name, style = MaterialTheme.typography.titleSmall)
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
    Text(stringResource(R.string.armor_class_value, s.armorClass), style = MaterialTheme.typography.titleMedium)
    if (s.unresolvedInventory.isNotEmpty()) {
        Text(stringResource(R.string.ac_inaccurate), color = MaterialTheme.colorScheme.error)
    }
    var moreCoins by rememberSaveable { mutableStateOf(false) }
    Section(stringResource(R.string.coins)) {
        val shown = if (moreCoins) CoinUnit.entries.reversed() else listOf(CoinUnit.GP, CoinUnit.SP, CoinUnit.CP)
        shown.forEach { unit -> CoinRow(unit, c.state.currency.amount(unit)) { vm.adjustCurrency(unit, it) } }
        TextButton({ moreCoins = !moreCoins }) { Text(stringResource(if (moreCoins) R.string.hide_rare_coins else R.string.show_rare_coins)) }
    }
    Section(stringResource(R.string.items)) {
        if (c.state.inventory.isEmpty()) Text(stringResource(R.string.nothing_carried))
        val rows = state.inventoryRows(strings)
        val reorder = rememberReorderState(rows.map { it.position }, vm::reorderInventory)
        if (c.state.inventory.any { it.sortIndex != null }) {
            TextButton(vm::sortInventoryByName) { Text(stringResource(R.string.sort_by_name)) }
        }
        listOf(true, false).forEach { equippedGroup ->
            val group = reorder.ordered(rows.filter { it.equipped == equippedGroup }.map { it.position })
            group.forEach { i ->
                val e = c.state.inventory.getOrNull(i) ?: return@forEach
                key(i) {
                    val def = e.id?.let { state.index[it] as? ItemDef }
                    val itemName = def?.name ?: e.name ?: strings.item
                    Card(Modifier.fillMaxWidth().reorderableItem(reorder, i, 3.dp, CardDefaults.shape).dragToReorder(reorder, i, group)) {
                        FlowRow(
                            Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.fillMaxWidth().reorderActions(reorder, i, group)) {
                                Text(itemName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOfNotNull(
                                        def?.category?.let { strings.itemCategory(it) },
                                        def?.armor?.let { strings.armorClassShort(it.baseAc) },
                                        def?.weapon?.damage?.let { strings.dice(it.dice) },
                                        customItemSummary(e.grants, strings).takeIf { it.isNotEmpty() },
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            BigButton("−", { vm.setQuantity(i, e.qty - 1) }, enabled = e.qty > 1, description = stringResource(R.string.decrease_quantity))
                            Text("×${e.qty}", Modifier.padding(horizontal = 6.dp))
                            BigButton("+", { vm.setQuantity(i, e.qty + 1) }, description = stringResource(R.string.increase_quantity))
                            val equippedLabel = stringResource(R.string.equipped_x, itemName)
                            val removeLabel = stringResource(R.string.remove_x, itemName)
                            Switch(e.equipped, { vm.toggleEquipped(i) }, Modifier.padding(start = 8.dp).semantics { contentDescription = equippedLabel })
                            TextButton({ vm.removeItem(i) }, Modifier.semantics { contentDescription = removeLabel }) { Text("✕") }
                        }
                    }
                }
            }
        }
        BigButton(stringResource(R.string.add_item), { adding = true }, Modifier.padding(top = 8.dp))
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
    FullScreenDialog(
        title = stringResource(R.string.add_item),
        onClose = onClose,
        actions = {
            BigButton(stringResource(R.string.cancel), onClose, outlined = true)
            PrimaryButton(stringResource(R.string.custom_item_more), { custom = true })
        },
    ) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.search_or_custom)) }, singleLine = true)
        items.filter { it.name.contains(query, ignoreCase = true) }.take(40).forEach { item ->
            key(item.id) {
                ItemRow(item, state.index) { vm.addItem(item.id, item.name); onClose() }
            }
        }
    }
}

/** An item to add: tapping the row adds it, the info button shows what it is first. */
@Composable
private fun ItemRow(
    item: ItemDef,
    index: ContentIndex,
    onAdd: () -> Unit,
) {
    var reading by rememberSaveable { mutableStateOf(false) }
    val detail = rememberOptionDetail(item.id, index)
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionText(
                item.name,
                strings.itemCategory(item.category),
                detail,
                modifier = Modifier.weight(1f).heightIn(min = TouchTarget).clickable(onClickLabel = stringResource(R.string.add), onClick = onAdd).padding(12.dp),
            )
            if (detail != null) ReadButton(item.name) { reading = true }
        }
    }
    if (reading && detail != null) {
        OptionDetailSheet(detail, actionLabel = stringResource(R.string.add), onAction = onAdd, onClose = { reading = false })
    }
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
        title = { Text(stringResource(R.string.custom_item)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.name)) }, singleLine = true)
                var group: CustomEffectGroup? = null
                CustomEffect.entries.forEach { effect ->
                    if (effect.group != group) {
                        group = effect.group
                        Text(strings.customEffectGroup(effect.group), Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                    }
                    val value = effects[effect.key] ?: 0
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(effect.label(strings), Modifier.weight(1f))
                        BigButton("−", { effects = effects + (effect.key to (value - 1).coerceAtLeast(CustomEffect.MIN)) }, description = stringResource(R.string.decrease_x, effect.label(strings)))
                        Text(
                            if (value > 0) "+$value" else "$value",
                            Modifier.widthIn(min = 44.dp).padding(horizontal = 4.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        BigButton("+", { effects = effects + (effect.key to (value + 1).coerceAtMost(CustomEffect.MAX)) }, description = stringResource(R.string.increase_x, effect.label(strings)))
                    }
                }
            }
        },
        confirmButton = { TextButton({ onAdd(name, effects) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.cancel)) } },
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
    // In the wide layout another character can replace this one in place: its fields must not inherit the typed text.
    key(vm) {
        DebouncedField(stringResource(R.string.tab_notes), profile.notes.orEmpty(), vm::setNotes)
        DebouncedField(stringResource(R.string.backstory), profile.backstory.orEmpty(), vm::setBackstory)
    }
}

/**
 * Text is kept locally while typing and saved shortly after the last keystroke, or at once when the field goes away (tab
 * change, Back) or the app goes to the background, so the last words are never lost.
 */
@Composable
private fun DebouncedField(
    label: String,
    stored: String,
    onSave: (String) -> Unit,
) {
    // Null until the user types: until then the field follows the stored text, which may still be on its way.
    var typed by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf<String?>(null) }
    val save by rememberUpdatedState(onSave)

    fun flush() {
        val text = typed ?: return
        if (text == saved) return
        saved = text
        save(text)
    }
    LaunchedEffect(typed) {
        delay(SAVE_DELAY_MS)
        flush()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { flush() }
    DisposableEffect(Unit) { onDispose { flush() } }
    OutlinedTextField(typed ?: stored, { typed = it }, Modifier.fillMaxWidth().padding(bottom = 12.dp), label = { Text(label) }, minLines = 5)
}

private const val SAVE_DELAY_MS = 600L

@Composable
private fun CoinRow(
    unit: CoinUnit,
    amount: Int,
    onAdjust: (Int) -> Unit,
) {
    val name = strings.coin(unit)
    val spoken = stringResource(R.string.coin_amount_spoken, amount, name)
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            "$amount ${strings.coinAbbr(unit.name.lowercase())}",
            Modifier.widthIn(min = 96.dp).semantics { contentDescription = spoken },
            style = MaterialTheme.typography.titleMedium,
        )
        BigButton("−10", { onAdjust(-10) }, enabled = amount > 0, description = stringResource(R.string.coin_remove, 10, name))
        BigButton("−1", { onAdjust(-1) }, enabled = amount > 0, description = stringResource(R.string.coin_remove, 1, name))
        BigButton("+1", { onAdjust(1) }, description = stringResource(R.string.coin_add, 1, name))
        BigButton("+10", { onAdjust(10) }, description = stringResource(R.string.coin_add, 10, name))
    }
}
