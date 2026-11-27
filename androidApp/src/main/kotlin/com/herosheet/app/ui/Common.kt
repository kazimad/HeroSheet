package com.herosheet.app.ui

import androidx.compose.foundation.layout.FlowRow
import com.herosheet.presentation.i18n.engineText
import com.herosheet.presentation.i18n.refName
import com.herosheet.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.herosheet.domain.engine.ChoiceInfo
import com.herosheet.domain.engine.ContentIndex
import org.koin.core.context.GlobalContext
import org.koin.core.parameter.parametersOf

/** Icon-only "back" button for toolbars. */
@Composable
fun BackIconButton(onClick: () -> Unit) {
    IconButton(onClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
}

/** Minimum touch target for table-side use (AGENT_PROMPT: large targets for counters). */
val TouchTarget = 48.dp

@Composable
inline fun <reified T : ViewModel> koinViewModelOf(key: String? = null, vararg params: Any): T =
    viewModel(
        key = key,
        factory =
            viewModelFactory {
                initializer { GlobalContext.get().get<T>(parameters = { parametersOf(*params) }) }
            },
    )

@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.size(4.dp))
        content()
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    /** Spoken text when the visible label is an abbreviation ("AC" -> "Armor Class 18"). */
    spoken: String = "$label $value",
) {
    Card(modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(min = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    outlined: Boolean = false,
    /** Spoken label when the visible text is a symbol ("+", "−") or ambiguous on its own. */
    description: String? = null,
) {
    val m = modifier.heightIn(min = TouchTarget).widthIn(min = TouchTarget).then(
        if (description != null) Modifier.semantics { contentDescription = description } else Modifier,
    )
    if (outlined) {
        OutlinedButton(onClick, m, enabled = enabled) { Text(text) }
    } else {
        // Neutral container: secondaryContainer is the "magic" colour in the Lantern theme, so generic buttons do not use it.
        FilledTonalButton(
            onClick,
            m,
            enabled = enabled,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
        ) { Text(text) }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = Button(onClick, modifier.heightIn(min = TouchTarget), enabled = enabled) { Text(text) }

@Composable
fun SelectRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    radio: Boolean = true,
    supporting: String? = null,
    enabled: Boolean = true,
) {
    val base = Modifier.fillMaxWidth().heightIn(min = TouchTarget)
    // selectable/toggleable expose the checked state to TalkBack, not just a role.
    val interactive =
        if (radio) base.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick) else base.toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
    Row(interactive, verticalAlignment = Alignment.CenterVertically) {
        if (radio) RadioButton(selected = selected, onClick = null, enabled = enabled) else Checkbox(checked = selected, onCheckedChange = null, enabled = enabled)
        Column(Modifier.padding(start = 12.dp)) {
            val dim = if (enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = dim)
            if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodySmall, color = dim)
        }
    }
}

private const val MAX_ABILITY_INCREASE = 2

/** Picker for one choice: radio for one pick, checkboxes for several, counters for repeatable (ability scores). */
@Composable
fun ChoicePicker(
    info: ChoiceInfo,
    index: ContentIndex,
    onChange: (List<String>) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(strings.engineText(info.prompt), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.choice_progress, info.picked.size, info.choose, strings.engineText(info.sourceName)), style = MaterialTheme.typography.bodySmall)
        if (info.repeatable) {
            info.options.forEach { option ->
                val count = info.picked.count { it == option.id }
                // The stepper moves under the name when both do not fit (long names, large fonts) instead of breaking the word.
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(strings.refName(option.id, option.name), Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BigButton("−", { onChange(info.picked.removeOne(option.id)) }, enabled = count > 0, description = stringResource(R.string.decrease_x, strings.refName(option.id, option.name)))
                        Text("+$count", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                        // Ability score increases: at most +2 to one score (2024 backgrounds: +2/+1 or +1/+1/+1; ASI feat: +2 or +1/+1).
                        val perOptionMax = if (info.kind == "ability_score") MAX_ABILITY_INCREASE else info.choose
                        BigButton(
                            "+",
                            { onChange(info.picked + option.id) },
                            enabled = info.picked.size < info.choose && count < perOptionMax,
                            description = stringResource(R.string.increase_x, strings.refName(option.id, option.name)),
                        )
                    }
                }
            }
        } else {
            // A second proficiency gives nothing: say so, and keep it out of reach while there is anything else to take.
            val enoughFree = info.options.count { it.id !in info.alreadyHas } >= info.choose
            info.options.forEach { option ->
                val selected = option.id in info.picked
                val takenFrom = info.alreadyHas[option.id]
                val open = selected || takenFrom == null || !enoughFree
                OptionRow(
                    name = strings.refName(option.id, option.name),
                    detail = rememberOptionDetail(option.id, index),
                    selected = selected,
                    radio = info.choose == 1,
                    // A full multiple choice: the others can't be added until one is removed.
                    enabled = open && (selected || info.choose == 1 || info.picked.size < info.choose),
                    note = takenFrom?.let { stringResource(R.string.already_proficient, strings.engineText(it)) },
                    onClick = {
                        onChange(
                            when {
                                selected -> info.picked - option.id
                                info.choose == 1 -> listOf(option.id)
                                info.picked.size < info.choose -> info.picked + option.id
                                else -> info.picked
                            },
                        )
                    },
                )
            }
        }
    }
}

private fun List<String>.removeOne(id: String): List<String> {
    val i = indexOf(id)
    return if (i < 0) this else filterIndexed { n, _ -> n != i }
}

fun signed(n: Int): String = if (n >= 0) "+$n" else "−${-n}"

fun prettyId(id: String): String = id.substringAfterLast('/').substringAfterLast(':').replace('-', ' ').replaceFirstChar { it.uppercase() }
