package com.herosheet.app.ui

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
    viewModel: BuilderViewModel = koinViewModelOf(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.createdId) {
        state.createdId?.let { id ->
            viewModel.consumeCreated()
            onCreated(id)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    val atFirst = state.step == BuilderStep.CLASS
    BackHandler { if (atFirst) onClose() else viewModel.back() }
    Scaffold(
        topBar = { TopAppBar(title = { Text("New character · ${state.step.title}") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BigButton(if (atFirst) "Cancel" else "Back", { if (atFirst) onClose() else viewModel.back() }, outlined = true)
                if (state.step == BuilderStep.DETAILS) {
                    PrimaryButton("Create", viewModel::finish, enabled = !state.saving)
                } else {
                    PrimaryButton("Next", viewModel::next)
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
                    BuilderStep.CLASS -> PickOne("Choose a class", state.classes, state.draft.classId, viewModel::selectClass)
                    BuilderStep.SPECIES -> PickOne("Choose a species", state.species, state.draft.speciesId, viewModel::selectSpecies)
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
                        PickOne("Choose a background", state.backgrounds, state.draft.backgroundId, viewModel::selectBackground) {
                            if (state.backgroundChoices.isNotEmpty()) {
                                Surface(
                                    Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp, bottom = 8.dp).bringIntoViewRequester(choicesView),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                                ) {
                                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        state.backgroundChoices.forEach { c -> ChoicePicker(c) { viewModel.setChoice(c.key, it) } }
                                    }
                                }
                            }
                        }
                    }
                    BuilderStep.ABILITIES -> AbilityStep(state, viewModel)
                    BuilderStep.CHOICES -> {
                        if (state.otherChoices.isEmpty()) Text("Nothing to choose here.")
                        state.otherChoices.forEach { c ->
                            Section(c.sourceName) { ChoicePicker(c) { viewModel.setChoice(c.key, it) } }
                        }
                    }
                    BuilderStep.EQUIPMENT -> {
                        if (state.equipment.isEmpty()) Text("No starting equipment choices.")
                        state.equipment.forEach { choice ->
                            Section("${choice.owner} equipment") {
                                choice.options.forEachIndexed { i, label ->
                                    SelectRow(label, choice.selected == i, { viewModel.setEquipment(choice.key, i) })
                                }
                            }
                        }
                    }
                    BuilderStep.DETAILS -> {
                        OutlinedTextField(state.draft.name, viewModel::setName, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
                        val profile = state.draft.profile
                        Section("Details (optional)") {
                            OutlinedTextField(profile.alignment.orEmpty(), { viewModel.setProfile(profile.copy(alignment = it)) }, Modifier.fillMaxWidth(), label = { Text("Alignment") }, singleLine = true)
                            OutlinedTextField(profile.personality.orEmpty(), { viewModel.setProfile(profile.copy(personality = it)) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Personality") })
                            OutlinedTextField(profile.backstory.orEmpty(), { viewModel.setProfile(profile.copy(backstory = it)) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Backstory") }, minLines = 3)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickOne(
    title: String,
    options: List<ChoiceOption>,
    selected: String?,
    onSelect: (String) -> Unit,
    /** Shown directly under the selected option (its follow-up decisions). */
    underSelected: @Composable () -> Unit = {},
) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (options.isEmpty()) Text("No content loaded yet.")
    options.forEach {
        SelectRow(it.name, it.id == selected, { onSelect(it.id) })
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
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(AbilityMethod.STANDARD_ARRAY to "Standard Array", AbilityMethod.POINT_BUY to "Point Buy", AbilityMethod.ROLLED to "Rolled").forEach { (m, label) ->
            BigButton(label, { vm.setMethod(m) }, Modifier.weight(1f), outlined = m != method)
        }
    }
    if (rolled) {
        val values = state.draft.rolledValues
        Text(
            if (values.isEmpty()) {
                "Roll 4d6 and drop the lowest die, six times. Then assign the results to your abilities."
            } else {
                "You rolled ${values.joinToString(", ")}. Assign each result to an ability. One roll per character."
            },
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (values.isEmpty()) {
            BigButton("Roll 4d6", { vm.rollScores() }, Modifier.padding(top = 8.dp))
            return
        }
    } else if (state.draft.scores.isEmpty()) {
        Text("Pick a method to set the scores.", Modifier.padding(top = 12.dp))
        return
    }
    state.pointBuyRemaining?.let { Text("Points left: $it", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium) }
    Ability.entries.forEach { ab ->
        val score = state.draft.scores[ab] ?: 10
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(ab.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            when (method) {
                AbilityMethod.STANDARD_ARRAY -> ValueDropdown(ab, score, AbilityScoreRules.STANDARD_ARRAY, state.draft.scores) { vm.setScore(ab, it) }
                AbilityMethod.ROLLED -> ValueDropdown(ab, score, state.draft.rolledValues.distinct(), state.draft.scores) { vm.setScore(ab, it) }
                AbilityMethod.POINT_BUY -> Stepper(ab.name, score, { vm.adjustPointBuy(ab, -1) }, { vm.adjustPointBuy(ab, 1) })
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
        BigButton("−", onMinus, description = "Decrease $label")
        Text("$value", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
        BigButton("+", onPlus, description = "Increase $label")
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
            description = "${ability.name} score $value, choose a value",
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
                                    "swap with ${it.name}",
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
