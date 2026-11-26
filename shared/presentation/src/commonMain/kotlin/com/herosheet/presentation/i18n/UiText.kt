package com.herosheet.presentation.i18n

import com.herosheet.core.AppError

/**
 * Text a view model keeps in its state. It is resolved when it is shown, so a language change applies to text that
 * is already on screen (ADR-029).
 */
sealed interface UiText {
    fun resolve(strings: Strings): String

    /** Text that is not translated: content from packs, user input, platform error messages. */
    data class Raw(
        val text: String,
    ) : UiText {
        override fun resolve(strings: Strings) = text
    }

    /** Text from the [Strings] catalogue. [id] only serves equality and debugging. */
    class Res(
        private val id: String,
        private val text: (Strings) -> String,
    ) : UiText {
        override fun resolve(strings: Strings) = text(strings)

        override fun equals(other: Any?) = other is Res && other.id == id

        override fun hashCode() = id.hashCode()

        override fun toString() = "UiText.Res($id)"
    }
}

fun uiText(id: String, text: (Strings) -> String): UiText = UiText.Res(id, text)

/** A domain error: localized when it has a known [AppError.code], its English message otherwise. */
fun AppError.toUiText(): UiText {
    val code = code ?: return UiText.Raw(message)
    return UiText.Res("$code:${args.joinToString()}") { it.error(code, args) ?: message }
}
