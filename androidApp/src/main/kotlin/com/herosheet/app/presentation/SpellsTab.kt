package com.herosheet.app.presentation

import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.herosheet.domain.model.SpellDef
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.sheet.castingLabel
import com.herosheet.presentation.sheet.effectLabel
import com.herosheet.presentation.sheet.label
import com.herosheet.presentation.sheet.rangeLabel
import com.herosheet.presentation.sheet.spellCounts
import com.herosheet.presentation.sheet.spellLevelHeading

/**
 * Spells tab (docs/design/lantern.md): casting numbers on top, slots as pips you tap to spend, spell cards that show
 * casting time, range and effect without opening them. Spell slots use the "magic" colour role (secondary).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpellsTab(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    var manage by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    if (s.spellcasting.isEmpty() && s.grantedSpells.isEmpty() && s.alwaysPrepared.isEmpty()) {
        Text(stringResource(R.string.no_spells))
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        s.spellcasting.forEach { sc ->
            if (s.spellcasting.size > 1) Text(state.nameOf(sc.classId), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CastTile(stringResource(R.string.save_dc), "${sc.spellDc}", stringResource(R.string.spell_save_dc_spoken, sc.spellDc), Modifier.weight(1f))
                CastTile(stringResource(R.string.attack), signed(sc.spellAttack), stringResource(R.string.spell_attack_spoken, signed(sc.spellAttack)), Modifier.weight(1f))
                CastTile(stringResource(R.string.ability), strings.abilityAbbr(sc.ability), stringResource(R.string.spellcasting_ability_spoken, strings.ability(sc.ability)), Modifier.weight(1f))
            }
        }

        if (s.spellSlots.isNotEmpty() || s.pactSlots != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.spell_slots_heading), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.tap_to_spend), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    s.spellSlots.forEachIndexed { i, total ->
                        val used = c.state.spellSlotsUsed.getOrElse(i) { 0 }.coerceIn(0, total)
                        SlotRow(level = i + 1, total = total, used = used, onSpend = { vm.setSlotSpent(i, spent = true) }, onRestore = { vm.setSlotSpent(i, spent = false) })
                    }
                    s.pactSlots?.let {
                        Text(stringResource(R.string.pact_slots, it.count, it.slotLevel), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        Text(state.spellCounts(c.state.preparedSpells.toSet()).label(strings), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.weight(1f), label = { Text(stringResource(R.string.filter_spells)) }, singleLine = true)
            OutlinedButton({ manage = true }, Modifier.heightIn(min = 56.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.manage)) }
        }

        val known = (c.state.preparedSpells + s.alwaysPrepared + s.grantedSpells).distinct()
        val spells = known.mapNotNull { state.index.find<SpellDef>(it) }.filter { it.name.contains(query, ignoreCase = true) }
        spells.groupBy { it.level }.toSortedMap().forEach { (level, list) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    spellLevelHeading(level, strings).uppercase(),
                    Modifier.padding(start = 4.dp, top = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                list.sortedBy { it.name }.forEach { sp -> SpellCard(sp, always = sp.id in s.alwaysPrepared) }
            }
        }
        if (spells.isEmpty()) Text(if (query.isBlank()) stringResource(R.string.no_spells_selected) else stringResource(R.string.no_spell_matches, query))
    }

    if (manage) ManageSpellsDialog(state, vm) { manage = false }
}

@Composable
private fun CastTile(
    label: String,
    value: String,
    spoken: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

/** Available slots first (filled), spent ones after (hollow). Tapping a filled pip spends one, a hollow pip restores one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlotRow(
    level: Int,
    total: Int,
    used: Int,
    onSpend: () -> Unit,
    onRestore: () -> Unit,
) {
    val left = total - used
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.slot_level, level), Modifier.widthIn(min = 64.dp), style = MaterialTheme.typography.bodyMedium)
        FlowRow(Modifier.weight(1f)) {
            (0 until total).forEach { k ->
                val available = k < left
                val slotSpoken = stringResource(if (available) R.string.slot_available else R.string.slot_spent, level, k + 1)
                Box(
                    Modifier
                        .size(TouchTarget)
                        .toggleable(value = available, role = Role.Checkbox, onValueChange = { if (available) onSpend() else onRestore() })
                        .semantics { contentDescription = slotSpoken },
                    contentAlignment = Alignment.Center,
                ) { Pip(available) }
            }
        }
        Text("$left/$total", style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun Pip(filled: Boolean) {
    val magic = MaterialTheme.colorScheme.secondary
    Box(
        Modifier
            .size(24.dp)
            .then(if (filled) Modifier.background(magic, MaterialTheme.shapes.small) else Modifier)
            .border(2.dp, if (filled) magic else MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
    )
}

/** Name, casting time and range tags, effect on the right; tap to read the full text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpellCard(
    spell: SpellDef,
    always: Boolean,
) {
    var open by rememberSaveable(spell.id) { mutableStateOf(false) }
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier
                .clickable(onClickLabel = stringResource(if (open) R.string.collapse else R.string.show_description)) { open = !open }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(spell.name, style = MaterialTheme.typography.titleMedium)
                    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOfNotNull(spell.castingLabel(strings), spell.rangeLabel(strings)).forEach { Tag(it) }
                        if (spell.concentration) Tag(strings.concentration, magic = true)
                        if (spell.ritual) Tag(strings.ritual)
                        if (always) Tag(stringResource(R.string.always_prepared))
                    }
                }
                spell.effectLabel(strings)?.let {
                    Text(it, Modifier.padding(start = 12.dp).widthIn(max = 140.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (open) {
                Text(
                    listOfNotNull(
                        strings.school(spell.school),
                        spell.duration?.let { d -> strings.duration(d.amount, d.unit, d.type) },
                        spell.castingTime?.condition,
                    ).joinToString(" · "),
                    Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                spell.description?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium) }
                spell.higherLevels?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun Tag(
    text: String,
    magic: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    Text(
        text,
        Modifier
            .background(if (magic) cs.secondaryContainer else cs.surfaceContainerHighest, MaterialTheme.shapes.extraSmall)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (magic) cs.onSecondaryContainer else cs.onSurface,
    )
}
