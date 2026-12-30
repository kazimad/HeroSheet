package com.herosheet.presentation.startup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.herosheet.domain.usecase.RememberLastCharacter
import com.herosheet.domain.usecase.ResolveStartDestination
import com.herosheet.domain.usecase.StartDestination
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** [destination] is null until the start screen is known. Non-null wrapper so Swift can observe it. */
data class StartupState(
    val destination: StartDestination? = null,
)

/**
 * Resolves the start screen once per process (the ViewModel survives rotation and folding, so a configuration change
 * does not reopen the saved character). [StartupState.destination] is null until it is known.
 */
@Inject
class StartupViewModel(
    resolve: ResolveStartDestination,
    private val rememberLast: RememberLastCharacter,
) : ViewModel() {
    private val mutable = MutableStateFlow(StartupState())
    val state: StateFlow<StartupState> = mutable

    init {
        viewModelScope.launch { mutable.value = StartupState(resolve()) }
    }

    /** Call when a sheet is opened. */
    fun remember(id: String) {
        viewModelScope.launch { rememberLast(id) }
    }
}
