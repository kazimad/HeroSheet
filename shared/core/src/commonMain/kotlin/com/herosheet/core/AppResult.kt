package com.herosheet.core

/**
 * Domain-level error. Carries an optional entity ID to make rule/content problems traceable. [message] is English;
 * errors a player can run into also carry a stable [code] with [args], which the UI translates (ADR-029).
 */
open class AppError(
    val message: String,
    val entityId: String? = null,
    val cause: Throwable? = null,
    val code: String? = null,
    val args: List<String> = emptyList(),
)

/** Explicit success/failure type used across layers instead of throwing for expected failures. */
sealed interface AppResult<out T> {
    data class Success<T>(
        val value: T,
    ) : AppResult<T>

    data class Failure(
        val error: AppError,
    ) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> =
    when (this) {
        is AppResult.Success -> AppResult.Success(transform(value))
        is AppResult.Failure -> this
    }

fun <T> AppResult<T>.getOrNull(): T? = (this as? AppResult.Success)?.value
