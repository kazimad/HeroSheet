package com.herosheet.app.presentation

import com.herosheet.presentation.i18n.engineText
import androidx.compose.foundation.layout.FlowRow
import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import com.herosheet.domain.engine.ChoiceInfo
import androidx.compose.material3.Surface
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.domain.engine.ChoiceOption
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.model.Ability
import com.herosheet.domain.model.AbilityMethod
import com.herosheet.domain.usecase.AbilityScoreRules
import com.herosheet.presentation.builder.BuilderStep
import com.herosheet.presentation.builder.BuilderUiState
import com.herosheet.presentation.builder.BuilderViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BuilderScreen(
    onClose: () -> Unit,
    onCreated: (String) -> Unit,
    viewModel: BuilderViewModel = graphViewModel { builderViewModel() },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.createdId) {
        state.createdId?.let { id ->
            viewModel.consumeCreated()
            onCreated(id)
        }
    }
    val strings = strings
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it.resolve(strings))
            viewModel.clearMessage()
        }
    }
    val atFirst = state.step == BuilderStep.CLASS
    BackHandler { if (atFirst) onClose() else viewModel.back() }
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.builder_title, state.step.title(strings))) }) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BigButton(stringResource(if (atFirst) R.string.cancel else R.string.back), { if (atFirst) onClose() else viewModel.back() }, outlined = true)
                if (state.step == BuilderStep.DETAILS) {
                    PrimaryButton(stringResource(R.string.create), viewModel::finish, enabled = !state.saving)
                } else {
                    PrimaryButton(stringResource(R.string.next), viewModel::next)
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LinearProgressIndicator(
                progress = { (state.step.ordinal + 1f) / BuilderStep.entries.size },
                modifier = Modifier.fillMaxWidth(),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
                when (state.step) {
                    BuilderStep.CLASS -> {
                        // Classes that pick a subclass at level 1: the choice sits under the class, before species and background.
                        val subclassView = remember { BringIntoViewRequester() }
                        val subclassKeys = state.classChoices.map { it.key }
                        LaunchedEffect(state.draft.classId, subclassKeys) {
                            if (subclassKeys.isNotEmpty()) subclassView.bringIntoView()
                        }
                        LaunchedEffect(state.message) {
                            if (state.message != null && state.classChoices.isNotEmpty()) subclassView.bringIntoView()
                        }
                        PickOne(stringResource(R.string.choose_class), state.classes, state.draft.classId, state.index, viewModel::selectClass) {
                            InlineChoices(state.classChoices, state.index, subclassView) { key, picked -> viewModel.setChoice(key, picked) }
                        }
                    }
                    BuilderStep.SPECIES -> PickOne(stringResource(R.string.choose_species), state.species, state.draft.speciesId, state.index, viewModel::selectSpecies)
                    BuilderStep.BACKGROUND -> {
                        // The background's own decisions (ability scores, tools) appear right under the selected row and
                        // scroll into view: with a long background list they used to sit at the very bottom, out of sight.
                        val choicesView = remember { BringIntoViewRequester() }
                        val pendingKeys = state.backgroundChoices.map { it.key }
                        LaunchedEffect(state.draft.backgroundId, pendingKeys) {
                            if (pendingKeys.isNotEmpty()) choicesView.bringIntoView()
                        }
                        LaunchedEffect(state.message) {
                            if (state.message != null && state.backgroundChoices.isNotEmpty()) choicesView.bringIntoView()
                        }
                        PickOne(stringResource(R.string.choose_background), state.backgrounds, state.draft.backgroundId, state.index, viewModel::selectBackground) {
                            InlineChoices(state.backgroundChoices, state.index, choicesView) { key, picked -> viewModel.setChoice(key, picked) }
                        }
                    }
                    BuilderStep.ABILITIES -> AbilityStep(state, viewModel)
                    BuilderStep.CHOICES -> {
                        if (state.otherChoices.isEmpty()) Text(stringResource(R.string.nothing_to_choose))
                        state.otherChoices.forEach { c ->
                            Section(strings.engineText(c.sourceName)) { ChoicePicker(c, state.index) { viewModel.setChoice(c.key, it) } }
                        }
                    }
                    BuilderStep.EQUIPMENT -> {
                        if (state.equipment.isEmpty()) Text(stringResource(R.string.no_equipment_choices))
                        state.equipment.forEach { choice ->
                            Section(stringResource(R.string.owner_equipment, choice.owner)) {
                                choice.options.forEachIndexed { i, label ->
                                    SelectRow(label.text(), choice.selected == i, { viewModel.setEquipment(choice.key, i) })
                                }
                            }
                        }
                    }
                    BuilderStep.DETAILS -> {
                        OutlinedTextField(state.draft.name, viewModel::setName, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.name)) }, singleLine = true)
                        val profile = state.draft.profile
                        Section(stringResource(R.string.details_optional)) {
                            OutlinedTextField(profile.alignment.orEmpty(), { viewModel.setProfile(profile.copy(alignment = it)) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.alignment)) }, singleLine = true)
                            OutlinedTextField(profile.personality.orEmpty(), { viewModel.setProfile(profile.copy(personality = it)) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(stringResource(R.string.personality)) })
                            OutlinedTextField(profile.backstory.orEmpty(), { viewModel.setProfile(profile.copy(backstory = it)) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(stringResource(R.string.backstory)) }, minLines = 3)
                        }
                    }
                }
            }
        }
    }
}

