package com.herosheet.app.presentation

import com.herosheet.app.R
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.em
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.herosheet.domain.model.Hp
import com.herosheet.presentation.sheet.HpChangeMode
import com.herosheet.presentation.sheet.previewHpChange
import com.herosheet.presentation.sheet.tempHpAfter

private const val MAX_DIGITS = 3
private const val ARROW = "→"
private val KEY_HEIGHT = 56.dp

private val HpChangeMode.label
    @Composable get() =
        stringResource(
            when (this) {
                HpChangeMode.Damage -> R.string.hp_mode_damage
                HpChangeMode.Heal -> R.string.heal
                HpChangeMode.Temp -> R.string.hp_mode_temp
            },
        )

/** Container / content colours per mode: damage = error, healing = tertiary, temporary HP = secondary ("magic"). */
@Composable
private fun HpChangeMode.colors(): Pair<Color, Color> =
    MaterialTheme.colorScheme.let { cs ->
        when (this) {
            HpChangeMode.Damage -> cs.errorContainer to cs.onErrorContainer
            HpChangeMode.Heal -> cs.tertiaryContainer to cs.onTertiaryContainer
            HpChangeMode.Temp -> cs.secondaryContainer to cs.onSecondaryContainer
        }
    }

@Composable
private fun HpChangeMode.accent(): Color =
    MaterialTheme.colorScheme.let { cs ->
        when (this) {
            HpChangeMode.Damage -> cs.error
            HpChangeMode.Heal -> cs.tertiary
            HpChangeMode.Temp -> cs.secondary
        }
    }

/**
 * [text] with its arrows drawn as icons centred on the digits: the font's "→" glyph sits low, near the baseline. It stays
 * one text, so it still wraps at large font sizes and screen readers get the original characters.
 */
@Composable
private fun ArrowText(
    text: String,
    style: TextStyle,
    textAlign: TextAlign,
) {
    val annotated =
        buildAnnotatedString {
            text.split(ARROW).forEachIndexed { i, part ->
                if (i > 0) appendInlineContent(ARROW, ARROW)
                append(part)
            }
        }
    val arrow =
        InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, Modifier.fillMaxSize())
        }
    Text(annotated, style = style, textAlign = textAlign, inlineContent = mapOf(ARROW to arrow))
}

/**
 * HP keypad bottom sheet (docs/design/lantern.md): pick Damage / Heal / Temp HP, type the amount on large keys, see the
 * result before applying it. No system keyboard, so the sheet does not jump and the keys stay where the thumb is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HpKeypadSheet(
    initialMode: HpChangeMode,
    hp: Hp,
    hpMax: Int,
    onDamage: (Int) -> Unit,
    onHeal: (Int) -> Unit,
    onSetTemp: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var digits by rememberSaveable { mutableStateOf("") }
    val amount = digits.toIntOrNull() ?: 0
    val preview = previewHpChange(hp, hpMax, mode, amount)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun type(d: Char) {
        digits = (digits + d).trimStart('0').take(MAX_DIGITS)
    }

    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                HpChangeMode.entries.forEachIndexed { i, m ->
                    val (bg, fg) = m.colors()
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { mode = m },
                        shape = SegmentedButtonDefaults.itemShape(i, HpChangeMode.entries.size),
                        colors = SegmentedButtonDefaults.colors(activeContainerColor = bg, activeContentColor = fg),
                    ) { Text(m.label, maxLines = 1) }
                }
            }

            // Amount and the result side by side; they wrap under each other at large font sizes.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                val amountSpoken = stringResource(R.string.amount_spoken, mode.label, amount)
                Column(
                    Modifier.weight(1f).semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = amountSpoken
                    },
                ) {
                    Text(stringResource(R.string.amount_heading), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val sign = if (mode == HpChangeMode.Damage) "−" else "+"
                    Text(
                        if (digits.isEmpty()) "0" else "$sign$amount",
                        style = MaterialTheme.typography.displayMedium,
                        color = if (digits.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else mode.accent(),
                        maxLines = 1,
                    )
                }
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalAlignment = Alignment.End,
                ) {
                    if (preview.absorbedByTemp > 0) {
                        Text(stringResource(R.string.temp_absorbs, preview.absorbedByTemp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val result =
                        if (mode == HpChangeMode.Temp) {
                            stringResource(R.string.temp_change, hp.temp, preview.after.temp)
                        } else {
                            "${hp.current} → ${preview.after.current} / $hpMax"
                        }
                    ArrowText(result, MaterialTheme.typography.titleLarge, TextAlign.End)
                }
            }
            when {
                preview.instantDeath ->
                    Text(stringResource(R.string.instant_death), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                preview.dropsToZero ->
                    Text(stringResource(R.string.drops_to_zero), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                mode == HpChangeMode.Temp && hp.temp > 0 ->
                    Text(stringResource(R.string.temp_no_stack), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 5, 10).forEach { n ->
                    QuickKey("+$n", stringResource(R.string.add_n, n), Modifier.weight(1f)) { digits = "${minOf(999, amount + n)}" }
                }
                if (mode == HpChangeMode.Damage) {
                    // Resistance halves damage, rounded down.
                    QuickKey("½", stringResource(R.string.halve_amount), Modifier.weight(1f), enabled = amount > 1) {
                        digits = "${amount / 2}"
                    }
                }
            }

            listOf("123", "456", "789").forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { d -> DigitKey("$d", Modifier.weight(1f)) { type(d) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DigitKey("C", Modifier.weight(1f), description = stringResource(R.string.clear)) { digits = "" }
                DigitKey("0", Modifier.weight(1f)) { type('0') }
                DigitKey("⌫", Modifier.weight(1f), description = stringResource(R.string.delete_last_digit)) { digits = digits.dropLast(1) }
            }

            Button(
                onClick = {
                    when (mode) {
                        HpChangeMode.Damage -> onDamage(amount)
                        HpChangeMode.Heal -> onHeal(amount)
                        HpChangeMode.Temp -> onSetTemp(tempHpAfter(hp.temp, amount))
                    }
                    onClose()
                },
                enabled = amount > 0,
                modifier = Modifier.fillMaxWidth().heightIn(min = KEY_HEIGHT),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(containerColor = mode.accent(), contentColor = MaterialTheme.colorScheme.surface),
            ) {
                Text(
                    when (mode) {
                        HpChangeMode.Damage -> stringResource(R.string.apply_damage, amount)
                        HpChangeMode.Heal -> stringResource(R.string.heal_amount, amount)
                        HpChangeMode.Temp -> stringResource(R.string.set_temp_hp, amount)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun DigitKey(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick,
        modifier.heightIn(min = KEY_HEIGHT).then(if (description != null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier),
        shape = MaterialTheme.shapes.medium,
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) { Text(label, style = MaterialTheme.typography.headlineSmall) }
}

@Composable
private fun QuickKey(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = TouchTarget).semantics { contentDescription = description },
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
    ) { Text(label, maxLines = 1) }
}
