package com.herosheet.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.herosheet.presentation.sheet.HpChangeMode
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.sheet.conditionDescription

internal val CONDITIONS =
    listOf(
        "Blinded", "Charmed", "Deafened", "Frightened", "Grappled", "Incapacitated", "Invisible", "Paralyzed",
        "Petrified", "Poisoned", "Prone", "Restrained", "Stunned", "Unconscious",
    )

/**
 * Combat strip pinned above the sheet tabs (docs/design/lantern.md): what a player needs mid-fight, on every tab.
 * [expanded]: HP with Hit / Heal, AC, initiative, speed, proficiency, conditions and inspiration.
 * Collapsed: one line (HP, HP bar, AC, a dot when conditions are active); tapping it calls [onExpand].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CombatStrip(
    state: SheetUiState,
    vm: SheetViewModel,
    expanded: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    val hp = c.state.hp
    val colors = MaterialTheme.colorScheme
    var hpMode by rememberSaveable { mutableStateOf<HpChangeMode?>(null) }
    var showConditions by rememberSaveable { mutableStateOf(false) }
    var described by rememberSaveable { mutableStateOf<String?>(null) }
    val hasConditions = c.state.conditions.isNotEmpty() || c.state.exhaustion > 0

    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).animateContentSize(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
    ) {
        if (!expanded) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = TouchTarget)
                    .clickable(onClickLabel = "Show combat details", onClick = onExpand)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clearAndSetSemantics {
                        contentDescription =
                            "Hit points ${hp.current} of ${s.hpMax}, Armor Class ${s.armorClass}" +
                            if (hasConditions) ", conditions active" else ""
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${hp.current}/${s.hpMax}", style = MaterialTheme.typography.titleMedium)
                HpBar(hp.current, s.hpMax, Modifier.weight(1f))
                Text("AC ${s.armorClass}", style = MaterialTheme.typography.titleSmall)
                if (hasConditions) Box(Modifier.size(8.dp).background(colors.primary, CircleShape))
            }
            return@Surface
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f).clearAndSetSemantics {
                        contentDescription = "Hit points ${hp.current} of ${s.hpMax}" + if (hp.temp > 0) ", ${hp.temp} temporary" else ""
                    },
                ) {
                    Text("HIT POINTS", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${hp.current}", style = MaterialTheme.typography.headlineMedium)
                        Text("/ ${s.hpMax}", Modifier.align(Alignment.Bottom).padding(bottom = 4.dp), color = colors.onSurfaceVariant)
                        if (hp.temp > 0) {
                            Text(
                                "+${hp.temp} temp",
                                Modifier
                                    .align(Alignment.CenterVertically)
                                    .background(colors.secondaryContainer, MaterialTheme.shapes.extraSmall)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                color = colors.onSecondaryContainer,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    HpBar(hp.current, s.hpMax, Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                StripButton("Hit", colors.errorContainer, colors.onErrorContainer, "Take damage") { hpMode = HpChangeMode.Damage }
                StripButton("Heal", colors.tertiaryContainer, colors.onTertiaryContainer, "Heal or add temporary hit points") { hpMode = HpChangeMode.Heal }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StripStat("AC", "${s.armorClass}", "Armor Class ${s.armorClass}", Modifier.weight(1f))
                StripStat("Init", signed(s.initiative), "Initiative ${signed(s.initiative)}", Modifier.weight(1f))
                val speed = s.speeds["walk"] ?: 0
                StripStat("Speed", "$speed", "Speed $speed feet", Modifier.weight(1f))
                StripStat("Prof", signed(s.proficiencyBonus), "Proficiency bonus ${signed(s.proficiencyBonus)}", Modifier.weight(1f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                c.state.conditions.forEach { cond ->
                    ConditionChip(cond, active = true, onToggle = { vm.toggleCondition(cond) }, onDescribe = { described = cond })
                }
                if (c.state.exhaustion > 0) {
                    ConditionChip("Exhaustion ${c.state.exhaustion}", active = true, onToggle = { showConditions = true }, onDescribe = { described = "Exhaustion" })
                }
                AssistChip(onClick = { showConditions = true }, label = { Text(if (hasConditions) "Conditions" else "+ Condition") })
                FilterChip(
                    selected = c.state.inspiration,
                    onClick = vm::toggleInspiration,
                    label = { Text("Heroic Inspiration") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.primaryContainer, selectedLabelColor = colors.onPrimaryContainer),
                )
            }
        }
    }

    hpMode?.let { mode ->
        HpKeypadSheet(
            initialMode = mode,
            hp = hp,
            hpMax = s.hpMax,
            onDamage = vm::damage,
            onHeal = vm::heal,
            onSetTemp = vm::setTempHp,
            onClose = { hpMode = null },
        )
    }
    if (showConditions) ConditionsDialog(state, vm, onDescribe = { described = it }, onClose = { showConditions = false })
    described?.let { name ->
        AlertDialog(
            onDismissRequest = { described = null },
            title = { Text(name) },
            text = { Text(state.conditionDescription(name) ?: "No description in the loaded content.", Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ described = null }) { Text("Close") } },
        )
    }
}

@Composable
internal fun HpBar(
    current: Int,
    max: Int,
    modifier: Modifier = Modifier,
) {
    val fraction = if (max > 0) (current.toFloat() / max).coerceIn(0f, 1f) else 0f
    val colors = MaterialTheme.colorScheme
    // Low HP switches to the damage colour so the state reads at a glance.
    val fill = if (fraction <= 0.25f) colors.error else colors.primary
    Box(modifier.height(6.dp).background(colors.surfaceContainerHighest, CircleShape)) {
        Box(Modifier.fillMaxWidth(fraction).height(6.dp).background(fill, CircleShape))
    }
}

@Composable
private fun StripButton(
    text: String,
    container: Color,
    content: Color,
    description: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick,
        Modifier.heightIn(min = 56.dp).widthIn(min = 64.dp).semantics { contentDescription = description },
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = container, contentColor = content),
    ) { Text(text) }
}

@Composable
private fun StripStat(
    label: String,
    value: String,
    spoken: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.small)
            .padding(vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionsDialog(
    state: SheetUiState,
    vm: SheetViewModel,
    onDescribe: (String) -> Unit,
    onClose: () -> Unit,
) {
    val c = state.character ?: return
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Conditions") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Tap to apply or remove, long press for the rules.", style = MaterialTheme.typography.bodySmall)
                FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CONDITIONS.forEach { cond ->
                        ConditionChip(cond, cond in c.state.conditions, onToggle = { vm.toggleCondition(cond) }, onDescribe = { onDescribe(cond) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Exhaustion ${c.state.exhaustion}",
                        Modifier.weight(1f).semantics { heading() }.clickable(onClickLabel = "Show description") { onDescribe("Exhaustion") },
                    )
                    BigButton("−", { vm.setExhaustion(c.state.exhaustion - 1) }, description = "Lower exhaustion")
                    BigButton("+", { vm.setExhaustion(c.state.exhaustion + 1) }, Modifier.padding(start = 8.dp), description = "Raise exhaustion")
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Done") } },
    )
}

/** Tap toggles the condition, long press shows its SRD description (TalkBack: "Show description" custom action). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ConditionChip(
    name: String,
    active: Boolean,
    onToggle: () -> Unit,
    onDescribe: () -> Unit,
) {
    Box {
        FilterChip(
            selected = active,
            onClick = {},
            label = { Text(name) },
            modifier = Modifier.clearAndSetSemantics {},
            colors =
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
        )
        Box(
            Modifier
                .matchParentSize()
                .combinedClickable(
                    onClickLabel = if (active) "Remove $name" else "Apply $name",
                    onLongClickLabel = "Show description",
                    role = Role.Checkbox,
                    onLongClick = onDescribe,
                    onClick = onToggle,
                ).semantics {
                    contentDescription = name
                    stateDescription = if (active) "Active" else "Not active"
                    customActions = listOf(CustomAccessibilityAction("Show description") { onDescribe(); true })
                },
        )
    }
}