/** Follow-up decisions of the selected option, in a card right under it; [requester] scrolls the card into view. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InlineChoices(
    choices: List<ChoiceInfo>,
    index: ContentIndex,
    requester: BringIntoViewRequester,
    onChange: (String, List<String>) -> Unit,
) {
    if (choices.isEmpty()) return
    Surface(
        Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 8.dp).bringIntoViewRequester(requester),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            choices.forEach { c -> ChoicePicker(c, index) { onChange(c.key, it) } }
        }
    }
}

@Composable
private fun PickOne(
    title: String,
    options: List<ChoiceOption>,
    selected: String?,
    index: ContentIndex,
    onSelect: (String) -> Unit,
    /** Shown directly under the selected option (its follow-up decisions). */
    underSelected: @Composable () -> Unit = {},
) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (options.isEmpty()) Text(stringResource(R.string.no_content_loaded))
    options.forEach {
        OptionRow(it.name, it.id == selected, { onSelect(it.id) }, rememberOptionDetail(it.id, index), actionLabel = stringResource(R.string.pick_option))
        if (it.id == selected) underSelected()
    }
}

@Composable
private fun AbilityStep(
    state: BuilderUiState,
    vm: BuilderViewModel,
) {
    val method = state.draft.method
    val rolled = method == AbilityMethod.ROLLED
    // Buttons as wide as their labels, wrapping to a second line: equal thirds broke long (Russian) labels mid-word.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(AbilityMethod.STANDARD_ARRAY to R.string.method_standard_array, AbilityMethod.POINT_BUY to R.string.method_point_buy, AbilityMethod.ROLLED to R.string.method_rolled).forEach { (m, labelRes) ->
            val label = stringResource(labelRes)
            BigButton(label, { vm.setMethod(m) }, outlined = m != method)
        }
    }
    if (rolled) {
        val values = state.draft.rolledValues
        Text(
            if (values.isEmpty()) {
                stringResource(R.string.roll_hint)
            } else {
                stringResource(R.string.rolled_hint, values.joinToString(", "))
            },
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (values.isEmpty()) {
            BigButton(stringResource(R.string.roll_4d6), { vm.rollScores() }, Modifier.padding(top = 8.dp))
            return
        }
    } else if (state.draft.scores.isEmpty()) {
        Text(stringResource(R.string.pick_method), Modifier.padding(top = 12.dp))
        return
    }
    state.pointBuyRemaining?.let { Text(stringResource(R.string.points_left, it), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium) }
    Ability.entries.forEach { ab ->
        val score = state.draft.scores[ab] ?: 10
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(strings.ability(ab), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            when (method) {
                AbilityMethod.STANDARD_ARRAY -> ValueDropdown(ab, score, AbilityScoreRules.STANDARD_ARRAY, state.draft.scores) { vm.setScore(ab, it) }
                AbilityMethod.ROLLED -> ValueDropdown(ab, score, state.draft.rolledValues.distinct(), state.draft.scores) { vm.setScore(ab, it) }
                AbilityMethod.POINT_BUY -> Stepper(strings.ability(ab), score, { vm.adjustPointBuy(ab, -1) }, { vm.adjustPointBuy(ab, 1) })
                // Older hand-entered characters only; the builder no longer offers this method.
                AbilityMethod.MANUAL -> Text("$score", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BigButton("−", onMinus, description = stringResource(R.string.decrease_x, label))
        Text("$value", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
        BigButton("+", onPlus, description = stringResource(R.string.increase_x, label))
    }
}

/** Picks one of [values] for an ability; taking a value another ability holds swaps the two. */
@Composable
private fun ValueDropdown(
    ability: Ability,
    value: Int,
    values: List<Int>,
    scores: Map<Ability, Int>,
    onPick: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    // The menu is anchored to its button (inside the Box), so it opens under the value instead of over the labels.
    Box {
        BigButton(
            "$value ▾",
            { open = true },
            Modifier.width(ARRAY_BUTTON_WIDTH),
            description = stringResource(R.string.score_choose_value, strings.ability(ability), value),
        )
        DropdownMenu(open, { open = false }) {
            values.forEach { v ->
                val holder = scores.entries.firstOrNull { it.value == v && it.key != ability }?.key
                DropdownMenuItem(
                    text = {
                        Text(
                            "$v",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (v == value) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    leadingIcon = { Text(if (v == value) "✓" else " ", style = MaterialTheme.typography.titleMedium) },
                    // Picking a value another ability holds swaps the two: say which one.
                    trailingIcon =
                        holder?.let {
                            {
                                Text(
                                    stringResource(R.string.swap_with, strings.abilityAbbr(it)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    onClick = {
                        open = false
                        onPick(v)
                    },
                )
            }
        }
    }
}

private val ARRAY_BUTTON_WIDTH = 96.dp
