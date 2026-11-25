package com.herosheet.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.herosheet.domain.model.Ability
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.classLine
import com.herosheet.presentation.sheet.conditionDescription
import com.herosheet.presentation.sheet.originLine
import com.herosheet.presentation.sheet.SheetViewModel

private val CARD_WIDTH = 88.dp

private val CONDITIONS =
    listOf(
        "Blinded", "Charmed", "Deafened", "Frightened", "Grappled", "Incapacitated", "Invisible", "Paralyzed",
        "Petrified", "Poisoned", "Prone", "Restrained", "Stunned", "Unconscious",
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainTab(
    state: SheetUiState,
    vm: SheetViewModel,
    onLevelUp: () -> Unit,
    onLongRest: () -> Unit,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    val classLine = classLine(c, state.index)
    var described by rememberSaveable { mutableStateOf<String?>(null) }
    described?.let { name ->
        AlertDialog(
            onDismissRequest = { described = null },
            title = { Text(name) },
            text = {
                Text(
                    state.conditionDescription(name) ?: "No description in the loaded content.",
                    Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = { TextButton({ described = null }) { Text("Close") } },
        )
    }
    Text(classLine, style = MaterialTheme.typography.titleLarge)
    Text(state.originLine(), style = MaterialTheme.typography.bodyMedium)

    // FlowRow: at large font sizes the cards wrap onto a second line instead of breaking words.
    // Equal-width cards, centred; when the font is large they wrap onto the next line, still centred.
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val card = Modifier.width(CARD_WIDTH)
        StatCard("AC", "${s.armorClass}", card, spoken = "Armor Class ${s.armorClass}")
        StatCard("Initiative", signed(s.initiative), card)
        StatCard("Speed", "${s.speeds["walk"] ?: 0}", card, spoken = "Speed ${s.speeds["walk"] ?: 0} feet")
        StatCard("Prof.", signed(s.proficiencyBonus), card, spoken = "Proficiency bonus ${signed(s.proficiencyBonus)}")
    }

    HpCard(state, vm)

    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BigButton("Short Rest", vm::startShortRest)
        BigButton("Long Rest", onLongRest)
        BigButton("Level Up", onLevelUp)
    }

    Section("Ability scores") {
        Ability.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                row.forEach { ab ->
                    StatCard(
                        ab.name,
                        "${signed(s.abilityMods.getValue(ab))}",
                        Modifier.width(CARD_WIDTH).semantics { contentDescription = "${ab.name} ${s.abilityScores.getValue(ab)}, modifier ${s.abilityMods.getValue(ab)}" },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                row.forEach { ab -> Text("${s.abilityScores.getValue(ab)}", Modifier.width(CARD_WIDTH), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium) }
            }
        }
    }

    Section("Saving throws") {
        Ability.entries.forEach { ab ->
            val prof = "ref:save/${ab.id}" in s.proficiencies["save"].orEmpty()
            ProfRow(ab.name, s.saves.getValue(ab), prof, false)
        }
    }

    Section("Skills") {
        // Grouped by ability in STR..CHA order, alphabetical inside a group; abilities without skills are skipped.
        val byAbility = s.skills.values.groupBy { it.ability }
        Ability.entries.forEach { ab ->
            val group = byAbility[ab].orEmpty().sortedBy { prettyId(it.id) }
            if (group.isNotEmpty()) {
                Text(
                    ab.name,
                    Modifier.padding(top = 8.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                )
                group.forEach { sk -> ProfRow(prettyId(sk.id), sk.bonus, sk.proficient, sk.expertise) }
            }
        }
    }

    Section("Conditions") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CONDITIONS.forEach { cond ->
                ConditionChip(cond, cond in c.state.conditions, onToggle = { vm.toggleCondition(cond) }, onDescribe = { described = cond })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text(
                "Exhaustion ${c.state.exhaustion}",
                Modifier.weight(1f).combinedClickable(
                    onClickLabel = null,
                    onLongClickLabel = "Show description",
                    onLongClick = { described = "Exhaustion" },
                    onClick = {},
                ),
            )
            BigButton("−", { vm.setExhaustion(c.state.exhaustion - 1) }, description = "Lower exhaustion")
            BigButton("+", { vm.setExhaustion(c.state.exhaustion + 1) }, Modifier.padding(start = 8.dp), description = "Raise exhaustion")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Heroic Inspiration", Modifier.weight(1f))
            Checkbox(c.state.inspiration, { vm.toggleInspiration() })
        }
    }
}

@Composable
private fun ProfRow(
    label: String,
    bonus: Int,
    proficient: Boolean,
    expertise: Boolean,
) {
    val status = if (expertise) "expertise" else if (proficient) "proficient" else "not proficient"
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp).clearAndSetSemantics { contentDescription = "$label ${signed(bonus)}, $status" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(if (expertise) "★" else if (proficient) "●" else "○", Modifier.padding(end = 8.dp))
        Text(label, Modifier.weight(1f))
        Text(signed(bonus), style = MaterialTheme.typography.titleSmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HpCard(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val c = state.character ?: return
    val s = state.sheet ?: return
    val hp = c.state.hp
    var amount by remember { mutableStateOf("") }
    Section("Hit Points") {
        Column(
            Modifier.fillMaxWidth().semantics { contentDescription = "Hit points ${hp.current} of ${s.hpMax}, temporary ${hp.temp}" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("${hp.current} / ${s.hpMax}", style = MaterialTheme.typography.headlineMedium)
            if (hp.temp > 0) Text("+${hp.temp} temp", style = MaterialTheme.typography.labelLarge)
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BigButton("−5", { vm.damage(5) }, description = "Take 5 damage")
            BigButton("−1", { vm.damage(1) }, description = "Take 1 damage")
            BigButton("+1", { vm.heal(1) }, description = "Heal 1")
            BigButton("+5", { vm.heal(5) }, description = "Heal 5")
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                amount,
                { amount = it.filter(Char::isDigit).take(3) },
                Modifier.width(96.dp),
                label = { Text("Amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            BigButton("Damage", { amount.toIntOrNull()?.let(vm::damage); amount = "" })
            BigButton("Heal", { amount.toIntOrNull()?.let(vm::heal); amount = "" })
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Temp HP ${hp.temp}", Modifier.weight(1f))
            BigButton("−", { vm.setTempHp(hp.temp - 1) }, description = "Decrease temporary hit points")
            BigButton("+", { vm.setTempHp(hp.temp + 1) }, Modifier.padding(start = 8.dp), description = "Increase temporary hit points")
        }
        if (hp.current == 0) {
            val ds = c.state.deathSaves
            Text("Death saves", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Successes", Modifier.weight(1f))
                (0 until 3).forEach { i ->
                    Checkbox(i < ds.success, { vm.setDeathSaves(if (it) i + 1 else i, ds.failure) }, Modifier.semantics { contentDescription = "Death save success ${i + 1}" })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Failures", Modifier.weight(1f))
                (0 until 3).forEach { i ->
                    Checkbox(i < ds.failure, { vm.setDeathSaves(ds.success, if (it) i + 1 else i) }, Modifier.semantics { contentDescription = "Death save failure ${i + 1}" })
                }
            }
        }
    }
}

/** Tap toggles the condition, long press shows its SRD description (TalkBack: "Show description" custom action). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConditionChip(
    name: String,
    active: Boolean,
    onToggle: () -> Unit,
    onDescribe: () -> Unit,
) {
    Box {
        FilterChip(selected = active, onClick = {}, label = { Text(name) }, modifier = Modifier.clearAndSetSemantics {})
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
