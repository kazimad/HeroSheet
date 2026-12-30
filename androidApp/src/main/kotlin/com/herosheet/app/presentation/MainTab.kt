package com.herosheet.app.presentation

import com.herosheet.presentation.i18n.refName
import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.herosheet.domain.engine.SkillBonus
import com.herosheet.domain.model.Ability
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel
import com.herosheet.presentation.sheet.classLine
import com.herosheet.presentation.sheet.originLine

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
    Text(classLine, style = MaterialTheme.typography.titleLarge)
    Text(state.originLine(strings), style = MaterialTheme.typography.bodyMedium)

    // HP, AC, initiative, speed, proficiency, conditions and inspiration live in the pinned CombatStrip.
    DeathSaves(state, vm)

    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BigButton(stringResource(R.string.short_rest), vm::startShortRest)
        BigButton(stringResource(R.string.long_rest), onLongRest)
        BigButton(stringResource(R.string.level_up), onLevelUp)
    }

    AbilityGrid(s.abilityScores, s.abilityMods, s.saves, s.proficiencies["save"].orEmpty())
    SkillColumns(s.skills.values.toList())
}

/** Six tiles, three per row: modifier big, score small, saving throw underneath (amber with a dot when proficient). */
@Composable
private fun AbilityGrid(
    scores: Map<Ability, Int>,
    mods: Map<Ability, Int>,
    saves: Map<Ability, Int>,
    saveProficiencies: Collection<String>,
) {
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.abilities_saves_heading), Modifier.padding(start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Ability.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ab ->
                    val prof = "ref:save/${ab.id}" in saveProficiencies
                    AbilityTile(ab, scores.getValue(ab), mods.getValue(ab), saves.getValue(ab), prof, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AbilityTile(
    ability: Ability,
    score: Int,
    mod: Int,
    save: Int,
    saveProficient: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val spoken =
        stringResource(
            if (saveProficient) R.string.ability_spoken_proficient else R.string.ability_spoken,
            strings.ability(ability),
            score,
            signed(mod),
            signed(save),
        )
    Column(
        modifier
            .background(cs.surfaceContainer, MaterialTheme.shapes.medium)
            .border(1.dp, cs.outlineVariant, MaterialTheme.shapes.medium)
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(strings.abilityAbbr(ability), style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Text(signed(mod), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.score_value, score), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            ProfDot(saveProficient)
            Text(stringResource(R.string.save_value, signed(save)), style = MaterialTheme.typography.labelLarge, color = if (saveProficient) cs.primary else cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfDot(
    proficient: Boolean,
    expertise: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(8.dp)
            .then(if (proficient || expertise) Modifier.background(cs.primary, CircleShape) else Modifier)
            .border(1.5.dp, if (proficient || expertise) cs.primary else cs.outline, CircleShape),
    ) {
        // Expertise: a second ring around the dot.
        if (expertise) Box(Modifier.size(8.dp).border(1.dp, cs.onPrimary, CircleShape))
    }
}

/**
 * Skills grouped by ability (STR..CHA, alphabetical inside a group, as in B-006), the groups split over two columns with
 * about the same number of rows each. One column when the screen is narrow or the font is large.
 */
@Composable
private fun SkillColumns(skills: List<SkillBonus>) {
    val strings = strings
    val groups =
        Ability.entries.mapNotNull { ab ->
            skills.filter { it.ability == ab }.sortedBy { strings.refName(it.id, prettyId(it.id)) }.takeIf { it.isNotEmpty() }?.let { ab to it }
        }
    Column(Modifier.padding(top = 16.dp)) {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.skills_heading), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.skills_legend), Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= TWO_COLUMN_MIN && LocalDensity.current.fontScale < TWO_COLUMN_MAX_FONT_SCALE
            if (!twoColumns) {
                Column { groups.forEach { (ab, list) -> SkillGroup(ab, list) } }
            } else {
                // Greedy split: fill the left column until it holds about half of the rows (headings count as rows).
                val rows = groups.map { it.second.size + 1 }
                val half = (rows.sum() + 1) / 2
                var split = 0
                var acc = 0
                while (split < groups.size && (split == 0 || acc + rows[split] <= half)) acc += rows[split++]
                val left = groups.take(split)
                val right = groups.drop(split)
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f)) { left.forEach { (ab, list) -> SkillGroup(ab, list) } }
                    Column(Modifier.weight(1f)) { right.forEach { (ab, list) -> SkillGroup(ab, list) } }
                }
            }
        }
    }
}

@Composable
private fun SkillGroup(
    ability: Ability,
    skills: List<SkillBonus>,
) {
    Text(
        strings.abilityAbbr(ability),
        Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    skills.forEach { sk -> SkillRow(termName(sk.id), sk.bonus, sk.proficient, sk.expertise) }
}

@Composable
private fun SkillRow(
    label: String,
    bonus: Int,
    proficient: Boolean,
    expertise: Boolean,
) {
    val status = stringResource(if (expertise) R.string.expertise else if (proficient) R.string.proficient else R.string.not_proficient)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = "$label ${signed(bonus)}, $status" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProfDot(proficient || expertise, expertise)
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(signed(bonus), style = MaterialTheme.typography.titleSmall)
    }
}

private val TWO_COLUMN_MIN = 320.dp
private const val TWO_COLUMN_MAX_FONT_SCALE = 1.5f

/** Shown only at 0 HP. */
@Composable
private fun DeathSaves(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val c = state.character ?: return
    if (c.state.hp.current != 0) return
    val ds = c.state.deathSaves
    Section(stringResource(R.string.death_saves)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.successes), Modifier.weight(1f))
            (0 until 3).forEach { i ->
                val label = stringResource(R.string.death_save_success, i + 1)
                Checkbox(i < ds.success, { vm.setDeathSaves(if (it) i + 1 else i, ds.failure) }, Modifier.semantics { contentDescription = label })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.failures), Modifier.weight(1f))
            (0 until 3).forEach { i ->
                val label = stringResource(R.string.death_save_failure, i + 1)
                Checkbox(i < ds.failure, { vm.setDeathSaves(ds.success, if (it) i + 1 else i) }, Modifier.semantics { contentDescription = label })
            }
        }
    }
}
