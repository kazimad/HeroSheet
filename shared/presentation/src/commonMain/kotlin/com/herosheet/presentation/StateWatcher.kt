package com.herosheet.presentation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Handle returned by [StateWatcher.watch]; call [close] to stop receiving updates. */
interface Subscription {
    fun close()
}

/**
 * Lets Swift observe a [StateFlow] with a plain callback (no SKIE needed):
 * `StateWatcher(flow: vm.state).watch { state in ... }`. Callbacks arrive on the main thread.
 */
class StateWatcher<T : Any>(
    private val flow: StateFlow<T>,
) {
    /** The current state, typed: Swift sees `StateFlow.value` as `Any?`. */
    val value: T get() = flow.value

    fun watch(onChange: (T) -> Unit): Subscription {
        val job = CoroutineScope(SupervisorJob() + Dispatchers.Main).launch { flow.collect { onChange(it) } }
        return object : Subscription {
            override fun close() = job.cancel()
        }
    }
}
