package com.herosheet.app.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.herosheet.app.R
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.presentation.compendium.CompendiumDetail
import com.herosheet.presentation.compendium.CompendiumDetails
import com.herosheet.presentation.compendium.preview

private const val PREVIEW_LINES = 2

/** Longest column of option cards or description text on wide screens. */
private val READING_WIDTH = 640.dp

/** What there is to read about the option [id], in the UI language; null for options without a description. */
@Composable
fun rememberOptionDetail(
    id: String,
    index: ContentIndex,
): CompendiumDetail? {
    val strings = strings
    return remember(id, index, strings) { CompendiumDetails.forOption(id, index, strings) }
}

/**
 * One option of a choice. With a [detail] it is a card showing the start of the description, and an info button that
 * opens all of it with a button to pick it; without one it is a plain row.
 */
@Composable
fun OptionRow(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    detail: CompendiumDetail?,
    radio: Boolean = true,
    note: String? = null,
    enabled: Boolean = true,
    /** Label of the button in the description sheet; by default "Choose" or "Remove choice". */
    actionLabel: String? = null,
) {
    if (detail == null) {
        SelectRow(name, selected, onClick, radio = radio, supporting = note, enabled = enabled)
        return
    }
    var reading by rememberSaveable(name) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.surfaceContainerHigh else colors.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val base = Modifier.weight(1f).heightIn(min = TouchTarget)
            val interactive =
                if (radio) {
                    base.selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
                } else {
                    base.toggleable(selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() })
                }
            Row(interactive.padding(start = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (radio) RadioButton(selected, onClick = null, enabled = enabled) else Checkbox(selected, onCheckedChange = null, enabled = enabled)
                OptionText(name, note, detail, enabled, Modifier.padding(start = 12.dp))
            }
            ReadButton(name) { reading = true }
        }
    }
    if (reading) {
        OptionDetailSheet(
            detail,
            actionLabel = actionLabel ?: stringResource(if (selected) R.string.unpick_option else R.string.pick_option),
            actionEnabled = enabled,
            onAction = onClick,
            onClose = { reading = false },
        )
    }
}

/** Name, optional note and the start of the description. */
@Composable
fun OptionText(
    name: String,
    note: String?,
    detail: CompendiumDetail?,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val strings = strings
    val alpha = if (enabled) 1f else 0.38f
    Column(modifier) {
        Text(name, style = MaterialTheme.typography.titleSmall, color = colors.onSurface.copy(alpha = alpha))
        if (note != null) Text(note, style = MaterialTheme.typography.labelMedium, color = colors.onSurface.copy(alpha = alpha))
        val preview = remember(detail, strings) { detail?.preview(strings).orEmpty() }
        if (preview.isNotEmpty()) {
            Text(preview, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = alpha), maxLines = PREVIEW_LINES, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun ReadButton(
    name: String,
    onClick: () -> Unit,
) {
    IconButton(onClick, Modifier.padding(end = 4.dp)) {
        Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.option_details, name), tint = MaterialTheme.colorScheme.primary)
    }
}

/** The whole description in a bottom sheet, with the action (pick, add) pinned under the text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionDetailSheet(
    detail: CompendiumDetail,
    actionLabel: String?,
    onAction: () -> Unit,
    onClose: () -> Unit,
    actionEnabled: Boolean = true,
) {
    val language = captureAppLanguage()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        language {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
                Text(detail.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                if (detail.subtitle.isNotBlank()) Text(detail.subtitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 12.dp)) {
                    DetailContent(detail)
                }
                // Buttons wrap instead of clipping their labels at large font sizes.
                FlowRow(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    BigButton(stringResource(R.string.close), onClose, outlined = true)
                    if (actionLabel != null) {
                        PrimaryButton(actionLabel, { onAction(); onClose() }, enabled = actionEnabled)
                    }
                }
            }
        }
    }
}

/** Facts and titled sections of a content page. */
@Composable
fun DetailContent(detail: CompendiumDetail) {
    detail.facts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
    detail.sections.forEach { section ->
        Text(section.title, Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(section.text.replace("**", ""), style = MaterialTheme.typography.bodyMedium)
    }
}

/** A dialog covering the screen, for lists that need room: option cards with descriptions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenDialog(
    title: String,
    onClose: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val language = captureAppLanguage()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        language {
            Surface(Modifier.fillMaxSize()) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(title) },
                            navigationIcon = { IconButton(onClose) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close)) } },
                        )
                    },
                    bottomBar = {
                        FlowRow(
                            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) { actions() }
                    },
                ) { padding ->
                    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                        Column(Modifier.widthIn(max = READING_WIDTH).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), content = content)
                    }
                }
            }
        }
    }
}
