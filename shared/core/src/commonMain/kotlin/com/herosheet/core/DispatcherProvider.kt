package com.herosheet.core

import kotlinx.coroutines.CoroutineDispatcher

/** Abstraction over coroutine dispatchers so that code under test can inject test dispatchers. */
interface DispatcherProvider {
    val main: CoroutineDispatcher
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}
