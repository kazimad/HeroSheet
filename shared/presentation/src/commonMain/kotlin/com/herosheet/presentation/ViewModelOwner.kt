package com.herosheet.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import kotlin.reflect.KClass

/**
 * Owns the view model of one Swift screen. On Android the activity's `ViewModelStore` clears view models; iOS has no such
 * owner, so `ViewModelBox` keeps one of these and calls [clear] when the screen goes away (ADR-034). Without it
 * `viewModelScope` is never cancelled and the view model stays in memory.
 *
 * Objects that are not view models (the app-wide `ContentBootstrap`) are left alone.
 */
class ViewModelOwner(
    owned: Any,
) {
    private val store = ViewModelStore()

    init {
        if (owned is ViewModel) ViewModelProvider.create(store, Existing(owned))[KEY, owned::class]
    }

    /** Cancels the view model's `viewModelScope`. Call it once, when the screen is gone for good. */
    fun clear() = store.clear()

    /** Hands an existing view model to the store: `ViewModelStore.put` is not public API. */
    private class Existing(
        private val viewModel: ViewModel,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T = viewModel as T
    }

    private companion object {
        const val KEY = "screen"
    }
}
