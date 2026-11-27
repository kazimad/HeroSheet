package com.herosheet.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.herosheet.domain.engine.ContentIndex
import com.herosheet.domain.settings.AppLanguage
import com.herosheet.domain.settings.ContentLanguage
import com.herosheet.presentation.i18n.EnStrings
import com.herosheet.presentation.i18n.Strings
import com.herosheet.presentation.i18n.UiText
import com.herosheet.presentation.i18n.refName
import com.herosheet.presentation.i18n.stringsFor
import org.koin.core.context.GlobalContext
import java.util.Locale

/** Shared-layer strings and game terms in the UI language (ADR-029). Android resources follow the same language. */
val LocalStrings = staticCompositionLocalOf<Strings> { EnStrings }

/** Shortcut for `LocalStrings.current` in composables. */
val strings: Strings
    @Composable @ReadOnlyComposable
    get() = LocalStrings.current

@Composable
@ReadOnlyComposable
fun UiText.text(): String = resolve(LocalStrings.current)

/**
 * Applies the UI language: the system language (or the per-app language picked in Android settings), unless
 * [override] picks one in the app. The override swaps the resources seen by `stringResource` without recreating the
 * activity; the wrapper keeps the activity as its base, so code that looks for the activity still finds it.
 */
@Composable
fun ProvideAppLanguage(
    override: AppLanguage?,
    content: @Composable () -> Unit,
) {
    val base = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val baseResources = LocalResources.current
    val localized =
        remember(base, baseConfig, override) {
            if (override == null) {
                null
            } else {
                val config = Configuration(baseConfig).apply { setLocales(LocaleList(Locale.forLanguageTag(override.tag))) }
                LocalizedContext(base, base.createConfigurationContext(config).resources) to config
            }
        }
    val config = localized?.second ?: baseConfig
    val language = override ?: AppLanguage.fromTag(config.locales[0]?.toLanguageTag())
    // Pack content follows the same language (ADR-030). Set while composing, so the screens below load it right away.
    remember(language) {
        GlobalContext.getOrNull()?.getOrNull<ContentLanguage>()?.set(language)
        language
    }
    // One provider call in both cases: switching the override must not change the shape of the tree, or every
    // remembered (and saveable) state below would be reset.
    CompositionLocalProvider(
        LocalContext provides (localized?.first ?: base),
        LocalConfiguration provides config,
        LocalResources provides (localized?.first?.resources ?: baseResources),
        LocalStrings provides stringsFor(language),
        content = content,
    )
}

/**
 * Dialogs and bottom sheets are separate windows that provide the system's context and configuration again, which would
 * drop the in-app language. Capture the language outside the window and wrap the window's content in the result.
 */
@Composable
fun captureAppLanguage(): @Composable (@Composable () -> Unit) -> Unit {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val resources = LocalResources.current
    return { content ->
        CompositionLocalProvider(
            LocalContext provides context,
            LocalConfiguration provides configuration,
            LocalResources provides resources,
            content = content,
        )
    }
}

private class LocalizedContext(
    base: Context,
    private val localizedResources: Resources,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedResources
}

/** A reference id ("ref:skill/stealth", "ref:damage/fire") as a game term in the UI language. */
@Composable
@ReadOnlyComposable
fun termName(id: String, index: ContentIndex? = null): String =
    LocalStrings.current.refName(id, index?.refItemName(id) ?: prettyId(id))
