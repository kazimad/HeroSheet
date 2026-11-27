package com.herosheet.presentation.i18n

import com.herosheet.domain.engine.CharacterEngine
import com.herosheet.domain.model.Ability
import com.herosheet.domain.settings.AppLanguage

// Swift: I18nKt.stringsForTag(tag:), I18nKt.refName(_:id:fallback:).

/** The catalogue for [language]. */
fun stringsFor(language: AppLanguage): Strings =
    when (language) {
        AppLanguage.ENGLISH -> EnStrings
        AppLanguage.RUSSIAN -> RuStrings
    }

/** Strings for a locale tag ("ru-RU"); unsupported languages get English. For Swift: `StringsKt.stringsForTag(...)`. */
fun stringsForTag(tag: String?): Strings = stringsFor(AppLanguage.fromTag(tag))

/** "fire" -> "Fire", "two-handed" -> "Two handed", "epic_boon" -> "Epic boon". */
internal fun readable(slug: String): String =
    slug
        .substringAfterLast('/')
        .replace('-', ' ')
        .replace('_', ' ')
        .replaceFirstChar { it.uppercase() }

/** Last path segment of a content id: "ref:damage/fire" -> "fire". */
internal fun slugOf(id: String): String = id.substringAfterLast('/').substringAfterLast(':')

internal fun signed(n: Int) = if (n >= 0) "+$n" else "$n"

/**
 * Name of a reference id ("ref:skill/stealth", "ref:ability/str", "ref:size/small") in this language, e.g. for choice
 * options; [fallback] (the content name) for anything else.
 */
fun Strings.refName(id: String, fallback: String): String {
    if (!id.startsWith("ref:")) return fallback
    val slug = id.substringAfterLast('/')
    val name =
        when (id.removePrefix("ref:").substringBefore('/')) {
            "skill" -> skill(slug)
            "ability", "save" -> Ability.fromId(slug)?.let { ability(it) }
            "damage" -> damageType(slug).replaceFirstChar { it.uppercase() }
            "size" -> size(slug)
            "armor", "weapon", "language" -> proficiencyTerm(id.removePrefix("ref:").substringBefore('/'), slug)
            "condition" -> condition(readable(slug))
            else -> null
        }
    return name ?: fallback
}

/**
 * Translates the few texts the rules engine makes itself (the size prompt, the class proficiency choice); content
 * texts (prompts and names from packs) pass through unchanged.
 */
fun Strings.engineText(text: String): String =
    when (text) {
        CharacterEngine.SIZE_PROMPT -> chooseSize
        CharacterEngine.CLASS_PROFICIENCIES -> classProficiencies
        else -> text
    }
