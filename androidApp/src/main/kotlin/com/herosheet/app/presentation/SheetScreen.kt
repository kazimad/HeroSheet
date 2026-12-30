package com.herosheet.app.presentation

import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ScrollState
import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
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
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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

private val TABS = listOf(R.string.tab_main, R.string.tab_actions, R.string.tab_spells, R.string.tab_features, R.string.tab_inventory, R.string.tab_notes)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetScreen(
    characterId: String,
    /** Null when the sheet is a pane next to the character list (wide layout): no Back button. */
    onBack: (() -> Unit)?,
    viewModel: SheetViewModel = graphViewModel("sheet:$characterId") { sheetViewModelFactory.create(characterId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showChoices by remember { mutableStateOf(false) }
    var showLevelUp by remember { mutableStateOf(false) }
    var showLongRest by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    // The combat strip collapses to one line once the Main content under it is scrolled (StripCollapse). In the compact
    // layout it is also collapsed on the other tabs; tapping it there opens it until the next scroll down or tab change.
    var stripOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tab) { stripOpened = false }
    val closeOpenedStrip =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < 0 && source == NestedScrollSource.UserInput) stripOpened = false
                    return Offset.Zero
                }
            }
        }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    // The view model is kept per character for the whole activity; reload so a stale or deleted copy is never shown.
    LaunchedEffect(characterId) { viewModel.reload() }
    val strings = strings
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it.resolve(strings))
            viewModel.clearMessage()
        }
    }
    val sheet = state.sheet
    val character = state.character
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(character?.name ?: stringResource(R.string.character)) },
                navigationIcon = { onBack?.let { BackIconButton(it) } },
                actions = {
                    val pending = sheet?.pendingChoices?.size ?: 0
                    if (pending > 0) TextButton({ showChoices = true }) { Text(stringResource(R.string.needs_decision_count, pending), color = MaterialTheme.colorScheme.error) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.notFound -> Text(stringResource(R.string.character_gone), Modifier.padding(16.dp))
                sheet == null || character == null -> Text(stringResource(R.string.loading), Modifier.padding(16.dp))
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
                            val mainScroll = rememberScrollState()
                            val mainStrip = rememberStripCollapse(mainScroll)
                            TwoPane(
                                first = {
                                    Column(Modifier.fillMaxSize()) {
                                        CombatStrip(state, viewModel, expanded = !mainStrip.collapsed, onExpand = { scope.launch { mainStrip.open() } })
                                        Column(Modifier.weight(1f).nestedScroll(mainStrip.connection).verticalScroll(mainScroll).padding(16.dp)) { tabContent(0) }
                                    }
                                },
                                second = {
                                    Column(Modifier.fillMaxSize()) {
                                        ScrollableTabRow(selectedTabIndex = right - 1, edgePadding = 8.dp) {
                                            TABS.drop(1).forEachIndexed { i, t ->
                                                Tab(selected = right == i + 1, onClick = { tab = i + 1 }, text = { Text(stringResource(t)) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        ScrollingTab(rememberScrollState(), Modifier.weight(1f)) { tabContent(right) }
                                    }
                                },
                                firstFraction = 0.45f,
                            )
                        } else {
                            // Each tab starts at the top with its own scroll position.
                            val contentScroll = key(tab) { rememberScrollState() }
                            val strip = key(tab) { rememberStripCollapse(contentScroll) }
                            Column(Modifier.fillMaxSize()) {
                                CombatStrip(
                                    state,
                                    viewModel,
                                    expanded = if (tab == 0) !strip.collapsed else stripOpened,
                                    onExpand = { if (tab == 0) scope.launch { strip.open() } else stripOpened = true },
                                )
                                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                                    TABS.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(t)) }, unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant) }
                                }
                                val nested = if (tab == 0) strip.connection else closeOpenedStrip
                                ScrollingTab(contentScroll, Modifier.weight(1f).nestedScroll(nested)) { tabContent(tab) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChoices && sheet != null) {
        // A decision stays on screen after it is made, so the pick can be checked and changed before closing.
        var answered by remember { mutableStateOf(emptySet<String>()) }
        val keys = answered + sheet.pendingChoices.map { it.key }
        LaunchedEffect(keys) { answered = keys }
        FullScreenDialog(
            title = stringResource(R.string.choices),
            onClose = { showChoices = false },
            actions = { PrimaryButton(stringResource(R.string.done), { showChoices = false }) },
        ) {
            sheet.choices.filter { it.key in keys }.forEach { info ->
                ChoicePicker(info, state.index) { viewModel.setChoice(info.key, it) }
            }
            if (sheet.pendingChoices.isEmpty()) Text(stringResource(R.string.all_decisions_made))
        }
    }
    if (showLevelUp) LevelUpDialog(state, viewModel) { showLevelUp = false }
    state.shortRest?.let { ShortRestDialog(state, viewModel) }
    if (showLongRest) {
        AlertDialog(
            onDismissRequest = { showLongRest = false },
            title = { Text(stringResource(R.string.long_rest)) },
            text = { Text(stringResource(R.string.long_rest_text)) },
            confirmButton = { TextButton({ viewModel.takeLongRest(); showLongRest = false }) { Text(stringResource(R.string.take_long_rest)) } },
            dismissButton = { TextButton({ showLongRest = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** A tab's scrolling column; lists inside it can scroll it while an item is dragged. */
@Composable
private fun ScrollingTab(
    scroll: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val viewport = remember(scroll) { DragViewport(scroll) }
    CompositionLocalProvider(LocalDragViewport provides viewport) {
        Column(modifier.onGloballyPositioned { viewport.bounds = it.boundsInWindow() }.verticalScroll(scroll).padding(16.dp)) { content() }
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
    FullScreenDialog(
        title = stringResource(R.string.level_up_title, total + 1),
        onClose = onClose,
        actions = {
            BigButton(stringResource(R.string.cancel), onClose, outlined = true)
            PrimaryButton(
                stringResource(R.string.level_up),
                {
                    vm.levelUp(selected!!.id, if (useRoll) roll else null)
                    onClose()
                },
                enabled = selected != null && total < 20 && (!useRoll || roll != null),
            )
        },
    ) {
        if (total >= 20) Text(stringResource(R.string.already_level_20))
        classes.forEach { c ->
            OptionRow(
                name = c.name,
                selected = selected?.id == c.id,
                onClick = { selected = c; roll = null },
                detail = rememberOptionDetail(c.id, state.index),
                note = if (c.id in current) stringResource(R.string.level_next, state.character?.build?.classes?.first { it.classId == c.id }?.level ?: 0) else stringResource(R.string.new_class_multiclass),
                actionLabel = stringResource(R.string.pick_option),
            )
        }
        selected?.let { cls ->
            Section(stringResource(R.string.hit_points)) {
                SelectRow(stringResource(R.string.hp_average, cls.hitDie / 2 + 1), !useRoll, { useRoll = false })
                SelectRow(stringResource(R.string.roll_die, cls.hitDie) + (roll?.let { " — " + stringResource(R.string.rolled_value, it) } ?: ""), useRoll, { useRoll = true })
                if (useRoll) BigButton(stringResource(R.string.roll_die, cls.hitDie), { roll = vm.rollDie(cls.hitDie) })
            }
            Text(stringResource(R.string.level_up_hint), style = MaterialTheme.typography.bodySmall)
        }
    }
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
        title = { Text(stringResource(R.string.short_rest)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.hp_of, state.character?.state?.hp?.current ?: 0, sheet.hpMax), style = MaterialTheme.typography.titleMedium)
                Section(stringResource(R.string.spend_hit_dice)) {
                    state.hitDiceLeft().toSortedMap().forEach { (die, left) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.hit_die_left, die, left))
                            BigButton(stringResource(R.string.roll_die, die), { vm.rollHitDie(die) }, enabled = left > 0)
                        }
                    }
                }
                draft.rolls.forEach { Text(stringResource(R.string.hit_die_roll_line, it.die, it.roll, signed(conMod), maxOf(0, it.roll + conMod))) }
                if (draft.rolls.isNotEmpty()) Text(stringResource(R.string.total_healed, healed), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.short_rest_hint), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(vm::finishShortRest) { Text(stringResource(R.string.finish_rest)) } },
        dismissButton = { TextButton(vm::cancelShortRest) { Text(stringResource(R.string.cancel)) } },
    )
}
