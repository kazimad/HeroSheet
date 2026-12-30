package com.herosheet.app.presentation

import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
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
import com.herosheet.domain.engine.StatPartKind
import com.herosheet.domain.engine.StatKeys
import com.herosheet.domain.engine.CharacterSheet
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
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
    var details by rememberSaveable { mutableStateOf<String?>(null) }
    val hasConditions = c.state.conditions.isNotEmpty() || c.state.exhaustion > 0

    Surface(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).animateContentSize(),
        shape = MaterialTheme.shapes.large,
        color = colors.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant),
    ) {
        if (!expanded) {
            val collapsedSpoken =
                stringResource(R.string.hp_ac_spoken, hp.current, s.hpMax, s.armorClass) +
                    if (hasConditions) stringResource(R.string.conditions_active_suffix) else ""
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = TouchTarget)
                    .clickable(onClickLabel = stringResource(R.string.show_combat_details), onClick = onExpand)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .clearAndSetSemantics { contentDescription = collapsedSpoken },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${hp.current}/${s.hpMax}", style = MaterialTheme.typography.titleMedium)
                HpBar(hp.current, s.hpMax, Modifier.weight(1f))
                Text(strings.armorClassShort(s.armorClass), style = MaterialTheme.typography.titleSmall)
                if (hasConditions) Box(Modifier.size(8.dp).background(colors.primary, CircleShape))
            }
            return@Surface
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val hpSpoken =
                stringResource(R.string.hit_points_of, hp.current, s.hpMax) +
                    if (hp.temp > 0) stringResource(R.string.temp_hp_suffix, hp.temp) else ""
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f).clearAndSetSemantics { contentDescription = hpSpoken },
                ) {
                    Text(stringResource(R.string.hit_points_heading), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${hp.current}", style = MaterialTheme.typography.headlineMedium)
                        Text("/ ${s.hpMax}", Modifier.align(Alignment.Bottom).padding(bottom = 4.dp), color = colors.onSurfaceVariant)
                        if (hp.temp > 0) {
                            Text(
                                stringResource(R.string.temp_hp_badge, hp.temp),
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
                StripButton(stringResource(R.string.hit), colors.errorContainer, colors.onErrorContainer, stringResource(R.string.take_damage)) { hpMode = HpChangeMode.Damage }
                StripButton(stringResource(R.string.heal), colors.tertiaryContainer, colors.onTertiaryContainer, stringResource(R.string.heal_or_temp)) { hpMode = HpChangeMode.Heal }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StripStat(stringResource(R.string.stat_ac), "${s.armorClass}", stringResource(R.string.armor_class_value, s.armorClass), Modifier.weight(1f)) { details = StatKeys.AC }
                StripStat(stringResource(R.string.stat_init), signed(s.initiative), stringResource(R.string.initiative_spoken, signed(s.initiative)), Modifier.weight(1f)) { details = StatKeys.INITIATIVE }
                val speed = s.speeds["walk"] ?: 0
                StripStat(stringResource(R.string.stat_speed), "$speed", stringResource(R.string.speed_spoken, speed), Modifier.weight(1f)) { details = StatKeys.SPEED }
                StripStat(stringResource(R.string.stat_prof), signed(s.proficiencyBonus), stringResource(R.string.proficiency_spoken, signed(s.proficiencyBonus)), Modifier.weight(1f)) {
                    details = StatKeys.PROFICIENCY
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                c.state.conditions.forEach { cond ->
                    ConditionChip(cond, active = true, onToggle = { vm.toggleCondition(cond) }, onDescribe = { described = cond })
                }
                if (c.state.exhaustion > 0) {
                    ConditionChip(stringResource(R.string.exhaustion_level, c.state.exhaustion), active = true, onToggle = { showConditions = true }, onDescribe = { described = "Exhaustion" })
                }
                AssistChip(onClick = { showConditions = true }, label = { Text(stringResource(if (hasConditions) R.string.conditions else R.string.add_condition)) })
                FilterChip(
                    selected = c.state.inspiration,
                    onClick = vm::toggleInspiration,
                    label = { Text(stringResource(R.string.heroic_inspiration)) },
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
    details?.let { key -> StatDetailsDialog(key, s, onClose = { details = null }) }
    if (showConditions) ConditionsDialog(state, vm, onDescribe = { described = it }, onClose = { showConditions = false })
    described?.let { name ->
        AlertDialog(
            onDismissRequest = { described = null },
            title = { Text(strings.condition(name)) },
            text = { Text(state.conditionDescription(name) ?: stringResource(R.string.no_description), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ described = null }) { Text(stringResource(R.string.close)) } },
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

/** Long press (or the TalkBack action "Show how it's calculated") opens the breakdown via [onDetails]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StripStat(
    label: String,
    value: String,
    spoken: String,
    modifier: Modifier = Modifier,
    onDetails: () -> Unit,
) {
    val showCalculation = stringResource(R.string.show_calculation)
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .combinedClickable(onClick = {}, onLongClickLabel = showCalculation, onLongClick = onDetails)
            .padding(vertical = 8.dp)
            .clearAndSetSemantics {
                contentDescription = spoken
                customActions = listOf(CustomAccessibilityAction(showCalculation) { onDetails(); true })
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

private val STAT_TITLES =
    mapOf(
        StatKeys.AC to R.string.armor_class,
        StatKeys.INITIATIVE to R.string.initiative,
        StatKeys.SPEED to R.string.speed,
        StatKeys.PROFICIENCY to R.string.proficiency_bonus,
    )

private val STAT_RULES =
    mapOf(
        StatKeys.AC to R.string.rule_ac,
        StatKeys.INITIATIVE to R.string.rule_initiative,
        StatKeys.SPEED to R.string.rule_speed,
        StatKeys.PROFICIENCY to R.string.rule_proficiency,
    )

/** How a strip number is built: each part on its own line, the total, plus modifiers the app does not apply on its own. */
@Composable
private fun StatDetailsDialog(
    key: String,
    s: CharacterSheet,
    onClose: () -> Unit,
) {
    val parts = s.breakdown[key].orEmpty()
    val total =
        when (key) {
            StatKeys.AC -> "${s.armorClass}"
            StatKeys.INITIATIVE -> signed(s.initiative)
            StatKeys.SPEED -> strings.feet(s.speeds["walk"] ?: 0)
            else -> signed(s.proficiencyBonus)
        }
    val target = if (key == StatKeys.PROFICIENCY) null else key
    val conditional = s.conditionalModifiers.filter { it.target == target }
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${stringResource(STAT_TITLES.getValue(key))} $total") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(STAT_RULES.getValue(key)), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                val overridden = parts.any { it.kind == StatPartKind.OVERRIDE }
                parts.forEach { p ->
                    val ignored = overridden && p.kind != StatPartKind.OVERRIDE
                    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.statPart(p), Modifier.weight(1f), color = if (ignored) cs.onSurfaceVariant else cs.onSurface)
                        val shown =
                            when {
                                p.kind == StatPartKind.OVERRIDE -> "= ${p.value}"
                                p.kind == StatPartKind.BASE && key != StatKeys.INITIATIVE -> "${p.value}"
                                else -> signed(p.value)
                            }
                        Text(shown, style = MaterialTheme.typography.titleSmall, color = if (ignored) cs.onSurfaceVariant else cs.onSurface)
                    }
                }
                if (overridden) Text(stringResource(R.string.override_note), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
                    Text(stringResource(R.string.total), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(total, style = MaterialTheme.typography.titleMedium)
                }
                if (key == StatKeys.SPEED) {
                    s.speeds.filterKeys { it != "walk" }.forEach { (mode, ft) ->
                        Column(Modifier.semantics(mergeDescendants = true) {}) {
                            Text(stringResource(R.string.other_speed, strings.movementOrSense(mode).replaceFirstChar { it.uppercase() }, ft), style = MaterialTheme.typography.bodyMedium)
                            s.breakdown[StatKeys.movement(mode)]?.forEach { p ->
                                Text(strings.statPart(p), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (key == StatKeys.AC && s.unresolvedInventory.isNotEmpty()) {
                    Text(stringResource(R.string.ac_inaccurate), color = cs.error, style = MaterialTheme.typography.bodySmall)
                }
                if (conditional.isNotEmpty()) {
                    Text(stringResource(R.string.not_applied_automatically), Modifier.padding(top = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                    conditional.forEach { m ->
                        Text("${signed(m.value)} ${m.condition.replace('_', ' ')}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.close)) } },
    )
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
        title = { Text(stringResource(R.string.conditions)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.conditions_hint), style = MaterialTheme.typography.bodySmall)
                FlowRow(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CONDITIONS.forEach { cond ->
                        ConditionChip(cond, cond in c.state.conditions, onToggle = { vm.toggleCondition(cond) }, onDescribe = { onDescribe(cond) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.exhaustion_level, c.state.exhaustion),
                        Modifier.weight(1f).semantics { heading() }.clickable(onClickLabel = stringResource(R.string.show_description)) { onDescribe("Exhaustion") },
                    )
                    BigButton("−", { vm.setExhaustion(c.state.exhaustion - 1) }, description = stringResource(R.string.lower_exhaustion))
                    BigButton("+", { vm.setExhaustion(c.state.exhaustion + 1) }, Modifier.padding(start = 8.dp), description = stringResource(R.string.raise_exhaustion))
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text(stringResource(R.string.done)) } },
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
    // Stored conditions are English names; anything already localized (exhaustion level) passes through unchanged.
    val shown = strings.condition(name)
    val toggleLabel = stringResource(if (active) R.string.remove_x else R.string.apply_x, shown)
    val describeLabel = stringResource(R.string.show_description)
    val stateLabel = stringResource(if (active) R.string.active else R.string.not_active)
    Box {
        FilterChip(
            selected = active,
            onClick = {},
            label = { Text(shown) },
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
                    onClickLabel = toggleLabel,
                    onLongClickLabel = describeLabel,
                    role = Role.Checkbox,
                    onLongClick = onDescribe,
                    onClick = onToggle,
                ).semantics {
                    contentDescription = shown
                    stateDescription = stateLabel
                    customActions = listOf(CustomAccessibilityAction(describeLabel) { onDescribe(); true })
                },
        )
    }
}
