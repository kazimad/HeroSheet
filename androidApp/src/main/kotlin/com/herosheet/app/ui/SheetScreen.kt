package com.herosheet.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.herosheet.domain.model.ClassDef
import com.herosheet.presentation.sheet.SheetUiState
import com.herosheet.presentation.sheet.SheetViewModel

private const val STRIP_COLLAPSE_PX = 240

private val TABS = listOf("Main", "Actions", "Spells", "Features", "Inventory", "Notes")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetScreen(
    characterId: String,
    /** Null when the sheet is a pane next to the character list (wide layout): no Back button. */
    onBack: (() -> Unit)?,
    viewModel: SheetViewModel = koinViewModelOf(key = "sheet:$characterId", characterId),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showChoices by remember { mutableStateOf(false) }
    var showLevelUp by remember { mutableStateOf(false) }
    var showLongRest by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    // Compact layout: the combat strip is full on Main and collapses to one line on other tabs or once Main is scrolled
    // (hysteresis so the height change does not make it flicker). Tapping the collapsed strip opens it until the tab changes.
    val contentScroll = rememberScrollState()
    var scrolledDown by remember { mutableStateOf(false) }
    var stripOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(contentScroll) {
        snapshotFlow { contentScroll.value }.collect { v ->
            if (v > STRIP_COLLAPSE_PX) scrolledDown = true else if (v == 0) scrolledDown = false
        }
    }
    LaunchedEffect(tab) { stripOpened = false }
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    // The view model is kept per character for the whole activity; reload so a stale or deleted copy is never shown.
    LaunchedEffect(characterId) { viewModel.reload() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    val sheet = state.sheet
    val character = state.character
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(character?.name ?: "Character") },
                navigationIcon = { onBack?.let { BackIconButton(it) } },
                actions = {
                    val pending = sheet?.pendingChoices?.size ?: 0
                    if (pending > 0) TextButton({ showChoices = true }) { Text("Needs decision ($pending)", color = MaterialTheme.colorScheme.error) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.notFound -> Text("This character no longer exists.", Modifier.padding(16.dp))
                sheet == null || character == null -> Text("Loading…", Modifier.padding(16.dp))
                else -> {
                    val tabContent: @Composable (Int) -> Unit = { t ->
                        when (t) {
                            0 -> MainTab(state, viewModel, onLevelUp = { showLevelUp = true }, onLongRest = { showLongRest = true })
                            1 -> ActionsTab(state, viewModel)
                            2 -> SpellsTab(state, viewModel)
                            3 -> FeaturesTab(state)
                            4 -> InventoryTab(state, viewModel)
                            else -> NotesTab(state, viewModel)
                        }
                    }
                    BoxWithConstraints(Modifier.weight(1f)) {
                        if (maxWidth >= WIDE_LAYOUT_MIN) {
                            // Wide: Main (abilities, HP, AC) always visible on the left, the other tabs on the right,
                            // so HP and resources stay on screen while you look at spells or actions.
                            val right = if (tab == 0) 1 else tab
                            TwoPane(
                                first = {
                                    Column(Modifier.fillMaxSize()) {
                                        CombatStrip(state, viewModel, expanded = true, onExpand = {})
                                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) { tabContent(0) }
                                    }
                                },
                                second = {
                                    Column(Modifier.fillMaxSize()) {
                                        ScrollableTabRow(selectedTabIndex = right - 1, edgePadding = 8.dp) {
                                            TABS.drop(1).forEachIndexed { i, t ->
                                                Tab(selected = right == i + 1, onClick = { tab = i + 1 }, text = { Text(t) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) { tabContent(right) }
                                    }
                                },
                                firstFraction = 0.45f,
                            )
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                CombatStrip(state, viewModel, expanded = tab == 0 && !scrolledDown || stripOpened, onExpand = { stripOpened = true })
                                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                                    TABS.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                                Column(Modifier.weight(1f).verticalScroll(contentScroll).padding(16.dp)) { tabContent(tab) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChoices && sheet != null) {
        AlertDialog(
            onDismissRequest = { showChoices = false },
            title = { Text("Choices") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val keys = sheet.pendingChoices.map { it.key }.toSet()
                    sheet.choices.filter { it.key in keys }.forEach { info ->
                        ChoicePicker(info) { viewModel.setChoice(info.key, it) }
                    }
                    if (sheet.pendingChoices.isEmpty()) Text("All decisions are made.")
                }
            },
            confirmButton = { TextButton({ showChoices = false }) { Text("Done") } },
        )
    }
    if (showLevelUp) LevelUpDialog(state, viewModel) { showLevelUp = false }
    state.shortRest?.let { ShortRestDialog(state, viewModel) }
    if (showLongRest) {
        AlertDialog(
            onDismissRequest = { showLongRest = false },
            title = { Text("Long Rest") },
            text = { Text("Restores all HP, spell slots and resources, and regains up to half your Hit Dice.") },
            confirmButton = { TextButton({ viewModel.takeLongRest(); showLongRest = false }) { Text("Take Long Rest") } },
            dismissButton = { TextButton({ showLongRest = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun LevelUpDialog(
    state: SheetUiState,
    vm: SheetViewModel,
    onClose: () -> Unit,
) {
    val classes = remember(state.index) { vm.levelUpClasses() }
    val current = state.character?.build?.classes?.map { it.classId }.orEmpty()
    var selected by remember { mutableStateOf<ClassDef?>(classes.firstOrNull { it.id in current }) }
    var useRoll by remember { mutableStateOf(false) }
    var roll by remember { mutableStateOf<Int?>(null) }
    val total = state.character?.build?.classes?.sumOf { it.level } ?: 0
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Level Up · level ${total + 1}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (total >= 20) Text("Already at level 20.")
                classes.forEach { c ->
                    SelectRow(
                        text = c.name,
                        selected = selected?.id == c.id,
                        onClick = { selected = c; roll = null },
                        supporting = if (c.id in current) "Level ${state.character?.build?.classes?.first { it.classId == c.id }?.level} → next" else "New class (multiclass)",
                    )
                }
                selected?.let { cls ->
                    Section("Hit Points") {
                        SelectRow("Average (${cls.hitDie / 2 + 1})", !useRoll, { useRoll = false })
                        SelectRow("Roll d${cls.hitDie}${roll?.let { " — rolled $it" } ?: ""}", useRoll, { useRoll = true })
                        if (useRoll) BigButton("Roll d${cls.hitDie}", { roll = vm.rollDie(cls.hitDie) })
                    }
                    Text("Con modifier is added automatically. New choices will appear under \"Needs decision\".", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected != null && total < 20 && (!useRoll || roll != null),
                onClick = {
                    vm.levelUp(selected!!.id, if (useRoll) roll else null)
                    onClose()
                },
            ) { Text("Level Up") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}

@Composable
private fun ShortRestDialog(
    state: SheetUiState,
    vm: SheetViewModel,
) {
    val sheet = state.sheet ?: return
    val draft = state.shortRest ?: return
    val conMod = sheet.abilityMods.getValue(com.herosheet.domain.model.Ability.CON)
    val healed = draft.rolls.sumOf { maxOf(0, it.roll + conMod) }
    AlertDialog(
        onDismissRequest = vm::cancelShortRest,
        title = { Text("Short Rest") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("HP ${state.character?.state?.hp?.current}/${sheet.hpMax}", style = MaterialTheme.typography.titleMedium)
                Section("Spend Hit Dice") {
                    state.hitDiceLeft().toSortedMap().forEach { (die, left) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("d$die · $left left")
                            BigButton("Roll d$die", { vm.rollHitDie(die) }, enabled = left > 0)
                        }
                    }
                }
                draft.rolls.forEach { Text("d${it.die}: ${it.roll} ${signed(conMod)} = ${maxOf(0, it.roll + conMod)} HP") }
                if (draft.rolls.isNotEmpty()) Text("Total healed: $healed", style = MaterialTheme.typography.titleSmall)
                Text("Resources that recharge on a Short Rest are restored.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(vm::finishShortRest) { Text("Finish rest") } },
        dismissButton = { TextButton(vm::cancelShortRest) { Text("Cancel") } },
    )
}
