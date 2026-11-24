package com.herosheet.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.ClassDef
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel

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
    val classLine =
        c.build.classes.joinToString(" / ") { "${state.index.find<ClassDef>(it.classId)?.name ?: prettyId(it.classId)} ${it.level}" }
    Text(classLine, style = MaterialTheme.typography.titleLarge)
    Text("${state.nameOf(c.build.speciesId)} · ${state.nameOf(c.build.backgroundId)}", style = MaterialTheme.typography.bodyMedium)

    // FlowRow: at large font sizes the cards wrap onto a second line instead of breaking words.
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatCard("AC", "${s.armorClass}", spoken = "Armor Class ${s.armorClass}")
        StatCard("Initiative", signed(s.initiative))
        StatCard("Speed", "${s.speeds["walk"] ?: 0}", spoken = "Speed ${s.speeds["walk"] ?: 0} feet")
        StatCard("Prof.", signed(s.proficiencyBonus), spoken = "Proficiency bonus ${signed(s.proficiencyBonus)}")
    }

    HpCard(state, vm)

    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BigButton("Short Rest", vm::startShortRest)
        BigButton("Long Rest", onLongRest)
        BigButton("Level Up", onLevelUp)
    }

    Section("Ability scores") {
        Ability.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ab ->
                    StatCard(
                        ab.name,
                        "${signed(s.abilityMods.getValue(ab))}",
                        Modifier.weight(1f).semantics { contentDescription = "${ab.name} ${s.abilityScores.getValue(ab)}, modifier ${s.abilityMods.getValue(ab)}" },
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ab -> Text("${s.abilityScores.getValue(ab)}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium) }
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
        s.skills.values.sortedBy { it.id }.forEach { sk ->
            ProfRow("${prettyId(sk.id)} (${sk.ability.name})", sk.bonus, sk.proficient, sk.expertise)
        }
    }

    Section("Conditions") {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CONDITIONS.forEach { cond ->
                FilterChip(selected = cond in c.state.conditions, onClick = { vm.toggleCondition(cond) }, label = { Text(cond) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            Text("Exhaustion ${c.state.exhaustion}", Modifier.weight(1f))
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
        OutlinedTextField(
            amount,
            { amount = it.filter(Char::isDigit).take(4) },
            Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
